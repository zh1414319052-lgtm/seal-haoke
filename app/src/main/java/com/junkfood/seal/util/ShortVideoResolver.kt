package com.junkfood.seal.util

import android.content.Context
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.FileUtil.getSdcardTempDir
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.Call
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * 抖音 / 快手 / 小红书 / 百度好看视频公开页面与接口原生解析及直连流式下载模块。
 *
 * 解析思路参考开源项目 wujunwei928/parse-video（https://github.com/wujunwei928/parse-video），
 * 原项目采用 MIT License，Copyright (c) 2022 wujunwei928（与 GPL-3.0 兼容）；
 * 小红书 originVideoKey CDN 路径思路参考 yt-dlp（https://github.com/yt-dlp/yt-dlp，The Unlicense），
 * 此处均已独立改写为纯 Kotlin 实现。
 *
 * 合规约束：仅通过标准 HTTP GET 读取公开分享页内嵌 JSON
 * （window._ROUTER_DATA / window.INIT_STATE / window.__INITIAL_STATE__）或好看视频公开 JSON 接口，
 * 不伪造反爬签名，不绕过验证码、人机校验、登录墙或 DRM；遇图集、受保护或校验失效链接直接返回明确错误。
 */
object ShortVideoResolver {

    const val EXTRACTOR_DOUYIN = "douyin_direct"
    const val EXTRACTOR_KUAISHOU = "kuaishou_direct"
    const val EXTRACTOR_XIAOHONGSHU = "xiaohongshu_direct"
    const val EXTRACTOR_HAOKAN = "haokan_direct"
    const val KUAISHOU_REFERER = "https://www.kuaishou.com/"

    const val ERROR_IMAGE_POST_PREFIX = "IMAGE_POST_UNSUPPORTED"
    const val ERROR_XHS_TOKEN_PREFIX = "XHS_TOKEN_INVALID"
    private const val XHS_ORIGIN_CDN_PREFIX = "https://sns-video-bd.xhscdn.com/"
    private const val MIN_FREE_SPACE_BYTES = 100L * 1024L * 1024L
    private const val EXTRA_SPACE_MARGIN_BYTES = 16L * 1024L * 1024L
    private const val LOW_STORAGE_MARKER = "LOW_STORAGE"
    private const val MAX_REDIRECT_HOPS = 8
    private const val MAX_BACKUP_CACHE_ENTRIES = 128

    internal val MOBILE_USER_AGENT: String =
        listOf(
                "Mozilla/5.0",
                "(iPhone; CPU iPhone OS 17_0 like Mac OS X)",
                "AppleWebKit/605.1.15",
                "(KHTML, like Gecko)",
                "Version/17.0",
                "Mobile/15E148",
                "Safari/604.1",
            )
            .joinToString(" ")

    private val json = Json { ignoreUnknownKeys = true }
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val backupUrlsByDirectUrl = ConcurrentHashMap<String, List<String>>()

    private val DOUYIN_HOSTS =
        setOf(
            "v.douyin.com",
            "douyin.com",
            "www.douyin.com",
            "m.douyin.com",
            "iesdouyin.com",
            "www.iesdouyin.com",
        )

    private val KUAISHOU_HOSTS =
        setOf(
            "v.kuaishou.com",
            "kuaishou.com",
            "www.kuaishou.com",
            "m.kuaishou.com",
            "c.kuaishou.com",
            "m.chenzhongtech.com",
            "chenzhongtech.com",
            "m.gifshow.com",
            "gifshow.com",
        )

    private val XIAOHONGSHU_HOSTS =
        setOf(
            "xhslink.com",
            "www.xhslink.com",
            "xhslink.cn",
            "www.xhslink.cn",
            "xiaohongshu.com",
            "www.xiaohongshu.com",
            "m.xiaohongshu.com",
            "rednote.com",
            "www.rednote.com",
            "m.rednote.com",
        )

    private val HAOKAN_HOSTS =
        setOf(
            "haokan.baidu.com",
            "haokan.hao123.com",
            "sv.baidu.com",
        )

    private val ROUTER_DATA_REGEX =
        Regex("""window\._ROUTER_DATA\s*=\s*(\{.*?\})\s*</script>""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val INIT_STATE_REGEX =
        Regex("""window\.INIT_STATE\s*=\s*(\{.*?\})\s*</script>""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val INITIAL_STATE_REGEX =
        Regex(
            """window\.__INITIAL_STATE__\s*=\s*(\{.*?\})\s*;?\s*</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL),
        )
    private val CANONICAL_REGEX =
        Regex(
            """<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']|<link[^>]+href=["']([^"']+)["'][^>]+rel=["']canonical["']""",
            setOf(RegexOption.IGNORE_CASE),
        )
    private val DOUYIN_ID_PATH_REGEX = Regex("""/(?:share/)?(?:video|note)/(\d{10,25})""")
    private val KUAISHOU_ID_PATH_REGEX = Regex("""/(?:short-video|fw/photo|fw/long-video)/([0-9A-Za-z_-]{6,32})""")
    private val XHS_NOTE_ID_REGEX = Regex("""/(?:explore|discovery/item)/([0-9a-fA-F]{16,32})""")
    private val XHS_ORIGIN_KEY_REGEX = Regex("""^[A-Za-z0-9._/-]{6,256}$""")
    private val HAOKAN_VID_REGEX = Regex("""^\d{6,30}$""")
    private val HAOKAN_PATH_VID_REGEX = Regex("""/v/(\d{6,30})""")
    private val DIGITS_ID_REGEX = Regex("""^\d{10,25}$""")
    private val CONTENT_RANGE_TOTAL_REGEX = Regex("""bytes\s+\d+-\d+/(\d+)""", RegexOption.IGNORE_CASE)
    private val RATIO_PARAM_REGEX = Regex("""([?&]ratio=)[^&]+""")

    enum class Platform {
        DOUYIN,
        KUAISHOU,
        XIAOHONGSHU,
        HAOKAN,
    }

    class ShortVideoException(
        message: String,
        val allowYtdlpFallback: Boolean = false,
        cause: Throwable? = null,
    ) : Exception(message, cause)

    internal data class DouyinParsed(
        val videoId: String,
        val title: String,
        val uploader: String,
        val durationSec: Double,
        val width: Int,
        val height: Int,
        val uploadDate: String?,
        val epoch: Int?,
        val thumbnail: String?,
        val playUrl: String,
    )

    internal data class KuaishouParsed(
        val videoInfo: VideoInfo,
        val backupMap: Map<String, List<String>>,
    )

    internal data class XiaohongshuParsed(
        val videoInfo: VideoInfo,
        val backupMap: Map<String, List<String>>,
        val originVideoUrl: String?,
        val durationSec: Double,
    )

    private data class DouyinCandidate(
        val formatId: String,
        val label: String,
        val url: String,
        val width: Int,
        val height: Int,
        val rank: Int,
    )

    private data class ProbedMedia(
        val finalUrl: String,
        val fileSize: Long,
    )

    private data class KuaishouFormatEntry(
        val format: Format,
        val backupUrls: List<String>,
        val maxDim: Int,
        val codecRank: Int,
        val sizeBytes: Long,
    )

    private data class XiaohongshuFormatEntry(
        val format: Format,
        val codecRank: Int,
        val maxDim: Int,
        val sizeBytes: Long,
    )

    private data class HaokanFormatEntry(
        val format: Format,
        val rank: Int,
        val maxDim: Int,
        val sizeBytes: Long,
    )

    fun isDirectVideoInfo(info: VideoInfo): Boolean =
        info.extractor == EXTRACTOR_DOUYIN ||
            info.extractor == EXTRACTOR_KUAISHOU ||
            info.extractor == EXTRACTOR_XIAOHONGSHU ||
            info.extractor == EXTRACTOR_HAOKAN

    fun supportsUrl(rawUrl: String): Boolean = detectPlatform(rawUrl) != null

    fun cancel(taskKey: String?): Boolean {
        if (taskKey.isNullOrBlank()) return false
        val call = activeCalls.remove(taskKey) ?: return false
        call.cancel()
        return true
    }

    fun resolveReferer(extractor: String?): String? =
        if (extractor == EXTRACTOR_KUAISHOU) KUAISHOU_REFERER else null

    internal fun detectPlatform(rawUrl: String): Platform? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        return when {
            host in DOUYIN_HOSTS -> Platform.DOUYIN
            host in KUAISHOU_HOSTS -> Platform.KUAISHOU
            host in XIAOHONGSHU_HOSTS -> Platform.XIAOHONGSHU
            host in HAOKAN_HOSTS -> Platform.HAOKAN
            else -> null
        }
    }

    internal fun extractHaokanVid(rawUrl: String): String? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val query = uri.rawQuery.orEmpty()
        if (query.isNotEmpty()) {
            for (pair in query.split('&')) {
                val idx = pair.indexOf('=')
                if (idx <= 0) continue
                val key = pair.substring(0, idx)
                val value = pair.substring(idx + 1)
                if (key == "vid" && HAOKAN_VID_REGEX.matches(value)) {
                    return value
                }
            }
        }
        val path = uri.path.orEmpty()
        return HAOKAN_PATH_VID_REGEX.find(path)?.groupValues?.getOrNull(1)
    }

    internal fun extractXiaohongshuNoteId(rawUrl: String): String? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val path = uri.path.orEmpty()
        return XHS_NOTE_ID_REGEX.find(path)?.groupValues?.getOrNull(1)
    }

    internal fun upgradeToHttps(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    internal fun sanitizeJsUndefined(input: String): String {
        val out = StringBuilder(input.length)
        var i = 0
        val n = input.length
        var inString = false
        var escaped = false
        while (i < n) {
            val ch = input[i]
            if (inString) {
                out.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                i++
            } else {
                if (ch == '"') {
                    inString = true
                    out.append(ch)
                    i++
                } else if (ch == 'u' && input.startsWith("undefined", startIndex = i)) {
                    val prevOk = i == 0 || !isJsIdentChar(input[i - 1])
                    val nextIdx = i + 9
                    val nextOk = nextIdx >= n || !isJsIdentChar(input[nextIdx])
                    if (prevOk && nextOk) {
                        out.append("null")
                        i = nextIdx
                    } else {
                        out.append(ch)
                        i++
                    }
                } else {
                    out.append(ch)
                    i++
                }
            }
        }
        return out.toString()
    }

    private fun isJsIdentChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '$'

    internal fun extractDouyinVideoId(rawUrl: String): String? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val query = uri.rawQuery.orEmpty()
        if (query.isNotEmpty()) {
            for (pair in query.split('&')) {
                val idx = pair.indexOf('=')
                if (idx <= 0) continue
                val key = pair.substring(0, idx)
                val value = pair.substring(idx + 1)
                if (key == "modal_id" && DIGITS_ID_REGEX.matches(value)) {
                    return value
                }
            }
        }
        val path = uri.path.orEmpty()
        DOUYIN_ID_PATH_REGEX.find(path)?.groupValues?.getOrNull(1)?.let { return it }
        val lastSeg = path.trim('/').substringAfterLast('/', "")
        return lastSeg.takeIf { DIGITS_ID_REGEX.matches(it) }
    }

    internal fun extractKuaishouPhotoId(rawUrl: String): String? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val path = uri.path.orEmpty()
        return KUAISHOU_ID_PATH_REGEX.find(path)?.groupValues?.getOrNull(1)
    }

    fun resolve(
        rawUrl: String,
        preferences: DownloadPreferences,
        taskKey: String? = null,
    ): Result<VideoInfo> {
        val platform = detectPlatform(rawUrl)
            ?: return Result.failure(ShortVideoException("Unsupported short-video URL", allowYtdlpFallback = true))
        return runCatching {
            when (platform) {
                Platform.DOUYIN -> resolveDouyin(rawUrl.trim(), preferences, taskKey)
                Platform.KUAISHOU -> resolveKuaishou(rawUrl.trim(), preferences, taskKey)
                Platform.XIAOHONGSHU -> resolveXiaohongshu(rawUrl.trim(), preferences, taskKey)
                Platform.HAOKAN -> resolveHaokan(rawUrl.trim(), preferences, taskKey)
            }
        }
    }

    private fun resolveDouyin(
        rawUrl: String,
        preferences: DownloadPreferences,
        taskKey: String?,
    ): VideoInfo {
        val client = buildClient(preferences, followRedirects = true)
        val noRedirectClient = buildClient(preferences, followRedirects = false)

        val videoId =
            extractDouyinVideoId(rawUrl)
                ?: followShortLinkForDouyinId(noRedirectClient, rawUrl, taskKey)

        val shareUrl = "https://www.iesdouyin.com/share/video/$videoId/"
        val html = fetchText(client, shareUrl, referer = null, taskKey = taskKey).second

        if (isDouyinCaptchaPage(html)) {
            throw ShortVideoException(
                "captcha required: 抖音触发人机验证，请稍后重试或配置 Cookie",
                allowYtdlpFallback = false,
            )
        }
        val canonical =
            CANONICAL_REGEX.find(html)?.let { m ->
                m.groupValues[1].ifEmpty { m.groupValues[2] }
            }
        if (canonical != null && canonical.contains("/note/")) {
            throw ShortVideoException(
                "$ERROR_IMAGE_POST_PREFIX: 暂不支持抖音图文/图集作品，仅支持视频",
                allowYtdlpFallback = false,
            )
        }

        val jsonText =
            ROUTER_DATA_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
                ?: throw ShortVideoException(
                    "douyin _ROUTER_DATA missing",
                    allowYtdlpFallback = true,
                )

        val parsed = parseDouyinRouterData(jsonText, videoId, rawUrl)
        val candidates = buildDouyinCandidates(parsed)
        val resolvedFormats = mutableListOf<Format>()
        val seenKeys = mutableSetOf<String>()

        for (candidate in candidates) {
            val probed = probeMedia(client, candidate.url, referer = null, taskKey = taskKey)
            val finalUrl = probed?.finalUrl ?: candidate.url
            val size = probed?.fileSize ?: -1L
            val dedupPath = runCatching {
                val u = URI(finalUrl)
                "${u.host}${u.path}"
            }.getOrDefault(finalUrl)
            val sizeKey = if (size > 0L) "size:$size" else ""
            if (sizeKey.isNotEmpty() && sizeKey in seenKeys) continue
            if (dedupPath in seenKeys) continue
            if (sizeKey.isNotEmpty()) seenKeys.add(sizeKey)
            seenKeys.add(dedupPath)

            val tbr =
                if (size > 0L && parsed.durationSec > 0.0) {
                    size * 8.0 / parsed.durationSec / 1000.0
                } else {
                    null
                }
            resolvedFormats.add(
                Format(
                    formatId = candidate.formatId,
                    format = candidate.label,
                    ext = "mp4",
                    vcodec = "avc1",
                    acodec = "mp4a.40.2",
                    url = finalUrl,
                    width = candidate.width.toDouble(),
                    height = candidate.height.toDouble(),
                    fileSize = size.takeIf { it > 0L }?.toDouble(),
                    tbr = tbr,
                )
            )
        }

        if (resolvedFormats.isEmpty()) {
            throw ShortVideoException("douyin no playable format", allowYtdlpFallback = true)
        }

        // 升序排列，FormatPage 展示时会 reversed() 让最高画质排最前。
        val sortedFormats =
            resolvedFormats.sortedWith(
                compareBy<Format> { maxOf(it.width ?: 0.0, it.height ?: 0.0) }
                    .thenBy { it.fileSize ?: 0.0 }
            )
        val bestFormat = selectPreferredFormat(sortedFormats, preferences.videoResolution)

        return VideoInfo(
            id = parsed.videoId,
            title = parsed.title,
            formats = sortedFormats,
            requestedFormats = listOf(bestFormat),
            thumbnail = parsed.thumbnail,
            uploader = parsed.uploader,
            duration = parsed.durationSec.takeIf { it > 0.0 },
            webpageUrl = "https://www.douyin.com/video/${parsed.videoId}",
            originalUrl = rawUrl,
            extractor = EXTRACTOR_DOUYIN,
            extractorKey = "Douyin",
            uploadDate = parsed.uploadDate,
            epoch = parsed.epoch,
            ext = "mp4",
            vcodec = bestFormat.vcodec,
            acodec = bestFormat.acodec,
            width = bestFormat.width,
            height = bestFormat.height,
            fileSize = bestFormat.fileSize,
            tbr = bestFormat.tbr,
        )
    }

    private fun followShortLinkForDouyinId(
        noRedirectClient: OkHttpClient,
        startUrl: String,
        taskKey: String?,
    ): String {
        var current = startUrl
        repeat(4) {
            val httpUrl = validateHttpUrl(current)
            val req =
                Request.Builder()
                    .url(httpUrl)
                    .header("User-Agent", MOBILE_USER_AGENT)
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .get()
                    .build()
            val call = noRedirectClient.newCall(req)
            registerCall(taskKey, call)
            val location =
                try {
                    call.execute().use { resp ->
                        if (resp.isRedirect) {
                            val rawLoc = resp.header("Location") ?: return@use null
                            httpUrl.resolve(rawLoc)?.toString()
                        } else {
                            null
                        }
                    }
                } finally {
                    unregisterCall(taskKey, call)
                }
                    ?: throw ShortVideoException(
                        "douyin short link did not redirect",
                        allowYtdlpFallback = true,
                    )
            val locHost = runCatching { URI(location).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
            if (locHost == "ixigua.com" || locHost.endsWith(".ixigua.com")) {
                throw ShortVideoException("ixigua link fallback to yt-dlp", allowYtdlpFallback = true)
            }
            extractDouyinVideoId(location)?.let { return it }
            current = location
        }
        throw ShortVideoException("douyin video id not found", allowYtdlpFallback = true)
    }

    private fun isDouyinCaptchaPage(html: String): Boolean {
        if (html.contains("window._ROUTER_DATA")) return false
        val lower = html.lowercase(Locale.ROOT)
        return lower.contains("verifycenter") ||
            lower.contains("captcha") ||
            html.contains("验证码")
    }

    internal fun parseDouyinRouterData(
        jsonText: String,
        videoId: String,
        originalUrl: String,
    ): DouyinParsed {
        val root = json.parseToJsonElement(jsonText).jsonObject
        val loaderData =
            root["loaderData"] as? JsonObject
                ?: throw ShortVideoException("douyin loaderData missing", allowYtdlpFallback = true)
        val videoInfoRes =
            loaderData.values
                .asSequence()
                .mapNotNull { it as? JsonObject }
                .mapNotNull { it["videoInfoRes"] as? JsonObject }
                .firstOrNull()
                ?: throw ShortVideoException(
                    "douyin videoInfoRes missing",
                    allowYtdlpFallback = true,
                )

        val itemList = videoInfoRes["item_list"] as? JsonArray
        val item = itemList?.firstOrNull() as? JsonObject
        if (item == null) {
            val filterList = videoInfoRes["filter_list"] as? JsonArray
            val matchedFilter =
                filterList
                    ?.mapNotNull { it as? JsonObject }
                    ?.firstOrNull { obj -> obj.string("aweme_id") == videoId }
                    ?: filterList?.firstOrNull() as? JsonObject
            if (matchedFilter != null) {
                val reason = matchedFilter.string("filter_reason").orEmpty()
                val detail = matchedFilter.string("detail_msg").orEmpty()
                val msg = listOf(reason, detail).filter { it.isNotBlank() }.joinToString(" - ")
                throw ShortVideoException(
                    "video unavailable: ${msg.ifBlank { "抖音作品不可访问或已删除" }}",
                    allowYtdlpFallback = false,
                )
            }
            throw ShortVideoException("douyin _ROUTER_DATA empty", allowYtdlpFallback = true)
        }

        val images = item["images"] as? JsonArray
        if (images != null && images.isNotEmpty()) {
            throw ShortVideoException(
                "$ERROR_IMAGE_POST_PREFIX: 暂不支持抖音图文/图集作品，仅支持视频",
                allowYtdlpFallback = false,
            )
        }

        val videoObj =
            item["video"] as? JsonObject
                ?: throw ShortVideoException("douyin video object missing", allowYtdlpFallback = true)
        val rawPlayUrl =
            videoObj
                .obj("play_addr")
                ?.arr("url_list")
                ?.firstOrNull()
                ?.stringValue()
                ?.takeIf { it.isNotBlank() }
                ?: throw ShortVideoException("douyin play_addr missing", allowYtdlpFallback = true)

        val playUrl =
            when {
                rawPlayUrl.contains("/playwm/") -> rawPlayUrl.replace("/playwm/", "/play/")
                rawPlayUrl.contains("playwm") -> rawPlayUrl.replace("playwm", "play")
                else -> rawPlayUrl
            }
        validateHttpUrl(playUrl)

        val title = item.string("desc")?.trim()?.takeIf { it.isNotEmpty() } ?: "抖音视频_$videoId"
        val uploader = item.obj("author")?.string("nickname")?.trim().orEmpty()
        val durationMs = videoObj.double("duration") ?: 0.0
        val durationSec = durationMs / 1000.0
        val width = videoObj.int("width") ?: 0
        val height = videoObj.int("height") ?: 0
        val createTime = item.long("create_time")
        val epoch = createTime?.takeIf { it > 0L }?.toInt()
        val uploadDate = epoch?.let { formatUploadDate(it.toLong() * 1000L) }
        val thumbnail =
            pickPreferredImageUrl(videoObj.obj("cover")?.arr("url_list"))
                ?: pickPreferredImageUrl(videoObj.obj("origin_cover")?.arr("url_list"))

        return DouyinParsed(
            videoId = item.string("aweme_id")?.takeIf { it.isNotBlank() } ?: videoId,
            title = title,
            uploader = uploader,
            durationSec = durationSec,
            width = width,
            height = height,
            uploadDate = uploadDate,
            epoch = epoch,
            thumbnail = thumbnail,
            playUrl = playUrl,
        )
    }

    private fun buildDouyinCandidates(parsed: DouyinParsed): List<DouyinCandidate> {
        val maxDim = maxOf(parsed.width, parsed.height)
        val hasRatioParam = RATIO_PARAM_REGEX.containsMatchIn(parsed.playUrl)
        if (!hasRatioParam || maxDim < 1080) {
            val isHd = maxDim >= 1080 || minOf(parsed.width, parsed.height) >= 720
            val label = if (isHd) "720P 无水印" else "标清 无水印"
            return listOf(
                DouyinCandidate(
                    formatId = "dy-default",
                    label = label,
                    url = parsed.playUrl,
                    width = parsed.width,
                    height = parsed.height,
                    rank = 1,
                )
            )
        }

        val url1080 = RATIO_PARAM_REGEX.replace(parsed.playUrl, "$11080p")
        val url720 = RATIO_PARAM_REGEX.replace(parsed.playUrl, "$1720p")
        val (w720, h720) = scaleToShortSide(parsed.width, parsed.height, 720)
        // 先放 1080p 以便探活去重时优先保留 1080p 标签，后续再按分辨率升序排列。
        return listOf(
            DouyinCandidate(
                formatId = "dy-1080p",
                label = "1080P 无水印",
                url = url1080,
                width = parsed.width,
                height = parsed.height,
                rank = 2,
            ),
            DouyinCandidate(
                formatId = "dy-720p",
                label = "720P 无水印",
                url = url720,
                width = w720,
                height = h720,
                rank = 1,
            ),
        )
    }

    private fun scaleToShortSide(width: Int, height: Int, targetShort: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width to height
        val shortSide = minOf(width, height)
        if (shortSide <= targetShort) return width to height
        val ratio = targetShort.toDouble() / shortSide.toDouble()
        return (width * ratio).roundToInt() to (height * ratio).roundToInt()
    }

    private fun resolveKuaishou(
        rawUrl: String,
        preferences: DownloadPreferences,
        taskKey: String?,
    ): VideoInfo {
        val noRedirectClient = buildClient(preferences, followRedirects = false)
        val photoIdHint = extractKuaishouPhotoId(rawUrl)
        val initialUri = runCatching { URI(rawUrl) }.getOrNull()
        val initialHost = initialUri?.host?.lowercase(Locale.ROOT).orEmpty()
        val startUrl =
            if (
                (initialHost == "www.kuaishou.com" || initialHost == "kuaishou.com") &&
                    photoIdHint != null
            ) {
                "https://www.kuaishou.com/short-video/$photoIdHint"
            } else {
                rawUrl.replace("/fw/long-video/", "/fw/photo/")
            }

        val (finalUrl, html) =
            try {
                fetchKuaishouPage(noRedirectClient, startUrl, taskKey)
            } catch (e: ShortVideoException) {
                if (!e.allowYtdlpFallback) throw e
                val pid = photoIdHint ?: throw e
                fetchKuaishouPage(
                    noRedirectClient,
                    "https://m.chenzhongtech.com/fw/photo/$pid",
                    taskKey,
                )
            } catch (e: IOException) {
                if (activeCalls.containsKey(taskKey ?: "") && Thread.currentThread().isInterrupted) {
                    throw YoutubeDL.CanceledException()
                }
                val pid = photoIdHint ?: throw e
                fetchKuaishouPage(
                    noRedirectClient,
                    "https://m.chenzhongtech.com/fw/photo/$pid",
                    taskKey,
                )
            }

        if (finalUrl.contains("captcha", ignoreCase = true)) {
            throw ShortVideoException(
                "captcha required: 快手触发人机验证，请稍后重试或配置 Cookie",
                allowYtdlpFallback = false,
            )
        }

        val jsonText =
            INIT_STATE_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
                ?: if (html.contains("captcha", ignoreCase = true) || html.contains("验证码")) {
                    throw ShortVideoException(
                        "captcha required: 快手触发人机验证，请稍后重试或配置 Cookie",
                        allowYtdlpFallback = false,
                    )
                } else {
                    throw ShortVideoException(
                        "kuaishou INIT_STATE missing",
                        allowYtdlpFallback = true,
                    )
                }

        val parsed = parseKuaishouInitState(jsonText, rawUrl, finalUrl)
        val formats = parsed.videoInfo.formats.orEmpty()
        val bestFormat = selectPreferredFormat(formats, preferences.videoResolution)

        if (backupUrlsByDirectUrl.size > MAX_BACKUP_CACHE_ENTRIES) {
            backupUrlsByDirectUrl.clear()
        }
        parsed.backupMap.forEach { (url, backups) ->
            if (backups.isNotEmpty()) {
                backupUrlsByDirectUrl[url] = backups
            }
        }

        return parsed.videoInfo.copy(
            requestedFormats = listOf(bestFormat),
            vcodec = bestFormat.vcodec,
            acodec = bestFormat.acodec,
            width = bestFormat.width,
            height = bestFormat.height,
            fileSize = bestFormat.fileSize,
            tbr = bestFormat.tbr,
            fps = bestFormat.fps,
        )
    }

    private fun fetchKuaishouPage(
        noRedirectClient: OkHttpClient,
        startUrl: String,
        taskKey: String?,
    ): Pair<String, String> {
        var current = startUrl
        repeat(MAX_REDIRECT_HOPS) {
            val httpUrl = validateHttpUrl(current)
            if (httpUrl.toString().contains("captcha", ignoreCase = true)) {
                throw ShortVideoException(
                    "captcha required: 快手触发人机验证，请稍后重试或配置 Cookie",
                    allowYtdlpFallback = false,
                )
            }
            val req =
                Request.Builder()
                    .url(httpUrl)
                    .header("User-Agent", MOBILE_USER_AGENT)
                    .header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    )
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .get()
                    .build()
            val call = noRedirectClient.newCall(req)
            registerCall(taskKey, call)
            var nextUrl: String? = null
            var bodyText: String? = null
            try {
                call.execute().use { resp ->
                    if (resp.isRedirect) {
                        val loc = resp.header("Location")
                            ?: throw ShortVideoException(
                                "kuaishou redirect missing Location",
                                allowYtdlpFallback = true,
                            )
                        val resolved =
                            httpUrl.resolve(loc)?.toString()
                                ?: throw ShortVideoException(
                                    "kuaishou invalid redirect Location",
                                    allowYtdlpFallback = true,
                                )
                        nextUrl = resolved.replace("/fw/long-video/", "/fw/photo/")
                    } else if (resp.isSuccessful) {
                        bodyText = resp.body?.string().orEmpty()
                    } else {
                        throw ShortVideoException(
                            "kuaishou HTTP ${resp.code}",
                            allowYtdlpFallback = true,
                        )
                    }
                }
            } catch (e: IOException) {
                if (call.isCanceled()) throw YoutubeDL.CanceledException()
                throw e
            } finally {
                unregisterCall(taskKey, call)
            }
            if (bodyText != null) return httpUrl.toString() to bodyText!!
            current = nextUrl!!
        }
        throw ShortVideoException("kuaishou too many redirects", allowYtdlpFallback = true)
    }

    internal fun parseKuaishouInitState(
        jsonText: String,
        originalUrl: String,
        finalUrl: String,
    ): KuaishouParsed {
        val root = json.parseToJsonElement(jsonText).jsonObject
        val container =
            root.values
                .asSequence()
                .mapNotNull { it as? JsonObject }
                .firstOrNull { obj -> obj.containsKey("result") && obj.containsKey("photo") }
                ?: throw ShortVideoException(
                    "kuaishou photo payload missing",
                    allowYtdlpFallback = true,
                )

        val resultCode = container.int("result") ?: -1
        if (resultCode != 1) {
            throw ShortVideoException(
                "video unavailable: 快手作品不可用 (result=$resultCode)",
                allowYtdlpFallback = false,
            )
        }

        val photo =
            container["photo"] as? JsonObject
                ?: throw ShortVideoException("kuaishou photo missing", allowYtdlpFallback = true)

        val atlasList = photo.obj("ext_params")?.obj("atlas")?.arr("list")
        val mainMvUrls = photo.arr("mainMvUrls")
        if (atlasList != null && atlasList.isNotEmpty() && (mainMvUrls == null || mainMvUrls.isEmpty())) {
            throw ShortVideoException(
                "$ERROR_IMAGE_POST_PREFIX: 暂不支持快手图集作品，仅支持视频",
                allowYtdlpFallback = false,
            )
        }

        val photoId =
            photo.string("photoId")?.takeIf { it.isNotBlank() }
                ?: extractKuaishouPhotoId(finalUrl)
                ?: extractKuaishouPhotoId(originalUrl)
                ?: "ks_${System.currentTimeMillis()}"
        val rawCaption = photo.string("caption").orEmpty().replace('\u00A0', ' ').trim()
        val title = rawCaption.ifEmpty { "快手视频_$photoId" }
        val uploader = photo.string("userName")?.trim().orEmpty()
        val durationSec = (photo.double("duration") ?: 0.0) / 1000.0
        val timestampMs = photo.long("timestamp")
        val epoch = timestampMs?.takeIf { it > 0L }?.let { (it / 1000L).toInt() }
        val uploadDate = timestampMs?.takeIf { it > 0L }?.let { formatUploadDate(it) }
        val thumbnail =
            photo
                .arr("coverUrls")
                ?.mapNotNull { (it as? JsonObject)?.string("url") }
                ?.firstOrNull { it.startsWith("http") }
        val defaultW = photo.int("width") ?: 0
        val defaultH = photo.int("height") ?: 0

        val entries = mutableListOf<KuaishouFormatEntry>()
        val backupMap = mutableMapOf<String, List<String>>()

        val adaptationSets = photo.obj("manifest")?.arr("adaptationSet").orEmpty()
        for (aset in adaptationSets) {
            val reps = (aset as? JsonObject)?.arr("representation").orEmpty()
            for (repEl in reps) {
                val rep = repEl as? JsonObject ?: continue
                if (rep.bool("hidden") == true || rep.bool("mute") == true) continue
                val url = rep.string("url")?.takeIf { isValidHttpUrlString(it) } ?: continue
                val backups =
                    rep.arr("backupUrl")
                        ?.mapNotNull { it.stringValue()?.takeIf { u -> isValidHttpUrlString(u) } }
                        ?.filter { it != url }
                        .orEmpty()
                val rawCodec = rep.string("videoCodec").orEmpty().lowercase(Locale.ROOT)
                val comment = rep.string("comment").orEmpty().lowercase(Locale.ROOT)
                val isHevc =
                    rawCodec.contains("hevc") ||
                        rawCodec.contains("hvc") ||
                        rawCodec.contains("265") ||
                        comment.contains("hevc") ||
                        comment.contains("h265")
                val vcodec = if (isHevc) "hvc1" else "avc1"
                val codecTag = if (isHevc) "H.265" else "H.264"
                val w = rep.int("width") ?: defaultW
                val h = rep.int("height") ?: defaultH
                val sizeBytes = rep.long("fileSize") ?: -1L
                val repId = rep.string("id") ?: (entries.size + 1).toString()
                val qualityLabel =
                    rep.string("qualityLabel")?.takeIf { it.isNotBlank() }
                        ?: rep.string("qualityType")?.takeIf { it.isNotBlank() }
                        ?: ""
                val resText =
                    when {
                        minOf(w, h) >= 1080 -> "1080P"
                        minOf(w, h) >= 720 -> "720P"
                        minOf(w, h) > 0 -> "${minOf(w, h)}P"
                        else -> ""
                    }
                val label =
                    listOf(resText, qualityLabel, "($codecTag)")
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                val bitrateRaw = rep.double("avgBitrate") ?: rep.double("maxBitrate")
                val tbr =
                    when {
                        sizeBytes > 0L && durationSec > 0.0 -> sizeBytes * 8.0 / durationSec / 1000.0
                        bitrateRaw != null && bitrateRaw > 0.0 ->
                            if (bitrateRaw > 100_000.0) bitrateRaw / 1000.0 else bitrateRaw
                        else -> null
                    }
                val format =
                    Format(
                        formatId = "ks-$repId-${if (isHevc) "hevc" else "avc"}",
                        format = label,
                        ext = "mp4",
                        vcodec = vcodec,
                        acodec = "mp4a.40.2",
                        url = url,
                        width = w.takeIf { it > 0 }?.toDouble(),
                        height = h.takeIf { it > 0 }?.toDouble(),
                        fps = rep.double("frameRate"),
                        fileSize = sizeBytes.takeIf { it > 0L }?.toDouble(),
                        tbr = tbr,
                    )
                entries.add(
                    KuaishouFormatEntry(
                        format = format,
                        backupUrls = backups,
                        maxDim = maxOf(w, h),
                        codecRank = if (isHevc) 0 else 1, // H.264 兼容性更好，排后以便倒序置顶
                        sizeBytes = sizeBytes,
                    )
                )
                if (backups.isNotEmpty()) backupMap[url] = backups
            }
        }

        if (entries.isEmpty() && mainMvUrls != null && mainMvUrls.isNotEmpty()) {
            val urls =
                mainMvUrls
                    .mapNotNull { (it as? JsonObject)?.string("url") }
                    .filter { isValidHttpUrlString(it) }
            if (urls.isNotEmpty()) {
                val primary = urls.first()
                val backups = urls.drop(1)
                if (backups.isNotEmpty()) backupMap[primary] = backups
                val format =
                    Format(
                        formatId = "ks-main",
                        format = "默认画质 (H.264)",
                        ext = "mp4",
                        vcodec = "avc1",
                        acodec = "mp4a.40.2",
                        url = primary,
                        width = defaultW.takeIf { it > 0 }?.toDouble(),
                        height = defaultH.takeIf { it > 0 }?.toDouble(),
                    )
                entries.add(
                    KuaishouFormatEntry(
                        format = format,
                        backupUrls = backups,
                        maxDim = maxOf(defaultW, defaultH),
                        codecRank = 1,
                        sizeBytes = -1L,
                    )
                )
            }
        }

        if (entries.isEmpty()) {
            throw ShortVideoException("kuaishou no playable video url", allowYtdlpFallback = true)
        }

        val sortedFormats =
            entries
                .sortedWith(
                    compareBy<KuaishouFormatEntry> { it.maxDim }
                        .thenBy { it.codecRank }
                        .thenBy { it.sizeBytes }
                )
                .map { it.format }
        val best = sortedFormats.last()

        val info =
            VideoInfo(
                id = photoId,
                title = title,
                formats = sortedFormats,
                requestedFormats = listOf(best),
                thumbnail = thumbnail,
                uploader = uploader,
                duration = durationSec.takeIf { it > 0.0 },
                webpageUrl = finalUrl,
                originalUrl = originalUrl,
                extractor = EXTRACTOR_KUAISHOU,
                extractorKey = "Kuaishou",
                uploadDate = uploadDate,
                epoch = epoch,
                ext = "mp4",
                vcodec = best.vcodec,
                acodec = best.acodec,
                width = best.width,
                height = best.height,
                fileSize = best.fileSize,
                tbr = best.tbr,
                fps = best.fps,
            )
        return KuaishouParsed(videoInfo = info, backupMap = backupMap)
    }

    private fun resolveXiaohongshu(
        rawUrl: String,
        preferences: DownloadPreferences,
        taskKey: String?,
    ): VideoInfo {
        val noRedirectClient = buildClient(preferences, followRedirects = false)
        val (finalUrl, html) = fetchXiaohongshuPage(noRedirectClient, rawUrl, taskKey)

        val jsonText =
            INITIAL_STATE_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
                ?: if (
                    html.contains("captcha", ignoreCase = true) ||
                        html.contains("验证码") ||
                        html.contains("website-login/captcha", ignoreCase = true)
                ) {
                    throw ShortVideoException(
                        "captcha required: 小红书触发人机验证或要求登录，请稍后重试",
                        allowYtdlpFallback = false,
                    )
                } else {
                    throw ShortVideoException(
                        "xiaohongshu __INITIAL_STATE__ missing",
                        allowYtdlpFallback = true,
                    )
                }

        val parsed = parseXiaohongshuInitialState(jsonText, rawUrl, finalUrl)
        val streamFormats = parsed.videoInfo.formats.orEmpty()
        val existingPaths =
            streamFormats
                .mapNotNull { fmt ->
                    fmt.url?.let { u ->
                        runCatching {
                            val uri = URI(u)
                            "${uri.host}${uri.path}"
                        }.getOrDefault(u)
                    }
                }
                .toSet()

        val originFormat =
            parsed.originVideoUrl?.let { originUrl ->
                val probed = probeXiaohongshuOrigin(noRedirectClient, originUrl, taskKey)
                if (probed != null) {
                    val probedPath =
                        runCatching {
                            val uri = URI(probed.finalUrl)
                            "${uri.host}${uri.path}"
                        }.getOrDefault(probed.finalUrl)
                    if (probedPath !in existingPaths) {
                        val tbr =
                            if (parsed.durationSec > 0.0) {
                                probed.fileSize * 8.0 / parsed.durationSec / 1000.0
                            } else {
                                null
                            }
                        Format(
                            formatId = "xhs-origin",
                            format = "原画 无水印",
                            ext = "mp4",
                            vcodec = "orig",
                            acodec = "mp4a.40.2",
                            url = probed.finalUrl,
                            fileSize = probed.fileSize.toDouble(),
                            tbr = tbr,
                        )
                    } else {
                        null
                    }
                } else {
                    null
                }
            }

        val allFormats =
            if (originFormat != null) streamFormats + originFormat else streamFormats
        if (allFormats.isEmpty()) {
            throw ShortVideoException(
                "xiaohongshu no playable media",
                allowYtdlpFallback = true,
            )
        }

        // 默认一键下载优先选取转码流（h265 无水印），避免误拉 1 GB+ 的 4K 原片；
        // 格式选择页倒序展示时，原画无水印排在最顶部供用户按需手动选择。
        val bestFormat =
            if (streamFormats.isNotEmpty()) {
                selectPreferredFormat(streamFormats, preferences.videoResolution)
            } else {
                originFormat!!
            }

        if (backupUrlsByDirectUrl.size > MAX_BACKUP_CACHE_ENTRIES) {
            backupUrlsByDirectUrl.clear()
        }
        parsed.backupMap.forEach { (url, backups) ->
            if (backups.isNotEmpty()) {
                backupUrlsByDirectUrl[url] = backups
            }
        }

        return parsed.videoInfo.copy(
            formats = allFormats,
            requestedFormats = listOf(bestFormat),
            vcodec = bestFormat.vcodec,
            acodec = bestFormat.acodec,
            width = bestFormat.width,
            height = bestFormat.height,
            fileSize = bestFormat.fileSize,
            tbr = bestFormat.tbr,
            fps = bestFormat.fps,
        )
    }

    private fun fetchXiaohongshuPage(
        noRedirectClient: OkHttpClient,
        startUrl: String,
        taskKey: String?,
    ): Pair<String, String> {
        var current = upgradeToHttps(startUrl)
        repeat(MAX_REDIRECT_HOPS) {
            val httpUrl = validateHttpUrl(upgradeToHttps(current))
            val urlStr = httpUrl.toString()
            val pathLower = httpUrl.encodedPath.lowercase(Locale.ROOT)
            if (
                urlStr.contains("/404/sec_", ignoreCase = true) ||
                    urlStr.contains("source=xhs_sec_server", ignoreCase = true) ||
                    (pathLower.contains("/404") && urlStr.contains("errorCode=", ignoreCase = true))
            ) {
                throw ShortVideoException(
                    "$ERROR_XHS_TOKEN_PREFIX: 小红书链接缺少或过期校验参数，请从小红书 App 点击「分享 → 复制链接」重新获取",
                    allowYtdlpFallback = false,
                )
            }
            if (
                urlStr.contains("website-login/captcha", ignoreCase = true) ||
                    urlStr.contains("captcha", ignoreCase = true) ||
                    pathLower.contains("/login")
            ) {
                throw ShortVideoException(
                    "captcha required: 小红书触发人机验证或要求登录，请稍后重试",
                    allowYtdlpFallback = false,
                )
            }

            val req =
                Request.Builder()
                    .url(httpUrl)
                    .header("User-Agent", MOBILE_USER_AGENT)
                    .header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    )
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .get()
                    .build()
            val call = noRedirectClient.newCall(req)
            registerCall(taskKey, call)
            var nextUrl: String? = null
            var bodyText: String? = null
            try {
                call.execute().use { resp ->
                    if (resp.isRedirect) {
                        val loc =
                            resp.header("Location")
                                ?: throw ShortVideoException(
                                    "xiaohongshu redirect missing Location",
                                    allowYtdlpFallback = true,
                                )
                        val resolved =
                            httpUrl.resolve(loc)?.toString()
                                ?: throw ShortVideoException(
                                    "xiaohongshu invalid redirect Location",
                                    allowYtdlpFallback = true,
                                )
                        nextUrl = upgradeToHttps(resolved)
                    } else if (resp.isSuccessful) {
                        bodyText = resp.body?.string().orEmpty()
                    } else {
                        throw ShortVideoException(
                            "xiaohongshu HTTP ${resp.code}",
                            allowYtdlpFallback = true,
                        )
                    }
                }
            } catch (e: IOException) {
                if (call.isCanceled()) throw YoutubeDL.CanceledException()
                throw e
            } finally {
                unregisterCall(taskKey, call)
            }
            if (bodyText != null) return urlStr to bodyText!!
            current = nextUrl!!
        }
        throw ShortVideoException("xiaohongshu too many redirects", allowYtdlpFallback = true)
    }

    internal fun parseXiaohongshuInitialState(
        jsonText: String,
        originalUrl: String,
        finalUrl: String,
    ): XiaohongshuParsed {
        val sanitized = sanitizeJsUndefined(jsonText.trim())
        val root = json.parseToJsonElement(sanitized).jsonObject
        val mobileNote = root.obj("noteData")?.obj("data")?.obj("noteData")
        val note =
            if (mobileNote != null && mobileNote.isNotEmpty()) {
                mobileNote
            } else {
                root.obj("note")?.let { n ->
                    n.string("currentNoteId")
                        ?.takeIf { it.isNotBlank() }
                        ?.let { cid -> n.obj("noteDetailMap")?.obj(cid)?.obj("note") }
                }
            }

        if (note == null || note.isEmpty()) {
            val finalUri = runCatching { URI(finalUrl) }.getOrNull()
            val finalPath = finalUri?.path.orEmpty()
            if (finalPath.isEmpty() || finalPath == "/" || finalPath.contains("/404")) {
                throw ShortVideoException(
                    "$ERROR_XHS_TOKEN_PREFIX: 小红书链接已失效或缺少校验参数，请重新分享复制链接",
                    allowYtdlpFallback = false,
                )
            }
            throw ShortVideoException("xiaohongshu note payload empty", allowYtdlpFallback = true)
        }

        val videoObj = note.obj("video")
        val mediaVideoObj = videoObj?.obj("media")?.obj("video")
        val drmType = mediaVideoObj?.int("drmType")
        if (drmType != null && drmType != 0) {
            throw ShortVideoException(
                "video unavailable: 该小红书视频受 DRM 保护，不支持下载",
                allowYtdlpFallback = false,
            )
        }

        val noteId =
            note.string("noteId")?.takeIf { it.isNotBlank() }
                ?: note.string("id")?.takeIf { it.isNotBlank() }
                ?: extractXiaohongshuNoteId(finalUrl)
                ?: extractXiaohongshuNoteId(originalUrl)
                ?: "xhs_${System.currentTimeMillis()}"
        val title =
            note.string("title")?.trim()?.takeIf { it.isNotEmpty() }
                ?: note
                    .string("desc")
                    ?.lineSequence()
                    ?.firstOrNull { it.isNotBlank() }
                    ?.trim()
                    ?.take(80)
                ?: "小红书视频_$noteId"
        val userObj = note.obj("user")
        val uploader =
            userObj?.string("nickname")?.trim()?.takeIf { it.isNotEmpty() }
                ?: userObj?.string("nickName")?.trim().orEmpty()
        val timeMs = note.long("time")?.takeIf { it > 0L }
        val epoch = timeMs?.let { (it / 1000L).toInt() }
        val uploadDate = timeMs?.let { formatUploadDate(it) }

        val firstImage = note.arr("imageList")?.firstOrNull() as? JsonObject
        val thumbnail =
            listOfNotNull(
                    firstImage?.string("urlDefault"),
                    firstImage?.string("url"),
                    (firstImage?.arr("infoList")?.firstOrNull() as? JsonObject)?.string("url"),
                )
                .firstOrNull { isValidHttpUrlString(it) }
                ?.let { upgradeToHttps(it) }

        val fallbackDurationSec =
            mediaVideoObj?.double("duration")?.takeIf { it > 0.0 }
                ?: videoObj?.obj("capa")?.double("duration")?.takeIf { it > 0.0 }
                ?: 0.0

        val streamObj = videoObj?.obj("media")?.obj("stream")
        val entries = mutableListOf<XiaohongshuFormatEntry>()
        val backupMap = mutableMapOf<String, List<String>>()
        val seenPaths = mutableSetOf<String>()
        var resolvedDurationSec = fallbackDurationSec

        fun collectStream(streamKey: String, codecRank: Int, defaultVcodec: String) {
            val arr = streamObj?.arr(streamKey) ?: return
            arr.forEachIndexed { idx, el ->
                val item = el as? JsonObject ?: return@forEachIndexed
                val rawMaster = item.string("masterUrl")?.takeIf { isValidHttpUrlString(it) }
                    ?: return@forEachIndexed
                val masterUrl = upgradeToHttps(rawMaster)
                val dedupPath =
                    runCatching {
                        val u = URI(masterUrl)
                        "${u.host}${u.path}"
                    }.getOrDefault(masterUrl)
                if (dedupPath in seenPaths) return@forEachIndexed
                seenPaths.add(dedupPath)

                val backups =
                    item.arr("backupUrls")
                        ?.mapNotNull { b ->
                            b.stringValue()
                                ?.takeIf { isValidHttpUrlString(it) }
                                ?.let { upgradeToHttps(it) }
                        }
                        ?.filter { it != masterUrl }
                        ?.distinct()
                        .orEmpty()
                if (backups.isNotEmpty()) backupMap[masterUrl] = backups

                val w = item.int("width") ?: 0
                val h = item.int("height") ?: 0
                val shortSide = minOf(w, h)
                val resText =
                    when {
                        shortSide >= 2160 -> "4K"
                        shortSide >= 1440 -> "2K"
                        shortSide >= 1080 -> "1080P"
                        shortSide >= 720 -> "720P"
                        shortSide > 0 -> "${shortSide}P"
                        else -> ""
                    }
                val label =
                    when (streamKey) {
                        "h265" -> "${resText.ifEmpty { "H.265" }} 无水印"
                        "h264" -> "${resText.ifEmpty { "标清" }} H.264"
                        else -> "${resText.ifEmpty { "默认" }} AV1"
                    }
                val itemDurSec = (item.double("duration") ?: 0.0) / 1000.0
                val effDurSec = if (itemDurSec > 0.0) itemDurSec else fallbackDurationSec
                if (effDurSec > resolvedDurationSec) resolvedDurationSec = effDurSec

                val sizeBytes = item.long("size") ?: -1L
                val avgBitrateRaw = item.double("avgBitrate")
                val tbr =
                    when {
                        sizeBytes > 0L && effDurSec > 0.0 -> sizeBytes * 8.0 / effDurSec / 1000.0
                        avgBitrateRaw != null && avgBitrateRaw > 0.0 ->
                            if (avgBitrateRaw > 100_000.0) avgBitrateRaw / 1000.0 else avgBitrateRaw
                        else -> null
                    }
                val rawCodec = item.string("videoCodec")?.trim().orEmpty().lowercase(Locale.ROOT)
                val vcodec =
                    when {
                        rawCodec.contains("hevc") || rawCodec.contains("hvc") || rawCodec.contains("265") ->
                            "hvc1"
                        rawCodec.contains("264") || rawCodec.contains("avc") -> "avc1"
                        rawCodec.contains("av1") || rawCodec.contains("av01") -> "av01"
                        else -> defaultVcodec
                    }

                entries.add(
                    XiaohongshuFormatEntry(
                        format =
                            Format(
                                formatId = "xhs-$streamKey-${idx + 1}",
                                format = label,
                                ext = "mp4",
                                vcodec = vcodec,
                                acodec = "mp4a.40.2",
                                url = masterUrl,
                                width = w.takeIf { it > 0 }?.toDouble(),
                                height = h.takeIf { it > 0 }?.toDouble(),
                                fps = item.double("fps"),
                                fileSize = sizeBytes.takeIf { it > 0L }?.toDouble(),
                                tbr = tbr,
                            ),
                        codecRank = codecRank,
                        maxDim = maxOf(w, h),
                        sizeBytes = sizeBytes,
                    )
                )
            }
        }

        // h265 无水印流排在 h264 后，FormatPage 倒序展示时无水印优先置顶。
        collectStream("h264", codecRank = 0, defaultVcodec = "avc1")
        collectStream("h265", codecRank = 1, defaultVcodec = "hvc1")
        if (entries.isEmpty()) {
            collectStream("av1", codecRank = 0, defaultVcodec = "av01")
        }

        val originKey = videoObj?.obj("consumer")?.string("originVideoKey")?.trim()
        val originVideoUrl =
            originKey
                ?.takeIf {
                    XHS_ORIGIN_KEY_REGEX.matches(it) &&
                        !it.contains("..") &&
                        !it.startsWith("/")
                }
                ?.let { XHS_ORIGIN_CDN_PREFIX + it }

        if (entries.isEmpty() && originVideoUrl == null) {
            val imageList = note.arr("imageList")
            if (imageList != null && imageList.isNotEmpty()) {
                throw ShortVideoException(
                    "$ERROR_IMAGE_POST_PREFIX: 暂不支持小红书图文/图集笔记，仅支持视频",
                    allowYtdlpFallback = false,
                )
            }
            if (finalUrl.contains("/404") || !finalUrl.contains("xsec_token=")) {
                throw ShortVideoException(
                    "$ERROR_XHS_TOKEN_PREFIX: 小红书链接缺少或过期校验参数，请重新分享复制链接",
                    allowYtdlpFallback = false,
                )
            }
            throw ShortVideoException("xiaohongshu no playable media", allowYtdlpFallback = true)
        }

        val sortedFormats =
            entries
                .sortedWith(
                    compareBy<XiaohongshuFormatEntry> { it.codecRank }
                        .thenBy { it.maxDim }
                        .thenBy { it.sizeBytes }
                )
                .map { it.format }
        val firstFmt = sortedFormats.lastOrNull()

        val info =
            VideoInfo(
                id = noteId,
                title = title,
                formats = sortedFormats,
                requestedFormats = firstFmt?.let { listOf(it) }.orEmpty(),
                thumbnail = thumbnail,
                uploader = uploader,
                duration = resolvedDurationSec.takeIf { it > 0.0 },
                webpageUrl = finalUrl,
                originalUrl = originalUrl,
                extractor = EXTRACTOR_XIAOHONGSHU,
                extractorKey = "Xiaohongshu",
                uploadDate = uploadDate,
                epoch = epoch,
                ext = "mp4",
                vcodec = firstFmt?.vcodec.orEmpty(),
                acodec = firstFmt?.acodec.orEmpty(),
                width = firstFmt?.width,
                height = firstFmt?.height,
                fileSize = firstFmt?.fileSize,
                tbr = firstFmt?.tbr,
                fps = firstFmt?.fps,
            )
        return XiaohongshuParsed(
            videoInfo = info,
            backupMap = backupMap,
            originVideoUrl = originVideoUrl,
            durationSec = resolvedDurationSec,
        )
    }

    private fun resolveHaokan(
        rawUrl: String,
        preferences: DownloadPreferences,
        taskKey: String?,
    ): VideoInfo {
        val noRedirectClient = buildClient(preferences, followRedirects = false)
        val normalizedUrl = upgradeToHttps(rawUrl)
        val vid =
            extractHaokanVid(normalizedUrl)
                ?: followShortLinkForHaokanVid(noRedirectClient, normalizedUrl, taskKey)
        val apiUrl = "https://haokan.baidu.com/v?_format=json&vid=$vid"
        val req =
            Request.Builder()
                .url(validateHttpUrl(apiUrl))
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .get()
                .build()
        val call = noRedirectClient.newCall(req)
        registerCall(taskKey, call)
        val bodyText =
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw ShortVideoException(
                            "haokan HTTP ${resp.code}",
                            allowYtdlpFallback = true,
                        )
                    }
                    resp.body?.string().orEmpty()
                }
            } catch (e: IOException) {
                if (call.isCanceled()) throw YoutubeDL.CanceledException()
                throw e
            } finally {
                unregisterCall(taskKey, call)
            }

        val parsed = parseHaokanResponse(bodyText, rawUrl, vid)
        val sortedFormats = parsed.formats.orEmpty()
        val bestFormat = selectPreferredFormat(sortedFormats, preferences.videoResolution)
        return parsed.copy(
            requestedFormats = listOf(bestFormat),
            vcodec = bestFormat.vcodec,
            acodec = bestFormat.acodec,
            width = bestFormat.width,
            height = bestFormat.height,
            fileSize = bestFormat.fileSize,
            tbr = bestFormat.tbr,
        )
    }

    private fun followShortLinkForHaokanVid(
        noRedirectClient: OkHttpClient,
        startUrl: String,
        taskKey: String?,
    ): String {
        var current = upgradeToHttps(startUrl)
        repeat(4) {
            val httpUrl = validateHttpUrl(current)
            val req =
                Request.Builder()
                    .url(httpUrl)
                    .header("User-Agent", MOBILE_USER_AGENT)
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .get()
                    .build()
            val call = noRedirectClient.newCall(req)
            registerCall(taskKey, call)
            val location =
                try {
                    call.execute().use { resp ->
                        if (resp.isRedirect) {
                            val rawLoc = resp.header("Location") ?: return@use null
                            httpUrl.resolve(rawLoc)?.toString()
                        } else {
                            null
                        }
                    }
                } finally {
                    unregisterCall(taskKey, call)
                }
                    ?: throw ShortVideoException(
                        "haokan vid not found",
                        allowYtdlpFallback = true,
                    )
            extractHaokanVid(location)?.let { return it }
            current = upgradeToHttps(location)
        }
        throw ShortVideoException("haokan vid not found", allowYtdlpFallback = true)
    }

    internal fun parseHaokanResponse(
        jsonText: String,
        originalUrl: String,
        fallbackVid: String,
    ): VideoInfo {
        val root = json.parseToJsonElement(jsonText.trim()).jsonObject
        val errno = root.int("errno") ?: -1
        if (errno != 0) {
            val errMsg = root.string("error")?.takeIf { it.isNotBlank() } ?: "errno=$errno"
            throw ShortVideoException(
                "video unavailable: 好看视频不可用 ($errMsg)",
                allowYtdlpFallback = false,
            )
        }
        val cur =
            root.obj("data")?.obj("apiData")?.obj("curVideoMeta")
                ?: throw ShortVideoException(
                    "haokan curVideoMeta missing",
                    allowYtdlpFallback = true,
                )

        val videoId = cur.string("id")?.takeIf { it.isNotBlank() } ?: fallbackVid
        val title = cur.string("title")?.trim()?.takeIf { it.isNotEmpty() } ?: "好看视频_$videoId"
        val uploader =
            cur.obj("mth")?.string("author_name")?.trim()?.takeIf { it.isNotEmpty() }
                ?: cur.string("source_name")?.trim().orEmpty()
        val durationSec = cur.double("duration")?.takeIf { it > 0.0 } ?: 0.0
        val publishTime = cur.long("publish_time")?.takeIf { it > 0L }
        val epoch = publishTime?.toInt()
        val uploadDate = publishTime?.let { formatUploadDate(it * 1000L) }
        val thumbnail = cur.string("poster")?.takeIf { isValidHttpUrlString(it) }?.let { upgradeToHttps(it) }

        val entries = mutableListOf<HaokanFormatEntry>()
        val seenPaths = mutableSetOf<String>()

        cur.arr("clarityUrl")?.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: return@forEachIndexed
            val rawUrl = obj.string("url")?.takeIf { isValidHttpUrlString(it) } ?: return@forEachIndexed
            val url = upgradeToHttps(rawUrl)
            val dedupPath =
                runCatching {
                    val u = URI(url)
                    "${u.host}${u.path}"
                }.getOrDefault(url)
            if (dedupPath in seenPaths) return@forEachIndexed
            seenPaths.add(dedupPath)

            val hwParts = obj.string("vodVideoHW")?.split("$$").orEmpty()
            val height = hwParts.getOrNull(0)?.toIntOrNull()?.takeIf { it > 0 } ?: 0
            val width = hwParts.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: 0
            val shortSide = if (width > 0 && height > 0) minOf(width, height) else maxOf(width, height)
            val keyName = obj.string("key")?.trim()?.takeIf { it.isNotEmpty() } ?: "q$idx"
            val titleLabel = obj.string("title")?.trim().orEmpty()
            val label =
                buildString {
                    if (shortSide > 0) append("${shortSide}P")
                    if (titleLabel.isNotEmpty()) {
                        if (isNotEmpty()) append(' ')
                        append(titleLabel)
                    }
                    if (isEmpty()) append(keyName)
                }
            val sizeBytes =
                obj.double("videoSize")?.takeIf { it > 0.0 }?.let { (it * 1024.0 * 1024.0).toLong() }
                    ?: -1L
            val tbr =
                obj.double("videoBps")?.takeIf { it > 0.0 }
                    ?: if (sizeBytes > 0L && durationSec > 0.0) {
                        sizeBytes * 8.0 / durationSec / 1000.0
                    } else {
                        null
                    }
            val rank = obj.int("rank") ?: idx

            entries.add(
                HaokanFormatEntry(
                    format =
                        Format(
                            formatId = "hk-$keyName",
                            format = label,
                            ext = "mp4",
                            vcodec = "avc1",
                            acodec = "mp4a.40.2",
                            url = url,
                            width = width.takeIf { it > 0 }?.toDouble(),
                            height = height.takeIf { it > 0 }?.toDouble(),
                            fileSize = sizeBytes.takeIf { it > 0L }?.toDouble(),
                            tbr = tbr,
                        ),
                    rank = rank,
                    maxDim = maxOf(width, height),
                    sizeBytes = sizeBytes,
                )
            )
        }

        if (entries.isEmpty()) {
            val fallbackUrl =
                cur.string("playurl")?.takeIf { isValidHttpUrlString(it) }?.let { upgradeToHttps(it) }
            if (fallbackUrl != null) {
                entries.add(
                    HaokanFormatEntry(
                        format =
                            Format(
                                formatId = "hk-playurl",
                                format = "默认画质",
                                ext = "mp4",
                                vcodec = "avc1",
                                acodec = "mp4a.40.2",
                                url = fallbackUrl,
                            ),
                        rank = 0,
                        maxDim = 0,
                        sizeBytes = -1L,
                    )
                )
            }
        }

        if (entries.isEmpty()) {
            throw ShortVideoException("haokan no playable format", allowYtdlpFallback = true)
        }

        // 按 rank 升序排列，FormatPage 倒序展示时蓝光 1080P 排在最前。
        val sortedFormats =
            entries
                .sortedWith(
                    compareBy<HaokanFormatEntry> { it.rank }
                        .thenBy { it.maxDim }
                        .thenBy { it.sizeBytes }
                )
                .map { it.format }
        val best = sortedFormats.last()

        return VideoInfo(
            id = videoId,
            title = title,
            formats = sortedFormats,
            requestedFormats = listOf(best),
            thumbnail = thumbnail,
            uploader = uploader,
            duration = durationSec.takeIf { it > 0.0 },
            webpageUrl = "https://haokan.baidu.com/v?vid=$videoId",
            originalUrl = originalUrl,
            extractor = EXTRACTOR_HAOKAN,
            extractorKey = "Haokan",
            uploadDate = uploadDate,
            epoch = epoch,
            ext = "mp4",
            vcodec = best.vcodec,
            acodec = best.acodec,
            width = best.width,
            height = best.height,
            fileSize = best.fileSize,
            tbr = best.tbr,
        )
    }

    private fun probeXiaohongshuOrigin(
        client: OkHttpClient,
        originUrl: String,
        taskKey: String?,
    ): ProbedMedia? {
        val probeClient =
            client
                .newBuilder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        val httpUrl = runCatching { validateHttpUrl(upgradeToHttps(originUrl)) }.getOrNull()
            ?: return null
        val req =
            Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Range", "bytes=0-15")
                .get()
                .build()
        val call = probeClient.newCall(req)
        registerCall(taskKey, call)
        return try {
            call.execute().use { resp ->
                if (resp.code != 206 && resp.code != 200) return@use null
                val finalUrl = upgradeToHttps(resp.request.url.toString())
                if (!isValidHttpUrlString(finalUrl)) return@use null
                val crTotal =
                    resp.header("Content-Range")?.let {
                        CONTENT_RANGE_TOTAL_REGEX.find(it)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    }
                val size =
                    crTotal
                        ?: if (resp.code == 200) {
                            resp.header("Content-Length")?.toLongOrNull() ?: -1L
                        } else {
                            -1L
                        }
                val body = resp.body ?: return@use null
                val buf = ByteArray(16)
                var read = 0
                val input = body.byteStream()
                while (read < buf.size) {
                    val n = input.read(buf, read, buf.size - read)
                    if (n <= 0) break
                    read += n
                }
                if (resp.code == 200 && size > 64L * 1024L) {
                    call.cancel()
                }
                if (read < 8 || !containsFtypSignature(buf, read) || size <= 0L) {
                    return@use null
                }
                ProbedMedia(finalUrl = finalUrl, fileSize = size)
            }
        } catch (e: IOException) {
            if (call.isCanceled()) throw YoutubeDL.CanceledException()
            null
        } finally {
            unregisterCall(taskKey, call)
        }
    }

    private fun containsFtypSignature(buf: ByteArray, length: Int): Boolean {
        if (length < 4) return false
        for (i in 0..length - 4) {
            if (
                buf[i] == 0x66.toByte() &&
                    buf[i + 1] == 0x74.toByte() &&
                    buf[i + 2] == 0x79.toByte() &&
                    buf[i + 3] == 0x70.toByte()
            ) {
                return true
            }
        }
        return false
    }

    fun selectFormatForDownload(videoInfo: VideoInfo, preferences: DownloadPreferences): Format? {
        val formats = videoInfo.formats.orEmpty()
        if (preferences.formatIdString.isNotEmpty()) {
            formats.firstOrNull { it.formatId == preferences.formatIdString }?.let { return it }
        }
        return videoInfo.requestedFormats?.firstOrNull() ?: formats.lastOrNull()
    }

    fun buildSafeOutputBaseName(videoInfo: VideoInfo, preferences: DownloadPreferences): String {
        val rawTitle = preferences.newTitle.ifEmpty { videoInfo.title }
        val cleaned =
            rawTitle
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .trim()
                .let { FileUtil.sanitizeFileName(it) }
        val truncatedTitle = truncateUtf8Bytes(cleaned, 140).trimEnd('.', ' ', '_')
            .ifEmpty { videoInfo.id.ifEmpty { "video" } }
        val includeId =
            videoInfo.id.isNotBlank() &&
                (preferences.outputTemplate.contains("%(id)") ||
                    preferences.outputTemplate == DownloadUtil.OUTPUT_TEMPLATE_DEFAULT)
        return if (includeId) "$truncatedTitle [${videoInfo.id}]" else truncatedTitle
    }

    fun downloadDirect(
        context: Context,
        videoInfo: VideoInfo,
        taskId: String,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<File> = runCatching {
        val destDir =
            File(
                buildString {
                    when {
                        preferences.sdcard -> append(context.getSdcardTempDir(videoInfo.id).absolutePath)
                        preferences.privateDirectory -> append(App.privateDownloadDir)
                        else -> append(App.videoDownloadDir)
                    }
                    if (preferences.subdirectoryExtractor && videoInfo.extractorKey.isNotBlank()) {
                        append('/').append(videoInfo.extractorKey)
                    }
                }
            )
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IOException("Permission denied: cannot create directory ${destDir.absolutePath}")
        }

        val availBefore = FileUtil.getAvailableBytes(destDir.absolutePath)
        if (availBefore in 0 until MIN_FREE_SPACE_BYTES) {
            throw IOException("$LOW_STORAGE_MARKER: ${context.getString(R.string.error_low_storage_space)}")
        }

        val initialFormat =
            selectFormatForDownload(videoInfo, preferences)
                ?: throw ShortVideoException("no direct media format selected", allowYtdlpFallback = false)
        val initialUrl =
            initialFormat.url?.takeIf { isValidHttpUrlString(it) }
                ?: throw ShortVideoException("direct media url empty", allowYtdlpFallback = false)

        val referer = resolveReferer(videoInfo.extractor)
        val baseName = buildSafeOutputBaseName(videoInfo, preferences)
        val finalFile = resolveUniqueFile(destDir, baseName, "mp4")
        val partFile = File(destDir, "${finalFile.name}.part")

        val client = buildClient(preferences, followRedirects = true)
        val candidateUrls = buildList {
            add(initialUrl)
            backupUrlsByDirectUrl[initialUrl]?.forEach { if (it != initialUrl) add(it) }
        }

        var lastError: Throwable? = null
        var retriedResolve = false
        var urlsToTry = candidateUrls

        while (true) {
            var shouldReResolve = false
            for (url in urlsToTry) {
                try {
                    streamToFile(
                        client = client,
                        mediaUrl = url,
                        referer = referer,
                        taskKey = taskId,
                        destDir = destDir,
                        partFile = partFile,
                        context = context,
                        preferences = preferences,
                        progressCallback = progressCallback,
                    )
                    commitPartFile(partFile, finalFile)
                    if (preferences.preserveUploadTime && (videoInfo.epoch ?: 0) > 0) {
                        finalFile.setLastModified(videoInfo.epoch!!.toLong() * 1000L)
                    }
                    return@runCatching finalFile
                } catch (canceled: YoutubeDL.CanceledException) {
                    partFile.delete()
                    throw canceled
                } catch (e: HttpStatusException) {
                    partFile.delete()
                    lastError = e
                    if (e.code == 403 || e.code == 404 || e.code == 410) {
                        shouldReResolve = true
                    }
                } catch (e: IOException) {
                    partFile.delete()
                    if (e.message?.contains(LOW_STORAGE_MARKER) == true) throw e
                    lastError = e
                }
            }

            if (shouldReResolve && !retriedResolve) {
                retriedResolve = true
                val sourceUrl = videoInfo.originalUrl ?: videoInfo.webpageUrl
                if (!sourceUrl.isNullOrBlank()) {
                    val refreshed = resolve(sourceUrl, preferences, taskId).getOrNull()
                    val refreshedFormat = refreshed?.let { selectFormatForDownload(it, preferences) }
                    val refreshedUrl = refreshedFormat?.url?.takeIf { isValidHttpUrlString(it) }
                    if (refreshedUrl != null) {
                        urlsToTry = buildList {
                            add(refreshedUrl)
                            backupUrlsByDirectUrl[refreshedUrl]?.forEach {
                                if (it != refreshedUrl) add(it)
                            }
                        }
                        continue
                    }
                }
            }
            throw (lastError ?: IOException("Direct download failed"))
        }
        @Suppress("UNREACHABLE_CODE")
        finalFile
    }

    private class HttpStatusException(val code: Int, message: String) : IOException(message)

    private fun streamToFile(
        client: OkHttpClient,
        mediaUrl: String,
        referer: String?,
        taskKey: String,
        destDir: File,
        partFile: File,
        context: Context,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ) {
        val httpUrl = validateHttpUrl(mediaUrl)
        val req =
            Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .apply {
                    if (!referer.isNullOrBlank()) header("Referer", referer)
                }
                .get()
                .build()

        val call = client.newCall(req)
        registerCall(taskKey, call)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw HttpStatusException(resp.code, "HTTP Error ${resp.code}: ${resp.message}")
                }
                val body = resp.body ?: throw IOException("Empty media response body")
                val totalBytes = body.contentLength()
                if (totalBytes > 0L) {
                    val avail = FileUtil.getAvailableBytes(destDir.absolutePath)
                    if (avail in 0 until (totalBytes + EXTRA_SPACE_MARGIN_BYTES)) {
                        throw IOException(
                            "$LOW_STORAGE_MARKER: ${context.getString(R.string.error_low_storage_space)}"
                        )
                    }
                }

                val limitBytesPerSec =
                    if (
                        preferences.rateLimit &&
                            preferences.maxDownloadRate.isNumberInRange(1, 1_000_000)
                    ) {
                        preferences.maxDownloadRate.toLong() * 1024L
                    } else {
                        0L
                    }

                val startNs = System.nanoTime()
                var lastReportNs = startNs
                var readBytes = 0L
                val buffer = ByteArray(64 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            if (Thread.currentThread().isInterrupted || call.isCanceled()) {
                                throw YoutubeDL.CanceledException()
                            }
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            output.write(buffer, 0, n)
                            readBytes += n

                            if (limitBytesPerSec > 0L) {
                                val expectedMs = (readBytes * 1000L) / limitBytesPerSec
                                val actualMs = (System.nanoTime() - startNs) / 1_000_000L
                                val sleepMs = expectedMs - actualMs
                                if (sleepMs > 5L) {
                                    try {
                                        Thread.sleep(min(sleepMs, 500L))
                                    } catch (_: InterruptedException) {
                                        throw YoutubeDL.CanceledException()
                                    }
                                }
                            }

                            val nowNs = System.nanoTime()
                            if (nowNs - lastReportNs >= 200_000_000L) {
                                lastReportNs = nowNs
                                val elapsedSec = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                                val speed = (readBytes / elapsedSec).toLong()
                                val pct =
                                    if (totalBytes > 0L) {
                                        (readBytes * 100f / totalBytes).coerceIn(0f, 99.9f)
                                    } else {
                                        -1f
                                    }
                                val eta =
                                    if (totalBytes > 0L && speed > 0L) {
                                        ((totalBytes - readBytes).coerceAtLeast(0L)) / speed
                                    } else {
                                        0L
                                    }
                                val text =
                                    if (totalBytes > 0L) {
                                        "${formatBytes(readBytes)} / ${formatBytes(totalBytes)} · ${formatBytes(speed)}/s"
                                    } else {
                                        "${formatBytes(readBytes)} · ${formatBytes(speed)}/s"
                                    }
                                progressCallback?.invoke(pct, eta, text)
                            }
                        }
                        output.flush()
                    }
                }

                if (readBytes <= 0L) {
                    throw IOException("Downloaded file is empty")
                }
                if (totalBytes > 0L && readBytes != totalBytes) {
                    throw IOException("Incomplete download: $readBytes/$totalBytes bytes")
                }
                val finalTotal = if (totalBytes > 0L) totalBytes else readBytes
                progressCallback?.invoke(
                    100f,
                    0L,
                    "${formatBytes(finalTotal)} / ${formatBytes(finalTotal)}",
                )
            }
        } catch (e: IOException) {
            if (call.isCanceled()) throw YoutubeDL.CanceledException()
            throw e
        } finally {
            unregisterCall(taskKey, call)
        }
    }

    private fun commitPartFile(partFile: File, finalFile: File) {
        if (partFile.renameTo(finalFile)) return
        partFile.inputStream().use { input ->
            FileOutputStream(finalFile).use { output -> input.copyTo(output) }
        }
        partFile.delete()
    }

    private fun resolveUniqueFile(dir: File, baseName: String, ext: String): File {
        var candidate = File(dir, "$baseName.$ext")
        var idx = 1
        while (candidate.exists() && idx < 1000) {
            candidate = File(dir, "$baseName ($idx).$ext")
            idx++
        }
        return candidate
    }

    private fun fetchText(
        client: OkHttpClient,
        url: String,
        referer: String?,
        taskKey: String?,
    ): Pair<String, String> {
        val httpUrl = validateHttpUrl(url)
        val req =
            Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                )
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .get()
                .build()
        val call = client.newCall(req)
        registerCall(taskKey, call)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw ShortVideoException("HTTP ${resp.code}", allowYtdlpFallback = true)
                }
                return resp.request.url.toString() to resp.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            if (call.isCanceled()) throw YoutubeDL.CanceledException()
            throw e
        } finally {
            unregisterCall(taskKey, call)
        }
    }

    private fun probeMedia(
        client: OkHttpClient,
        url: String,
        referer: String?,
        taskKey: String?,
    ): ProbedMedia? {
        val probeClient =
            client.newBuilder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
        val httpUrl = runCatching { validateHttpUrl(url) }.getOrNull() ?: return null

        // 优先 GET Range: bytes=0-0，部分 CDN 对 HEAD 返回 403/405。
        val getReq =
            Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Range", "bytes=0-0")
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .get()
                .build()
        runProbeRequest(probeClient, getReq, taskKey)?.let { return it }

        val headReq =
            Request.Builder()
                .url(httpUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
                .head()
                .build()
        return runProbeRequest(probeClient, headReq, taskKey)
    }

    private fun runProbeRequest(
        probeClient: OkHttpClient,
        req: Request,
        taskKey: String?,
    ): ProbedMedia? {
        val call = probeClient.newCall(req)
        registerCall(taskKey, call)
        return try {
            call.execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use null
                val finalUrl = resp.request.url.toString()
                if (!isValidHttpUrlString(finalUrl)) return@use null
                val crTotal =
                    resp.header("Content-Range")?.let {
                        CONTENT_RANGE_TOTAL_REGEX.find(it)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    }
                val size =
                    crTotal
                        ?: if (resp.code == 200) {
                            resp.header("Content-Length")?.toLongOrNull() ?: -1L
                        } else {
                            -1L
                        }
                ProbedMedia(finalUrl = finalUrl, fileSize = size)
            }
        } catch (e: IOException) {
            if (call.isCanceled()) throw YoutubeDL.CanceledException()
            null
        } finally {
            unregisterCall(taskKey, call)
        }
    }

    private fun selectPreferredFormat(formats: List<Format>, videoResolution: Int): Format {
        if (formats.size == 1) return formats.first()
        val targetHeight =
            when (videoResolution) {
                1 -> 2160
                2 -> 1440
                3 -> 1080
                4 -> 720
                5 -> 480
                6 -> 360
                7 -> return formats.first()
                else -> return formats.last()
            }
        val withinTarget =
            formats.filter { fmt ->
                val shortSide = minOf(fmt.width ?: 0.0, fmt.height ?: 0.0)
                shortSide in 1.0..targetHeight.toDouble()
            }
        return withinTarget.lastOrNull() ?: formats.first()
    }

    private fun buildClient(
        preferences: DownloadPreferences,
        followRedirects: Boolean,
    ): OkHttpClient {
        val builder =
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(followRedirects)
                .followSslRedirects(followRedirects)

        if (preferences.proxy && preferences.proxyUrl.isNotBlank()) {
            parseProxy(preferences.proxyUrl)?.let { builder.proxy(it) }
        }
        if (preferences.forceIpv4) {
            builder.dns(
                object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        val all = Dns.SYSTEM.lookup(hostname)
                        val v4 = all.filterIsInstance<Inet4Address>()
                        return v4.ifEmpty { all }
                    }
                }
            )
        }
        return builder.build()
    }

    private fun parseProxy(rawProxy: String): Proxy? =
        runCatching {
                val uri = URI(rawProxy.trim())
                val host = uri.host ?: return null
                val port = if (uri.port > 0) uri.port else return null
                val type =
                    when (uri.scheme?.lowercase(Locale.ROOT)) {
                        "socks", "socks4", "socks5", "socks5h" -> Proxy.Type.SOCKS
                        "http", "https" -> Proxy.Type.HTTP
                        else -> return null
                    }
                Proxy(type, InetSocketAddress(host, port))
            }
            .getOrNull()

    private fun validateHttpUrl(raw: String): HttpUrl {
        val parsed = raw.toHttpUrlOrNull()
        if (parsed == null || (parsed.scheme != "http" && parsed.scheme != "https")) {
            throw ShortVideoException("Invalid non-HTTP URL", allowYtdlpFallback = false)
        }
        return parsed
    }

    private fun isValidHttpUrlString(raw: String): Boolean {
        val parsed = raw.toHttpUrlOrNull() ?: return false
        return parsed.scheme == "http" || parsed.scheme == "https"
    }

    private fun registerCall(taskKey: String?, call: Call) {
        if (!taskKey.isNullOrBlank()) {
            activeCalls[taskKey] = call
        }
    }

    private fun unregisterCall(taskKey: String?, call: Call) {
        if (!taskKey.isNullOrBlank()) {
            activeCalls.remove(taskKey, call)
        }
    }

    private fun pickPreferredImageUrl(arr: JsonArray?): String? {
        val urls = arr?.mapNotNull { it.stringValue()?.takeIf { u -> isValidHttpUrlString(u) } }.orEmpty()
        return urls.firstOrNull { !it.contains(".webp", ignoreCase = true) } ?: urls.firstOrNull()
    }

    internal fun truncateUtf8Bytes(input: String, maxBytes: Int): String {
        if (input.toByteArray(Charsets.UTF_8).size <= maxBytes) return input
        val sb = StringBuilder()
        var used = 0
        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charStr = String(Character.toChars(cp))
            val bLen = charStr.toByteArray(Charsets.UTF_8).size
            if (used + bLen > maxBytes) break
            sb.append(charStr)
            used += bLen
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    private fun formatUploadDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        return sdf.format(Date(epochMs))
    }

    private fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.double(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonElement.stringValue(): String? = (this as? JsonPrimitive)?.contentOrNull
}
