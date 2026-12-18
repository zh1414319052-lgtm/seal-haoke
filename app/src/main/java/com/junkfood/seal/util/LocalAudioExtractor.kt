package com.junkfood.seal.util

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import com.junkfood.seal.App
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class AudioExtractFormat(val ext: String, val label: String) {
    MP3("mp3", "MP3"),
    M4A("m4a", "M4A"),
}

object LocalAudioExtractor {

    suspend fun extractAudio(
        appContext: Context,
        sourcePath: String,
        title: String,
        format: AudioExtractFormat,
        sourceInfo: DownloadedVideoInfo? = null,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ctx = appContext.applicationContext
                YoutubeDL.init(ctx)
                FFmpeg.init(ctx)
                runCatching { Aria2c.init(ctx) }

                val ffmpegBin = File(ctx.applicationInfo.nativeLibraryDir, "libffmpeg.so")
                check(ffmpegBin.exists()) { "FFmpeg binary not found: ${ffmpegBin.absolutePath}" }

                val packagesDir = File(ctx.noBackupFilesDir, "youtubedl-android/packages")
                val ldLibraryPath =
                    listOf("python", "ffmpeg", "aria2c").joinToString(":") {
                        File(packagesDir, "$it/usr/lib").absolutePath
                    }

                var tempInput: File? = null
                val inputFile =
                    if (sourcePath.startsWith("content://")) {
                        val tmp =
                            File.createTempFile(
                                "seal_extract_",
                                ".media",
                                File(ctx.cacheDir, "extract").apply { mkdirs() },
                            )
                        ctx.contentResolver.openInputStream(Uri.parse(sourcePath))?.use { input ->
                            tmp.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Unable to open source URI")
                        tempInput = tmp
                        tmp
                    } else {
                        File(sourcePath).also { check(it.exists()) { "Source file not found" } }
                    }

                try {
                    val outDir = File(App.audioDownloadDir).apply { mkdirs() }
                    val baseName = FileUtil.sanitizeFileName(title.ifBlank { inputFile.nameWithoutExtension })
                    var outFile = File(outDir, "$baseName.${format.ext}")
                    var suffix = 1
                    while (outFile.exists()) {
                        outFile = File(outDir, "$baseName ($suffix).${format.ext}")
                        suffix++
                    }

                    val args =
                        mutableListOf(
                            ffmpegBin.absolutePath,
                            "-hide_banner",
                            "-loglevel",
                            "error",
                            "-y",
                            "-i",
                            inputFile.absolutePath,
                            "-vn",
                        )
                    when (format) {
                        AudioExtractFormat.MP3 -> args.addAll(listOf("-c:a", "libmp3lame", "-q:a", "2"))
                        AudioExtractFormat.M4A -> args.addAll(listOf("-c:a", "aac", "-b:a", "192k"))
                    }
                    args.add(outFile.absolutePath)

                    val pb = ProcessBuilder(args).redirectErrorStream(true)
                    pb.environment().apply {
                        this["LD_LIBRARY_PATH"] = ldLibraryPath
                        this["TMPDIR"] = ctx.cacheDir.absolutePath
                    }

                    val process = pb.start()
                    val output = process.inputStream.bufferedReader().use { it.readText() }
                    val exitCode = process.waitFor()
                    if (exitCode != 0 || !outFile.exists() || outFile.length() == 0L) {
                        outFile.delete()
                        error(output.ifBlank { "FFmpeg exited with code $exitCode" })
                    }

                    MediaScannerConnection.scanFile(
                        ctx,
                        arrayOf(outFile.absolutePath),
                        null,
                        null,
                    )

                    if (sourceInfo != null) {
                        DatabaseUtil.insertInfo(
                            sourceInfo.copy(
                                id = 0,
                                videoPath = outFile.absolutePath,
                                videoTitle = outFile.nameWithoutExtension,
                            )
                        )
                    } else {
                        DatabaseUtil.insertInfo(
                            DownloadedVideoInfo(
                                id = 0,
                                videoTitle = outFile.nameWithoutExtension,
                                videoAuthor = "",
                                videoUrl = "",
                                thumbnailUrl = "",
                                videoPath = outFile.absolutePath,
                                extractor = "Local FFmpeg",
                            )
                        )
                    }
                    outFile
                } finally {
                    tempInput?.delete()
                }
            }
        }
}
