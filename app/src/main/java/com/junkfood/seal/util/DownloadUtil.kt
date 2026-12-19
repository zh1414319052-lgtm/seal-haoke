package com.junkfood.seal.util

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabase.OPEN_READONLY
import android.media.MediaCodecList
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import androidx.annotation.CheckResult
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.audioDownloadDir
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.App.Companion.videoDownloadDir
import com.junkfood.seal.Downloader
import com.junkfood.seal.Downloader.onProcessEnded
import com.junkfood.seal.Downloader.onProcessStarted
import com.junkfood.seal.Downloader.onTaskEnded
import com.junkfood.seal.Downloader.onTaskError
import com.junkfood.seal.Downloader.onTaskStarted
import com.junkfood.seal.Downloader.toNotificationId
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.page.settings.network.Cookie
import com.junkfood.seal.util.FileUtil.getArchiveFile
import com.junkfood.seal.util.FileUtil.getConfigFile
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.FileUtil.getExternalTempDir
import com.junkfood.seal.util.FileUtil.getFileName
import com.junkfood.seal.util.FileUtil.getImportedCookiesFile
import com.junkfood.seal.util.FileUtil.getSdcardTempDir
import com.junkfood.seal.util.FileUtil.getYtdlpCacheDir
import com.junkfood.seal.util.FileUtil.moveFilesToSdcard
import com.junkfood.seal.util.PreferenceUtil.COOKIE_HEADER
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.Locale

object DownloadUtil {

    object CookieScheme {
        const val NAME = "name"
        const val VALUE = "value"
        const val SECURE = "is_secure"
        const val EXPIRY = "expires_utc"
        const val HOST = "host_key"
        const val PATH = "path"
    }

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    private const val TAG = "DownloadUtil"

    private const val MIN_FREE_SPACE_BYTES = 100L * 1024L * 1024L
    private const val LOW_STORAGE_MARKER = "LOW_STORAGE"

    const val BASENAME = "%(title).200B"

    const val EXTENSION = ".%(ext)s"

    // Bounded like the title above so generic extractors deriving id from long URLs
    // stay within the 255-byte ext4/F2FS filename component limit (upstream #1886 / PR #2634).
    private const val ID = "[%(id).32B]"

    private const val CLIP_TIMESTAMP = "%(section_start)d-%(section_end)d"

    const val OUTPUT_TEMPLATE_DEFAULT = BASENAME + EXTENSION

    const val OUTPUT_TEMPLATE_ID = "$BASENAME $ID$EXTENSION"

    private const val OUTPUT_TEMPLATE_CLIPS = "$BASENAME [$CLIP_TIMESTAMP]$EXTENSION"

    private const val OUTPUT_TEMPLATE_CHAPTERS =
        "chapter:$BASENAME/%(section_number)d - %(section_title).200B$EXTENSION"

    private const val OUTPUT_TEMPLATE_SPLIT = "$BASENAME/$OUTPUT_TEMPLATE_DEFAULT"

    private const val PLAYLIST_TITLE_SUBDIRECTORY_PREFIX = "%(playlist)s/"

    private const val CROP_ARTWORK_COMMAND =
        """--ppa "ffmpeg: -c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\"""""

    @CheckResult
    fun getPlaylistOrVideoInfo(
        playlistURL: String,
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
        taskKey: String? = null,
    ): Result<YoutubeDLInfo> {
        if (ShortVideoResolver.supportsUrl(playlistURL)) {
            val directRes =
                ShortVideoResolver.resolve(playlistURL, downloadPreferences, taskKey)
            if (directRes.isSuccess) return directRes
            val th = directRes.exceptionOrNull()
            if (
                th is YoutubeDL.CanceledException ||
                    (th is ShortVideoResolver.ShortVideoException && !th.allowYtdlpFallback)
            ) {
                return Result.failure(th)
            }
        }
        return YoutubeDL.runCatching {
            ToastUtil.makeToastSuspend(context.getString(R.string.fetching_playlist_info))
            val request = YoutubeDLRequest(playlistURL)
            with(request) {
                //            addOption("--compat-options", "no-youtube-unavailable-videos")
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("-o", OUTPUT_TEMPLATE_DEFAULT)
                addOption("-R", "1")
                addOption("--socket-timeout", "5")
                downloadPreferences.run {
                    if (extractAudio) {
                        addOption("-x")
                    }
                    applyFormatSorter(this, toFormatSorter())
                    if (proxy) {
                        enableProxy(proxyUrl)
                    }
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    applyJsRuntimePolicy(playlistURL, this)
                }
            }
            execute(request, taskKey ?: playlistURL).out.run {
                val playlistInfo = jsonFormat.decodeFromString<PlaylistResult>(this)
                if (playlistInfo.type != "playlist") {
                    jsonFormat.decodeFromString<VideoInfo>(this)
                } else playlistInfo
            }
        }
    }

    @CheckResult
    private fun getVideoInfo(
        request: YoutubeDLRequest,
        taskKey: String? = null,
    ): Result<VideoInfo> =
        request.runCatching {
            val response: YoutubeDLResponse =
                YoutubeDL.getInstance().execute(request, taskKey, null)
            jsonFormat.decodeFromString(response.out)
        }

    @CheckResult
    fun fetchVideoInfoFromUrl(
        url: String,
        playlistIndex: Int? = null,
        taskKey: String? = null,
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ): Result<VideoInfo> {
        if (playlistIndex == null && ShortVideoResolver.supportsUrl(url)) {
            val directRes = ShortVideoResolver.resolve(url, preferences, taskKey)
            if (directRes.isSuccess) return directRes
            val th = directRes.exceptionOrNull()
            if (
                th is YoutubeDL.CanceledException ||
                    (th is ShortVideoResolver.ShortVideoException && !th.allowYtdlpFallback)
            ) {
                return Result.failure(th)
            }
        }
        with(preferences) {
            val request =
                YoutubeDLRequest(url).apply {
                    addOption("-o", OUTPUT_TEMPLATE_DEFAULT)
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    if (extractAudio) {
                        addOption("-x")
                    }
                    applyFormatSorter(this@with, toFormatSorter())
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                    if (proxy) {
                        enableProxy(proxyUrl)
                    }
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    applyJsRuntimePolicy(url, this@with)
                    /*            if (debug) {
                        addOption("-v")
                    }*/
                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                        if (!autoTranslatedSubtitles) {
                            addOption("--extractor-args", "youtube:skip=translated_subs")
                        }
                    }
                    if (playlistIndex != null) {
                        addOption("--playlist-items", playlistIndex)
                        addOption("--dump-json")
                    } else {
                        addOption("--dump-single-json")
                    }
                    addOption("-R", "1")
                    addOption("--no-playlist")
                    addOption("--socket-timeout", "5")
                }
            return getVideoInfo(request, taskKey)
        }
    }

    @Serializable
    data class DownloadPreferences(
        val extractAudio: Boolean,
        val createThumbnail: Boolean,
        val downloadPlaylist: Boolean,
        val subdirectoryExtractor: Boolean,
        val subdirectoryPlaylistTitle: Boolean,
        val commandDirectory: String,
        val downloadSubtitle: Boolean,
        val embedSubtitle: Boolean,
        val keepSubtitle: Boolean,
        val subtitleLanguage: String,
        val autoSubtitle: Boolean,
        val autoTranslatedSubtitles: Boolean,
        val convertSubtitle: Int,
        val concurrentFragments: Int,
        val sponsorBlock: Boolean,
        val sponsorBlockCategory: String,
        val cookies: Boolean,
        val aria2c: Boolean,
        val useCustomAudioPreset: Boolean,
        val audioFormat: Int,
        val audioQuality: Int,
        val convertAudio: Boolean,
        val formatSorting: Boolean,
        val sortingFields: String,
        val audioConvertFormat: Int,
        val videoFormat: Int,
        val formatIdString: String,
        val videoResolution: Int,
        val privateMode: Boolean,
        val rateLimit: Boolean,
        val maxDownloadRate: String,
        val privateDirectory: Boolean,
        val cropArtwork: Boolean,
        val sdcard: Boolean,
        val sdcardUri: String,
        val embedThumbnail: Boolean,
        val videoClips: List<VideoClip>,
        val splitByChapter: Boolean,
        val debug: Boolean,
        val proxy: Boolean,
        val proxyUrl: String,
        val newTitle: String,
        val userAgentString: String,
        val outputTemplate: String,
        val useDownloadArchive: Boolean,
        val embedMetadata: Boolean,
        val restrictFilenames: Boolean,
        val supportAv1HardwareDecoding: Boolean,
        val forceIpv4: Boolean,
        val mergeAudioStream: Boolean,
        val mergeToMkv: Boolean,
        val preferOriginalAudio: Boolean = false,
        val sanitizeFilenames: Boolean = true,
        val preserveUploadTime: Boolean = false,
        val jsRuntimeMode: Int = JS_RUNTIME_ALWAYS,
        val ejsRemoteComponents: Boolean = false,
    ) {
        companion object {
            val EMPTY =
                DownloadPreferences(
                    extractAudio = false,
                    createThumbnail = false,
                    downloadPlaylist = false,
                    subdirectoryExtractor = false,
                    subdirectoryPlaylistTitle = false,
                    commandDirectory = "",
                    downloadSubtitle = false,
                    embedSubtitle = false,
                    keepSubtitle = false,
                    subtitleLanguage = "",
                    autoSubtitle = false,
                    autoTranslatedSubtitles = false,
                    convertSubtitle = 0,
                    concurrentFragments = 0,
                    sponsorBlock = false,
                    sponsorBlockCategory = "",
                    cookies = false,
                    aria2c = false,
                    audioFormat = 0,
                    audioQuality = 0,
                    convertAudio = false,
                    formatSorting = false,
                    sortingFields = "",
                    audioConvertFormat = 0,
                    videoFormat = 0,
                    formatIdString = "",
                    videoResolution = 0,
                    privateMode = false,
                    rateLimit = false,
                    maxDownloadRate = "",
                    privateDirectory = false,
                    cropArtwork = false,
                    sdcard = false,
                    sdcardUri = "",
                    embedThumbnail = false,
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = false,
                    proxy = false,
                    proxyUrl = "",
                    newTitle = "",
                    userAgentString = "",
                    outputTemplate = "",
                    useDownloadArchive = false,
                    embedMetadata = false,
                    restrictFilenames = false,
                    supportAv1HardwareDecoding = false,
                    forceIpv4 = false,
                    mergeAudioStream = false,
                    mergeToMkv = false,
                    useCustomAudioPreset = false,
                    preferOriginalAudio = false,
                    sanitizeFilenames = true,
                    preserveUploadTime = false,
                    jsRuntimeMode = JS_RUNTIME_ALWAYS,
                    ejsRemoteComponents = false,
                )

            fun createFromPreferences(): DownloadPreferences {
                val downloadSubtitle = SUBTITLE.getBoolean()
                val embedSubtitle = EMBED_SUBTITLE.getBoolean()
                return DownloadPreferences(
                    extractAudio = EXTRACT_AUDIO.getBoolean(),
                    createThumbnail = THUMBNAIL.getBoolean(),
                    downloadPlaylist = PLAYLIST.getBoolean(),
                    subdirectoryExtractor = SUBDIRECTORY_EXTRACTOR.getBoolean(),
                    subdirectoryPlaylistTitle = SUBDIRECTORY_PLAYLIST_TITLE.getBoolean(),
                    commandDirectory = COMMAND_DIRECTORY.getString(),
                    downloadSubtitle = downloadSubtitle,
                    embedSubtitle = embedSubtitle,
                    keepSubtitle = KEEP_SUBTITLE_FILES.getBoolean(),
                    subtitleLanguage = SUBTITLE_LANGUAGE.getString(),
                    autoSubtitle = AUTO_SUBTITLE.getBoolean(),
                    autoTranslatedSubtitles = AUTO_TRANSLATED_SUBTITLES.getBoolean(),
                    convertSubtitle = CONVERT_SUBTITLE.getInt(),
                    concurrentFragments = CONCURRENT.getInt(),
                    sponsorBlock = SPONSORBLOCK.getBoolean(),
                    sponsorBlockCategory = PreferenceUtil.getSponsorBlockCategories(),
                    cookies = COOKIES.getBoolean(),
                    aria2c = ARIA2C.getBoolean(),
                    useCustomAudioPreset = USE_CUSTOM_AUDIO_PRESET.getBoolean(),
                    audioFormat = AUDIO_FORMAT.getInt(),
                    audioQuality = AUDIO_QUALITY.getInt(),
                    convertAudio = AUDIO_CONVERT.getBoolean(),
                    formatSorting = FORMAT_SORTING.getBoolean(),
                    sortingFields = SORTING_FIELDS.getString(),
                    audioConvertFormat = PreferenceUtil.getAudioConvertFormat(),
                    videoFormat = PreferenceUtil.getVideoFormat(),
                    formatIdString = "",
                    videoResolution = PreferenceUtil.getVideoResolution(),
                    privateMode = PRIVATE_MODE.getBoolean(),
                    rateLimit = RATE_LIMIT.getBoolean(),
                    maxDownloadRate = PreferenceUtil.getMaxDownloadRate(),
                    privateDirectory = PRIVATE_DIRECTORY.getBoolean(),
                    cropArtwork = CROP_ARTWORK.getBoolean(),
                    sdcard = SDCARD_DOWNLOAD.getBoolean(),
                    sdcardUri = SDCARD_URI.getString(),
                    embedThumbnail = EMBED_THUMBNAIL.getBoolean(),
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = DEBUG.getBoolean(),
                    proxy = PROXY.getBoolean(),
                    proxyUrl = PROXY_URL.getString(),
                    newTitle = "",
                    userAgentString =
                        USER_AGENT_STRING.run { if (USER_AGENT.getBoolean()) getString() else "" },
                    outputTemplate = OUTPUT_TEMPLATE.getString(),
                    useDownloadArchive = DOWNLOAD_ARCHIVE.getBoolean(),
                    embedMetadata = EMBED_METADATA.getBoolean(),
                    restrictFilenames = RESTRICT_FILENAMES.getBoolean(),
                    supportAv1HardwareDecoding = checkIfAv1HardwareAccelerated(),
                    forceIpv4 = FORCE_IPV4.getBoolean(),
                    mergeAudioStream = false,
                    mergeToMkv =
                        (downloadSubtitle && embedSubtitle) || MERGE_OUTPUT_MKV.getBoolean(),
                    preferOriginalAudio = PREFER_ORIGINAL_AUDIO.getBoolean(),
                    sanitizeFilenames = SANITIZE_FILENAMES.getBoolean(),
                    preserveUploadTime = PRESERVE_UPLOAD_TIME.getBoolean(),
                    jsRuntimeMode = JS_RUNTIME_MODE.getInt(JS_RUNTIME_ALWAYS),
                    ejsRemoteComponents = EJS_REMOTE_COMPONENTS.getBoolean(),
                )
            }
        }
    }

    private fun YoutubeDLRequest.enableCookies(userAgentString: String): YoutubeDLRequest {
        val cookiesFile = context.getCookiesFile()
        if (!cookiesFile.exists() || cookiesFile.length() == 0L) {
            getCookiesContentFromDatabase().getOrNull()?.let {
                FileUtil.writeContentToFile(it, cookiesFile)
            }
        }
        return this.addOption("--cookies", cookiesFile.absolutePath).apply {
            if (userAgentString.isNotEmpty()) {
                addOption("--add-header", "User-Agent:$userAgentString")
            }
        }
    }

    fun isYouTubeUrl(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull()
        if (host.isNullOrBlank()) return false
        return host == "youtu.be" ||
            host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtube-nocookie.com" ||
            host.endsWith(".youtube-nocookie.com")
    }

    private fun YoutubeDLRequest.applyJsRuntimePolicy(
        url: String,
        preferences: DownloadPreferences,
    ): YoutubeDLRequest = apply {
        val disableJs =
            preferences.jsRuntimeMode == JS_RUNTIME_DISABLED ||
                (preferences.jsRuntimeMode == JS_RUNTIME_YOUTUBE_ONLY && !isYouTubeUrl(url))
        if (disableJs) {
            // Added via addCommands so it is placed AFTER youtubedl-android's injected
            // `--js-runtimes quickjs:...` option in YoutubeDLRequest.buildCommand().
            addCommands(listOf("--no-js-runtimes"))
        } else if (preferences.ejsRemoteComponents) {
            val cacheDir = context.getYtdlpCacheDir().apply { mkdirs() }
            addOption("--cache-dir", cacheDir.absolutePath)
            addOption("--remote-components", "ejs:github")
        }
    }

    private val ARCHIVE_BRACKET_ID = Regex("""\[([^\]/\s]{4,64})\]""")
    private val ARCHIVE_BVID = Regex("""\b(BV[0-9A-Za-z]{10})\b""")
    private val ARCHIVE_YT_V = Regex("""[?&]v=([0-9A-Za-z_-]{11})""")
    private val ARCHIVE_YT_SHORT = Regex("""(?:youtu\.be/|shorts/)([0-9A-Za-z_-]{11})""")

    fun removeFromDownloadArchive(videoUrl: String, videoPath: String): Int {
        val archiveFile = context.getArchiveFile()
        if (!archiveFile.exists()) return 0
        val candidates = buildSet {
            ARCHIVE_BRACKET_ID.find(videoPath)?.groupValues?.getOrNull(1)?.let { add(it) }
            ARCHIVE_BVID.find(videoUrl)?.groupValues?.getOrNull(1)?.let { add(it) }
            ARCHIVE_YT_V.find(videoUrl)?.groupValues?.getOrNull(1)?.let { add(it) }
            ARCHIVE_YT_SHORT.find(videoUrl)?.groupValues?.getOrNull(1)?.let { add(it) }
        }
        if (candidates.isEmpty()) return 0
        return runCatching {
                val lines = archiveFile.readLines()
                val kept =
                    lines.filterNot { line ->
                        val parts = line.trim().split(Regex("\\s+"), limit = 2)
                        val idPart = parts.getOrNull(1)
                        idPart != null && idPart in candidates
                    }
                val removed = lines.size - kept.size
                if (removed > 0) {
                    archiveFile.writeText(
                        if (kept.isEmpty()) "" else kept.joinToString("\n") + "\n"
                    )
                }
                removed
            }
            .getOrDefault(0)
    }

    private fun YoutubeDLRequest.enableProxy(proxyUrl: String): YoutubeDLRequest =
        this.addOption("--proxy", proxyUrl)

    private fun YoutubeDLRequest.useDownloadArchive(): YoutubeDLRequest =
        this.addOption("--download-archive", context.getArchiveFile().absolutePath)

    internal fun chromiumExpiryToUnixSeconds(raw: Long): Long {
        if (raw <= 0L) return 0L
        val epochOffsetMicros = 11_644_473_600_000_000L
        return if (raw >= epochOffsetMicros) (raw - epochOffsetMicros) / 1_000_000L else raw
    }

    @CheckResult
    fun getCookieListFromDatabase(): Result<List<Cookie>> = runCatching {
        CookieManager.getInstance().run {
            if (!hasCookies()) throw Exception("There is no cookies in the database!")
            flush()
        }
        SQLiteDatabase.openDatabase(
                context.dataDir.resolve("app_webview/Default/Cookies").absolutePath,
                null,
                OPEN_READONLY,
            )
            .run {
                val projection =
                    arrayOf(
                        CookieScheme.HOST,
                        CookieScheme.EXPIRY,
                        CookieScheme.PATH,
                        CookieScheme.NAME,
                        CookieScheme.VALUE,
                        CookieScheme.SECURE,
                    )
                val cookieList = mutableListOf<Cookie>()
                query("cookies", projection, null, null, null, null, null).run {
                    while (moveToNext()) {
                        val expiry = chromiumExpiryToUnixSeconds(getLong(getColumnIndexOrThrow(CookieScheme.EXPIRY)))
                        val name = getString(getColumnIndexOrThrow(CookieScheme.NAME))
                        val value = getString(getColumnIndexOrThrow(CookieScheme.VALUE))
                        val path = getString(getColumnIndexOrThrow(CookieScheme.PATH))
                        val secure = getLong(getColumnIndexOrThrow(CookieScheme.SECURE)) == 1L
                        val hostKey = getString(getColumnIndexOrThrow(CookieScheme.HOST))

                        if (
                            hostKey.isBlank() ||
                                name.isBlank() ||
                                hostKey.any { it == '\t' || it == '\r' || it == '\n' } ||
                                name.any { it == '\t' || it == '\r' || it == '\n' } ||
                                path.any { it == '\t' || it == '\r' || it == '\n' } ||
                                value.any { it == '\t' || it == '\r' || it == '\n' }
                        ) {
                            continue
                        }
                        val host = if (hostKey[0] != '.') ".$hostKey" else hostKey
                        cookieList.add(
                            Cookie(
                                domain = host,
                                name = name,
                                value = value,
                                path = path,
                                secure = secure,
                                expiry = expiry,
                            )
                        )
                    }
                    close()
                }
                close()
                cookieList
            }
    }

    private const val HTTP_ONLY_PREFIX = "#HttpOnly_"

    fun parseNetscapeCookies(raw: String): List<Cookie> {
        val cleaned = raw.removePrefix("\uFEFF")
        val result = mutableListOf<Cookie>()
        for (rawLine in cleaned.lineSequence()) {
            val trimmed = rawLine.trimEnd('\r', '\n')
            if (trimmed.isBlank()) continue
            val isHttpOnly = trimmed.startsWith(HTTP_ONLY_PREFIX)
            if (trimmed.startsWith("#") && !isHttpOnly) continue
            val payload = if (isHttpOnly) trimmed.removePrefix(HTTP_ONLY_PREFIX) else trimmed
            val parts = payload.split('\t')
            if (parts.size < 7) continue
            val domain = parts[0].trim()
            val name = parts[5]
            if (domain.isEmpty() || name.isEmpty()) continue
            val includeSub = parts[1].equals("TRUE", ignoreCase = true)
            val path = parts[2].ifEmpty { "/" }
            val secure = parts[3].equals("TRUE", ignoreCase = true)
            val expiry = parts[4].trim().toLongOrNull() ?: 0L
            val value = parts.subList(6, parts.size).joinToString("\t")
            result.add(
                Cookie(
                    domain = domain,
                    includeSubdomains = includeSub,
                    path = path,
                    secure = secure,
                    expiry = expiry,
                    name = name,
                    value = value,
                )
            )
        }
        return result
    }

    private fun extractValidNetscapeLines(raw: String): List<String> {
        val cleaned = raw.removePrefix("\uFEFF")
        val lines = mutableListOf<String>()
        for (rawLine in cleaned.lineSequence()) {
            val line = rawLine.trimEnd('\r', '\n')
            if (line.isBlank()) continue
            val isHttpOnly = line.startsWith(HTTP_ONLY_PREFIX)
            if (line.startsWith("#") && !isHttpOnly) continue
            val payload = if (isHttpOnly) line.removePrefix(HTTP_ONLY_PREFIX) else line
            val parts = payload.split('\t')
            if (parts.size >= 7 && parts[0].isNotBlank() && parts[5].isNotEmpty()) {
                lines.add(line)
            }
        }
        return lines
    }

    fun saveImportedCookies(raw: String): Int {
        val validLines = extractValidNetscapeLines(raw)
        if (validLines.isEmpty()) return 0
        val existingLines =
            context.getImportedCookiesFile().takeIf { it.exists() }?.let {
                extractValidNetscapeLines(it.readText())
            } ?: emptyList()
        val merged = LinkedHashMap<Triple<String, String, String>, String>()
        fun putLine(line: String) {
            val payload =
                if (line.startsWith(HTTP_ONLY_PREFIX)) line.removePrefix(HTTP_ONLY_PREFIX) else line
            val parts = payload.split('\t')
            val key = Triple(parts[0].trim().lowercase(Locale.ROOT), parts[2], parts[5])
            merged[key] = line
        }
        existingLines.forEach(::putLine)
        validLines.forEach(::putLine)
        FileUtil.writeContentToFile(
            merged.values.joinToString("\n", postfix = "\n"),
            context.getImportedCookiesFile(),
        )
        syncMergedCookiesFile()
        return validLines.size
    }

    fun clearImportedCookies() {
        runCatching { context.getImportedCookiesFile().delete() }
        syncMergedCookiesFile()
    }

    fun hasImportedCookies(): Boolean =
        context.getImportedCookiesFile().let { it.exists() && it.length() > 0L }

    fun getAllCookies(): List<Cookie> {
        val merged = LinkedHashMap<Triple<String, String, String>, Cookie>()
        getCookieListFromDatabase().getOrNull().orEmpty().forEach { c ->
            merged[Triple(c.domain.lowercase(Locale.ROOT), c.path, c.name)] = c
        }
        context.getImportedCookiesFile().takeIf { it.exists() }?.let { file ->
            parseNetscapeCookies(file.readText()).forEach { c ->
                merged[Triple(c.domain.lowercase(Locale.ROOT), c.path, c.name)] = c
            }
        }
        return merged.values.toList()
    }

    fun getMergedCookiesFileContent(): String {
        val lines = LinkedHashMap<Triple<String, String, String>, String>()
        getCookieListFromDatabase().getOrNull().orEmpty().forEach { c ->
            lines[Triple(c.domain.lowercase(Locale.ROOT), c.path, c.name)] =
                c.toNetscapeCookieString()
        }
        context.getImportedCookiesFile().takeIf { it.exists() }?.let { file ->
            extractValidNetscapeLines(file.readText()).forEach { line ->
                val payload =
                    if (line.startsWith(HTTP_ONLY_PREFIX)) line.removePrefix(HTTP_ONLY_PREFIX)
                    else line
                val parts = payload.split('\t')
                lines[Triple(parts[0].trim().lowercase(Locale.ROOT), parts[2], parts[5])] = line
            }
        }
        return buildString {
            append(COOKIE_HEADER)
            lines.values.forEach { append(it).append('\n') }
        }
    }

    fun syncMergedCookiesFile(): List<Cookie> {
        val all = getAllCookies()
        if (all.isNotEmpty()) {
            FileUtil.writeContentToFile(getMergedCookiesFileContent(), context.getCookiesFile())
        } else {
            runCatching { context.getCookiesFile().delete() }
        }
        return all
    }

    fun List<Cookie>.toCookiesFileContent(): String =
        this.fold(StringBuilder(COOKIE_HEADER)) { acc, cookie ->
                acc.append(cookie.toNetscapeCookieString()).append("\n")
            }
            .toString()

    fun getCookiesContentFromDatabase(): Result<String> = runCatching {
        val all = getAllCookies()
        if (all.isEmpty()) throw Exception("There is no cookies in the database!")
        getMergedCookiesFileContent()
    }

    private fun YoutubeDLRequest.enableAria2c(): YoutubeDLRequest =
        this.addOption("--downloader", "libaria2c.so")

    private fun YoutubeDLRequest.addOptionsForVideoDownloads(
        downloadPreferences: DownloadPreferences
    ): YoutubeDLRequest =
        this.apply {
            downloadPreferences.run {
                addOption("--add-metadata")
                addOption("--no-embed-info-json")
                if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else {
                    applyFormatSorter(this, toFormatSorter())
                }
                if (downloadSubtitle) {
                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                        if (!autoTranslatedSubtitles) {
                            addOption("--extractor-args", "youtube:skip=translated_subs")
                        }
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    if (embedSubtitle) {
                        addOption("--embed-subs")
                        if (keepSubtitle) {
                            addOption("--write-subs")
                        }
                    } else {
                        addOption("--write-subs")
                    }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (mergeToMkv) {
                    addOption("--remux-video", "mkv")
                    addOption("--merge-output-format", "mkv")
                }
                if (embedThumbnail) {
                    addOption("--embed-thumbnail")
                }
                if (videoClips.isEmpty()) addOption("--embed-chapters")
            }
        }

    @CheckResult
    private fun DownloadPreferences.toAudioFormatSorter(): String =
        this.run {
            if (!useCustomAudioPreset) return@run ""
            val format =
                when (audioFormat) {
                    M4A -> "acodec:aac"
                    OPUS -> "acodec:opus"
                    else -> ""
                }
            val quality =
                when (audioQuality) {
                    HIGH -> "abr~192"
                    MEDIUM -> "abr~128"
                    LOW -> "abr~64"
                    ULTRA_LOW -> "abr~32"
                    else -> ""
                }
            return@run connectWithDelimiter(format, quality, delimiter = ",")
        }

    @CheckResult
    private fun DownloadPreferences.toVideoFormatSorter(): String =
        this.run {
            val format =
                when (videoFormat) {
                    FORMAT_COMPATIBILITY -> "proto,vcodec:h264,ext"
                    FORMAT_QUALITY ->
                        if (supportAv1HardwareDecoding) {
                            "vcodec:av01"
                        } else {
                            "vcodec:vp9.2"
                        }

                    else -> ""
                }
            val res =
                when (videoResolution) {
                    1 -> "res:2160"
                    2 -> "res:1440"
                    3 -> "res:1080"
                    4 -> "res:720"
                    5 -> "res:480"
                    6 -> "res:360"
                    7 -> "+res"
                    else -> ""
                }
            val sorter = if (videoFormat == FORMAT_COMPATIBILITY) {
                connectWithDelimiter(format, res, delimiter = ",")
            } else {
                connectWithDelimiter(res, format, delimiter = ",")
            }
            return@run sorter
        }

    private fun YoutubeDLRequest.applyFormatSorter(
        preferences: DownloadPreferences,
        sorter: String,
    ) =
        preferences.run {
            val baseSorter =
                if (formatSorting && sortingFields.isNotEmpty()) sortingFields else sorter
            val finalSorter =
                if (
                    preferOriginalAudio &&
                        !baseSorter.split(',').any {
                            it.trim().removePrefix("+").substringBefore(':') == "lang"
                        }
                ) {
                    connectWithDelimiter("lang", baseSorter, delimiter = ",")
                } else {
                    baseSorter
                }
            if (finalSorter.isNotEmpty()) addOption("-S", finalSorter)
        }

    @CheckResult
    fun DownloadPreferences.toFormatSorter(): String =
        connectWithDelimiter(
            this.toVideoFormatSorter(),
            this.toAudioFormatSorter(),
            delimiter = ",",
        )

    private fun YoutubeDLRequest.addOptionsForAudioDownloads(
        id: String,
        preferences: DownloadPreferences,
        playlistUrl: String,
    ): YoutubeDLRequest =
        this.apply {
            with(preferences) {
                addOption("-x")
                if (downloadSubtitle) {
                    addOption("--write-subs")

                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                        if (!autoTranslatedSubtitles) {
                            addOption("--extractor-args", "youtube:skip=translated_subs")
                        }
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else if (convertAudio) {
                    when (audioConvertFormat) {
                        CONVERT_MP3 -> {
                            addOption("--audio-format", "mp3")
                        }

                        CONVERT_M4A -> {
                            addOption("--audio-format", "m4a")
                        }
                    }
                } else {
                    applyFormatSorter(preferences, toAudioFormatSorter())
                }

                if (embedMetadata) {
                    addOption("--embed-metadata")
                    addOption("--embed-thumbnail")
                    addOption("--convert-thumbnails", "jpg")

                    if (cropArtwork) {
                        val configFile = context.getConfigFile(id)
                        FileUtil.writeContentToFile(CROP_ARTWORK_COMMAND, configFile)
                        addOption("--config", configFile.absolutePath)
                    }
                }
                addOption("--parse-metadata", "%(release_year,upload_date)s:%(meta_date)s")

                if (playlistUrl.isNotEmpty()) {
                    addOption("--parse-metadata", "%(album,playlist,title)s:%(meta_album)s")
                    addOption("--parse-metadata", "%(track_number,playlist_index)d:%(meta_track)s")
                } else {
                    addOption("--parse-metadata", "%(album,title)s:%(meta_album)s")
                }
            }
        }

    private fun insertInfoIntoDownloadHistory(
        videoInfo: VideoInfo,
        filePaths: List<String>,
    ): List<String> =
        filePaths.onEach {
            DatabaseUtil.insertInfo(videoInfo.toDownloadedVideoInfo(videoPath = it))
        }

    private fun VideoInfo.toDownloadedVideoInfo(
        id: Int = 0,
        videoPath: String,
    ): DownloadedVideoInfo =
        this.run {
            DownloadedVideoInfo(
                id = id,
                videoTitle = title,
                videoAuthor = uploader ?: channel ?: uploaderId.toString(),
                videoUrl = webpageUrl ?: originalUrl.toString(),
                thumbnailUrl = thumbnail.toHttpsUrl(),
                videoPath = videoPath,
                extractor = extractorKey,
            )
        }

    private fun insertSplitChapterIntoHistory(videoInfo: VideoInfo, filePaths: List<String>) =
        filePaths.onEach {
            DatabaseUtil.insertInfo(
                videoInfo.toDownloadedVideoInfo(videoPath = it).copy(videoTitle = it.getFileName())
            )
        }

    @CheckResult
    fun downloadVideo(
        videoInfo: VideoInfo? = null,
        playlistUrl: String = "",
        playlistItem: Int = 0,
        taskId: String,
        downloadPreferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<List<String>> {
        if (videoInfo == null)
            return Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))

        with(downloadPreferences) {
            val isDirectShortVideo = ShortVideoResolver.isDirectVideoInfo(videoInfo)
            val requiresYtdlpPipeline =
                isDirectShortVideo &&
                    (extractAudio ||
                        videoClips.isNotEmpty() ||
                        embedMetadata ||
                        embedThumbnail ||
                        createThumbnail ||
                        aria2c ||
                        splitByChapter)

            if (isDirectShortVideo && !requiresYtdlpPipeline) {
                if (useDownloadArchive) {
                    val archiveFile = context.getArchiveFile()
                    val archiveFileContent = archiveFile.readText()
                    if (archiveFileContent.contains("${videoInfo.extractor} ${videoInfo.id}")) {
                        return Result.failure(
                            YoutubeDLException(
                                context.getString(R.string.download_archive_error)
                            )
                        )
                    }
                }
                val fileRes =
                    ShortVideoResolver.downloadDirect(
                        context = context,
                        videoInfo = videoInfo,
                        taskId = taskId,
                        preferences = this,
                        progressCallback = progressCallback,
                    )
                val savedFile = fileRes.getOrElse { return Result.failure(it) }
                if (useDownloadArchive) {
                    runCatching {
                        context.getArchiveFile().appendText("${videoInfo.extractor} ${videoInfo.id}\n")
                    }
                }
                return if (sdcard) {
                    moveFilesToSdcard(
                            sdcardUri = sdcardUri,
                            tempPath = context.getSdcardTempDir(videoInfo.id),
                        )
                        .map { moved ->
                            if (privateMode) emptyList()
                            else insertInfoIntoDownloadHistory(videoInfo, moved)
                        }
                } else {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(savedFile.absolutePath),
                        arrayOf("video/mp4"),
                        null,
                    )
                    if (privateMode) Result.success(emptyList())
                    else Result.success(insertInfoIntoDownloadHistory(videoInfo, listOf(savedFile.absolutePath)))
                }
            }

            val directSelectedUrl =
                if (requiresYtdlpPipeline) {
                    ShortVideoResolver.selectFormatForDownload(videoInfo, this)?.url
                } else {
                    null
                }
            val effectiveVideoInfo =
                if (requiresYtdlpPipeline) {
                    videoInfo.copy(
                        filename = ShortVideoResolver.buildSafeOutputBaseName(videoInfo, this)
                    )
                } else {
                    videoInfo
                }

            val url =
                directSelectedUrl
                    ?: playlistUrl.ifEmpty {
                        videoInfo.originalUrl
                            ?: videoInfo.webpageUrl
                            ?: return Result.failure(
                                Throwable(context.getString(R.string.fetch_info_error_msg))
                            )
                    }
            val request = YoutubeDLRequest(url)
            val pathBuilder = StringBuilder()
            val outputBuilder = StringBuilder()

            request
                .apply {
                    if (!preserveUploadTime) {
                        addOption("--no-mtime")
                    }
                    addOption("--socket-timeout", "20")
                    addOption("--retries", "10")
                    addOption("--fragment-retries", "10")
                    //                addOption("-v")
                    if (requiresYtdlpPipeline) {
                        addOption("--add-header", "User-Agent:${ShortVideoResolver.MOBILE_USER_AGENT}")
                        ShortVideoResolver.resolveReferer(videoInfo.extractor)?.let { ref ->
                            addOption("--add-header", "Referer:$ref")
                        }
                    } else if (cookies) {
                        enableCookies(userAgentString)
                    }
                    if (sanitizeFilenames) {
                        addOption("--windows-filenames")
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    if (proxy) {
                        enableProxy(proxyUrl)
                    }
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    applyJsRuntimePolicy(url, this@with)
                    if (debug) {
                        addOption("-v")
                    }
                    if (useDownloadArchive) {
                        val archiveFile = context.getArchiveFile()
                        val archiveFileContent = archiveFile.readText()
                        if (archiveFileContent.contains("${videoInfo.extractor} ${videoInfo.id}")) {
                            return Result.failure(
                                YoutubeDLException(
                                    context.getString(R.string.download_archive_error)
                                )
                            )
                        } else {
                            useDownloadArchive()
                        }
                    }

                    if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) {
                        addOption("-r", "${maxDownloadRate}K")
                    }

                    if (playlistItem != 0 && downloadPlaylist) {
                        addOption("--playlist-items", playlistItem)
                        if (subdirectoryPlaylistTitle && !videoInfo.playlist.isNullOrEmpty()) {
                            outputBuilder.append(PLAYLIST_TITLE_SUBDIRECTORY_PREFIX)
                        }
                        //                    addOption("--compat-options",
                        // "no-youtube-unavailable-videos")
                    } else {
                        addOption("--no-playlist")
                    }

                    if (aria2c) {
                        enableAria2c()
                    } else if (concurrentFragments > 1) {
                        addOption("--concurrent-fragments", concurrentFragments)
                    }

                    val ytdlpPrefs =
                        if (requiresYtdlpPipeline) copy(formatIdString = "") else downloadPreferences
                    if (extractAudio || (videoInfo.vcodec == "none")) {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(audioDownloadDir)
                        addOptionsForAudioDownloads(
                            id = videoInfo.id,
                            preferences = ytdlpPrefs,
                            playlistUrl = playlistUrl,
                        )
                    } else {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(videoDownloadDir)
                        addOptionsForVideoDownloads(ytdlpPrefs)
                    }
                    if (sponsorBlock) {
                        addOption("--sponsorblock-remove", sponsorBlockCategory)
                    }

                    if (createThumbnail) {
                        addOption("--write-thumbnail")
                        addOption("--convert-thumbnails", "png")
                    }
                    if (subdirectoryExtractor) {
                        pathBuilder.append("/${videoInfo.extractorKey}")
                    }

                    if (sdcard) {
                        addOption("-P", context.getSdcardTempDir(videoInfo.id).absolutePath)
                    } else {
                        addOption("-P", pathBuilder.toString())
                    }

                    videoClips.forEach {
                        addOption(
                            "--download-sections",
                            "*%d-%d".format(locale = Locale.US, it.start, it.end),
                        )
                    }
                    if (newTitle.isNotEmpty() && !requiresYtdlpPipeline) {
                        addCommands(listOf("--replace-in-metadata", "title", ".+", newTitle))
                    }
                    if (Build.VERSION.SDK_INT > 23 && !sdcard)
                        addOption("-P", "temp:" + getExternalTempDir())

                    if (splitByChapter) {
                        addOption("-o", OUTPUT_TEMPLATE_CHAPTERS)
                        addOption("--split-chapters")
                    }

                    val output =
                        when {
                            requiresYtdlpPipeline -> {
                                val safeBase =
                                    ShortVideoResolver.buildSafeOutputBaseName(videoInfo, this@with)
                                        .replace("%", "%%")
                                "$safeBase$EXTENSION"
                            }
                            splitByChapter -> OUTPUT_TEMPLATE_SPLIT
                            videoClips.isEmpty() -> outputTemplate
                            else -> OUTPUT_TEMPLATE_CLIPS
                        }

                    addOption("-o", outputBuilder.append(output).toString())

                    val storageCheckDir =
                        if (sdcard) getExternalTempDir().absolutePath else pathBuilder.toString()
                    val availableBytes = FileUtil.getAvailableBytes(storageCheckDir)
                    if (availableBytes in 0 until MIN_FREE_SPACE_BYTES) {
                        return Result.failure(
                            IOException(
                                "$LOW_STORAGE_MARKER: ${context.getString(R.string.error_low_storage_space)}"
                            )
                        )
                    }

                    for (s in request.buildCommand()) Log.d(TAG, s)
                }
                .runCatching {
                    YoutubeDL.getInstance()
                        .execute(request = this, processId = taskId, callback = progressCallback)
                }
                .onFailure { th ->
                    return if (
                        sponsorBlock &&
                            th.message?.contains("Unable to communicate with SponsorBlock API") ==
                                true
                    ) {
                        th.printStackTrace()
                        onFinishDownloading(
                            preferences = this,
                            videoInfo = effectiveVideoInfo,
                            downloadPath = pathBuilder.toString(),
                            sdcardUri = sdcardUri,
                        )
                    } else Result.failure(th)
                }
            return onFinishDownloading(
                preferences = this,
                videoInfo = effectiveVideoInfo,
                downloadPath = pathBuilder.toString(),
                sdcardUri = sdcardUri,
            )
        }
    }

    private fun onFinishDownloading(
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        downloadPath: String,
        sdcardUri: String,
    ): Result<List<String>> =
        preferences.run {
            val rawFileName =
                preferences.newTitle.ifEmpty {
                    videoInfo.filename
                        ?: videoInfo.requestedDownloads?.firstOrNull()?.filename
                        ?: videoInfo.title
                }
            val fileName =
                if (
                    preferences.newTitle.isEmpty() &&
                        videoInfo.ext.isNotEmpty() &&
                        rawFileName.endsWith(".${videoInfo.ext}", ignoreCase = true)
                ) {
                    rawFileName.dropLast(videoInfo.ext.length + 1)
                } else {
                    rawFileName
                }

            Log.d(TAG, "onFinishDownloading: $fileName")
            if (sdcard) {
                moveFilesToSdcard(
                        sdcardUri = sdcardUri,
                        tempPath = context.getSdcardTempDir(videoInfo.id),
                    )
                    .onSuccess {
                        if (privateMode) {
                            return Result.success(emptyList())
                        } else if (splitByChapter) {
                            insertSplitChapterIntoHistory(videoInfo, it)
                        } else {
                            insertInfoIntoDownloadHistory(videoInfo, it)
                        }
                    }
            } else {
                FileUtil.scanFileToMediaLibraryPostDownload(
                        title = fileName,
                        downloadDir = downloadPath,
                    )
                    .run {
                        if (privateMode) Result.success(emptyList())
                        else
                            Result.success(
                                if (splitByChapter) {
                                    insertSplitChapterIntoHistory(videoInfo, this)
                                } else {
                                    insertInfoIntoDownloadHistory(videoInfo, this)
                                }
                            )
                    }
            }
        }

    @CheckResult
    fun executeCustomCommandTask(
        urlString: String,
        taskId: String,
        template: CommandTemplate,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit),
    ): Result<YoutubeDLResponse> {
        val urlList =
            urlString.split(Regex("[\n ]")).filter { it.isNotBlank() && !it.startsWith("-") }

        val request =
            with(preferences) {
                YoutubeDLRequest(urlList).apply {
                    commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                    addOption("--newline")
                    if (aria2c) {
                        enableAria2c()
                    }
                    if (useDownloadArchive) {
                        useDownloadArchive()
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption(
                        "--config-locations",
                        FileUtil.writeContentToFile(
                                template.template,
                                context.getConfigFile("_${taskId.hashCode()}"),
                            )
                            .absolutePath,
                    )
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                }
            }

        return runCatching {
            YoutubeDL.getInstance()
                .execute(request = request, processId = taskId, callback = progressCallback)
        }
    }

    suspend fun executeCommandInBackground(
        url: String,
        template: CommandTemplate = PreferenceUtil.getTemplate(),
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ) {
        downloadPreferences.run {
            val taskId = Downloader.makeKey(url = url, templateName = template.name)
            val notificationId = taskId.toNotificationId()
            val urlList = url.split(Regex("[\n ]")).filter { it.isNotBlank() && !it.startsWith("-") }

            ToastUtil.makeToastSuspend(context.getString(R.string.start_execute))
            val request =
                YoutubeDLRequest(urlList).apply {
                    commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                    addOption("--newline")
                    if (aria2c) {
                        enableAria2c()
                    }
                    if (useDownloadArchive) {
                        useDownloadArchive()
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption(
                        "--config-locations",
                        FileUtil.writeContentToFile(
                                template.template,
                                context.getConfigFile("_${taskId.hashCode()}"),
                            )
                            .absolutePath,
                    )
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                }

            onProcessStarted()
            withContext(Dispatchers.Main) { onTaskStarted(template, url) }
            runCatching {
                    val response =
                        YoutubeDL.getInstance().execute(request = request, processId = taskId) {
                            progress,
                            _,
                            text ->
                            NotificationUtil.makeNotificationForCustomCommand(
                                notificationId = notificationId,
                                taskId = taskId,
                                progress = progress.toInt(),
                                templateName = template.name,
                                taskUrl = url,
                                text = text,
                            )
                            Downloader.updateTaskOutput(
                                template = template,
                                url = url,
                                line = text,
                                progress = progress,
                            )
                        }
                    onTaskEnded(template, url, response.out + "\n" + response.err)
                }
                .onFailure {
                    it.printStackTrace()
                    if (it is YoutubeDL.CanceledException) return@onFailure
                    it.message.run {
                        if (isNullOrEmpty()) onTaskEnded(template, url)
                        else onTaskError(this, template, url)
                    }
                }
            onProcessEnded()
        }
    }

    private fun checkIfAv1HardwareAccelerated(): Boolean {
        if (PreferenceUtil.containsKey(AV1_HARDWARE_ACCELERATED)) {
            return AV1_HARDWARE_ACCELERATED.getBoolean()
        } else {
            val res =
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    false
                } else {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                        info.supportedTypes.any { it.equals("video/av01", ignoreCase = true) } &&
                            info.isHardwareAccelerated
                    }
                }
            AV1_HARDWARE_ACCELERATED.updateBoolean(res)
            return res
        }
    }
}
