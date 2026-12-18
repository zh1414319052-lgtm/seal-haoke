package com.junkfood.seal.util

import com.junkfood.seal.ui.page.settings.network.Cookie
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortVideoResolverTest {

    @Test
    fun detectPlatform_recognizesDouyinKuaishouAndRejectsOthers() {
        assertEquals(
            ShortVideoResolver.Platform.DOUYIN,
            ShortVideoResolver.detectPlatform("https://v.douyin.com/abc123/"),
        )
        assertEquals(
            ShortVideoResolver.Platform.DOUYIN,
            ShortVideoResolver.detectPlatform("https://www.douyin.com/video/7720603646823550208"),
        )
        assertEquals(
            ShortVideoResolver.Platform.DOUYIN,
            ShortVideoResolver.detectPlatform("https://www.douyin.com/jingxuan?modal_id=7555093909760789812"),
        )
        assertEquals(
            ShortVideoResolver.Platform.DOUYIN,
            ShortVideoResolver.detectPlatform("https://www.iesdouyin.com/share/video/7720603646823550208/"),
        )
        assertEquals(
            ShortVideoResolver.Platform.DOUYIN,
            ShortVideoResolver.detectPlatform("https://m.douyin.com/share/video/7720603646823550208"),
        )
        assertEquals(
            ShortVideoResolver.Platform.KUAISHOU,
            ShortVideoResolver.detectPlatform("https://v.kuaishou.com/xYz123"),
        )
        assertEquals(
            ShortVideoResolver.Platform.KUAISHOU,
            ShortVideoResolver.detectPlatform("https://www.kuaishou.com/short-video/3xaz5gcx2mny6ha"),
        )
        assertEquals(
            ShortVideoResolver.Platform.KUAISHOU,
            ShortVideoResolver.detectPlatform("https://m.gifshow.com/fw/photo/3xaz5gcx2mny6ha"),
        )
        assertEquals(
            ShortVideoResolver.Platform.KUAISHOU,
            ShortVideoResolver.detectPlatform("https://m.chenzhongtech.com/fw/photo/3xaz5gcx2mny6ha"),
        )
        assertNull(ShortVideoResolver.detectPlatform("https://www.bilibili.com/video/BV1GJ411x7h7"))
        assertNull(ShortVideoResolver.detectPlatform("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(ShortVideoResolver.detectPlatform("javascript:alert(1)"))
    }

    @Test
    fun extractDouyinVideoId_handlesModalAndPaths() {
        assertEquals(
            "7555093909760789812",
            ShortVideoResolver.extractDouyinVideoId(
                "https://www.douyin.com/jingxuan?modal_id=7555093909760789812&from=web"
            ),
        )
        assertEquals(
            "7720603646823550208",
            ShortVideoResolver.extractDouyinVideoId(
                "https://www.iesdouyin.com/share/video/7720603646823550208/?region=CN"
            ),
        )
        assertEquals(
            "7720622179963948303",
            ShortVideoResolver.extractDouyinVideoId(
                "https://www.douyin.com/video/7720622179963948303"
            ),
        )
        assertNull(ShortVideoResolver.extractDouyinVideoId("https://v.douyin.com/iAbCdEf/"))
    }

    @Test
    fun findURLsFromString_extractsMixedChineseShareText() {
        val dyShare = "4.82 复制打开抖音，看看【作者的作品】海贼王解说 https://v.douyin.com/iAbC123/ 08/19"
        val ksShare = "快手精彩视频 https://v.kuaishou.com/9xAbCd 复制此链接打开快手"
        assertEquals(listOf("https://v.douyin.com/iAbC123/"), findURLsFromString(dyShare))
        assertEquals(listOf("https://v.kuaishou.com/9xAbCd"), findURLsFromString(ksShare))
    }

    @Test
    fun parseDouyinRouterData_parsesPlayUrlWithoutWatermark() {
        val jsonText =
            """
            {
              "loaderData": {
                "video_layout": {},
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "7720622179963948303",
                      "desc": "测试抖音标题",
                      "create_time": 1797593126,
                      "author": { "nickname": "测试作者" },
                      "video": {
                        "duration": 15500,
                        "width": 1920,
                        "height": 1080,
                        "cover": { "url_list": ["https://example.com/c.webp", "https://example.com/c.jpg"] },
                        "play_addr": {
                          "url_list": ["https://aweme.snssdk.com/aweme/v1/playwm/?video_id=v123&ratio=720p&line=0"]
                        }
                      }
                    }],
                    "filter_list": []
                  }
                }
              }
            }
            """.trimIndent()
        val parsed =
            ShortVideoResolver.parseDouyinRouterData(
                jsonText = jsonText,
                videoId = "7720622179963948303",
                originalUrl = "https://www.douyin.com/video/7720622179963948303",
            )
        assertEquals("7720622179963948303", parsed.videoId)
        assertEquals("测试抖音标题", parsed.title)
        assertEquals("测试作者", parsed.uploader)
        assertEquals(15.5, parsed.durationSec, 0.001)
        assertEquals("https://example.com/c.jpg", parsed.thumbnail)
        assertTrue(parsed.playUrl.contains("/play/"))
        assertFalse(parsed.playUrl.contains("playwm"))
        assertNotNull(parsed.uploadDate)
    }

    @Test
    fun parseDouyinRouterData_rejectsImagePostAndFilteredVideo() {
        val imageJson =
            """
            {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [{
                      "aweme_id": "1234567890123456789",
                      "desc": "图文作品",
                      "images": [{ "url_list": ["https://example.com/1.jpg"] }]
                    }]
                  }
                }
              }
            }
            """.trimIndent()
        try {
            ShortVideoResolver.parseDouyinRouterData(imageJson, "1234567890123456789", "https://www.douyin.com/video/1234567890123456789")
            throw AssertionError("Expected ShortVideoException for image post")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains(ShortVideoResolver.ERROR_IMAGE_POST_PREFIX))
        }

        val filteredJson =
            """
            {
              "loaderData": {
                "video_(id)/page": {
                  "videoInfoRes": {
                    "item_list": [],
                    "filter_list": [{
                      "aweme_id": "1234567890123456789",
                      "filter_reason": "status_deleted",
                      "detail_msg": "作品已删除"
                    }]
                  }
                }
              }
            }
            """.trimIndent()
        try {
            ShortVideoResolver.parseDouyinRouterData(filteredJson, "1234567890123456789", "https://www.douyin.com/video/1234567890123456789")
            throw AssertionError("Expected ShortVideoException for filtered video")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains("作品已删除"))
        }
    }

    @Test
    fun parseKuaishouInitState_sortsManifestAndFallsBackToMainMv() {
        val manifestJson =
            """
            {
              "obfuscatedKey": {
                "result": 1,
                "photo": {
                  "photoId": "3xaz5gcx2mny6ha",
                  "caption": "快手标题\u00A0#测试",
                  "userName": "快手作者",
                  "duration": 11566,
                  "timestamp": 1790221365956,
                  "width": 720,
                  "height": 960,
                  "coverUrls": [{ "url": "https://p5.a.yximgs.com/cover.jpg" }],
                  "manifest": {
                    "adaptationSet": [{
                      "representation": [
                        {
                          "id": "2",
                          "qualityLabel": "高清",
                          "width": 720,
                          "height": 960,
                          "fileSize": 743425,
                          "videoCodec": "hevc",
                          "url": "https://tymov-s.a.kwimgs.com/hevc.mp4"
                        },
                        {
                          "id": "1",
                          "qualityLabel": "高清",
                          "width": 720,
                          "height": 960,
                          "fileSize": 1454466,
                          "avgBitrate": 1005,
                          "videoCodec": "avc1",
                          "url": "https://tymov-s.a.kwimgs.com/avc.mp4",
                          "backupUrl": ["https://backup.a.kwimgs.com/avc.mp4"]
                        }
                      ]
                    }]
                  }
                }
              }
            }
            """.trimIndent()
        val parsed =
            ShortVideoResolver.parseKuaishouInitState(
                jsonText = manifestJson,
                originalUrl = "https://www.kuaishou.com/short-video/3xaz5gcx2mny6ha",
                finalUrl = "https://m.gifshow.com/fw/photo/3xaz5gcx2mny6ha",
            )
        val formats = parsed.videoInfo.formats.orEmpty()
        assertEquals(2, formats.size)
        // H.264 排在末尾（FormatPage 倒序后置顶）
        assertEquals("avc1", formats.last().vcodec)
        assertEquals("hvc1", formats.first().vcodec)
        assertTrue((formats.last().tbr ?: 0.0) > 500.0)
        assertEquals(
            listOf("https://backup.a.kwimgs.com/avc.mp4"),
            parsed.backupMap["https://tymov-s.a.kwimgs.com/avc.mp4"],
        )
        assertEquals("快手标题 #测试", parsed.videoInfo.title)
        assertEquals(ShortVideoResolver.EXTRACTOR_KUAISHOU, parsed.videoInfo.extractor)

        val fallbackJson =
            """
            {
              "k": {
                "result": 1,
                "photo": {
                  "photoId": "3xbackup123",
                  "caption": "回退测试",
                  "mainMvUrls": [{ "url": "https://tymov2.a.kwimgs.com/main.mp4" }]
                }
              }
            }
            """.trimIndent()
        val fallbackParsed =
            ShortVideoResolver.parseKuaishouInitState(
                jsonText = fallbackJson,
                originalUrl = "https://v.kuaishou.com/abc",
                finalUrl = "https://m.gifshow.com/fw/photo/3xbackup123",
            )
        assertEquals(
            "https://tymov2.a.kwimgs.com/main.mp4",
            fallbackParsed.videoInfo.formats?.single()?.url,
        )
    }

    @Test
    fun parseKuaishouInitState_rejectsErrorResultAndAtlasPost() {
        val errJson = """{"k":{"result":400,"photo":{}}}"""
        try {
            ShortVideoResolver.parseKuaishouInitState(errJson, "https://v.kuaishou.com/a", "https://m.gifshow.com/fw/photo/a")
            throw AssertionError("Expected ShortVideoException for result!=1")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
        }

        val atlasJson =
            """
            {
              "k": {
                "result": 1,
                "photo": {
                  "photoId": "3xatlas123",
                  "ext_params": { "atlas": { "list": ["a.jpg", "b.jpg"] } },
                  "mainMvUrls": []
                }
              }
            }
            """.trimIndent()
        try {
            ShortVideoResolver.parseKuaishouInitState(atlasJson, "https://v.kuaishou.com/a", "https://m.gifshow.com/fw/photo/3xatlas123")
            throw AssertionError("Expected ShortVideoException for atlas post")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains(ShortVideoResolver.ERROR_IMAGE_POST_PREFIX))
        }
    }

    @Test
    fun cookieSerialization_preservesSevenColumnsAndConvertsChromiumExpiry() {
        val emptyValCookie =
            Cookie(
                domain = ".www.douyin.com",
                name = "empty_flag",
                value = "",
                includeSubdomains = true,
                path = "/",
                secure = false,
                expiry = 0L,
            )
        val line = emptyValCookie.toNetscapeCookieString()
        val parts = line.split('\t')
        assertEquals(7, parts.size)
        assertEquals("empty_flag", parts[5])
        assertEquals("", parts[6])

        assertEquals(0L, DownloadUtil.chromiumExpiryToUnixSeconds(0L))
        assertEquals(0L, DownloadUtil.chromiumExpiryToUnixSeconds(-5L))
        // 13410000000000000 us since 1601-01-01 -> (13410000000 - 11644473600) = 1765526400
        assertEquals(1_765_526_400L, DownloadUtil.chromiumExpiryToUnixSeconds(13_410_000_000_000_000L))
        assertEquals(1_765_526_400L, DownloadUtil.chromiumExpiryToUnixSeconds(1_765_526_400L))
    }
}
