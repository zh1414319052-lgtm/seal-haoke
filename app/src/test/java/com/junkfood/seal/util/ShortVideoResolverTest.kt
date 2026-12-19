package com.junkfood.seal.util

import com.junkfood.seal.R
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.compareQueueEntries
import com.junkfood.seal.ui.page.settings.network.Cookie
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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

    @Test
    fun detectPlatform_recognizesXiaohongshuRednoteAndRejectsWechatSph() {
        val xhsUrls =
            listOf(
                "http://xhslink.com/o/7TExNPA5QDJ",
                "https://www.xhslink.com/a/abc123",
                "https://xhslink.cn/o/7TExNPA5QDJ",
                "https://www.xhslink.cn/o/7TExNPA5QDJ",
                "https://xiaohongshu.com/explore/69ce30d3000000002100791c",
                "https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=abc=",
                "https://m.xiaohongshu.com/discovery/item/69ce30d3000000002100791c",
                "https://rednote.com/explore/69ce30d3000000002100791c",
                "https://www.rednote.com/explore/69ce30d3000000002100791c",
                "https://m.rednote.com/discovery/item/69ce30d3000000002100791c",
            )
        for (url in xhsUrls) {
            assertEquals(url, ShortVideoResolver.Platform.XIAOHONGSHU, ShortVideoResolver.detectPlatform(url))
        }
        assertNull(ShortVideoResolver.detectPlatform("https://weixin.qq.com/sph/Axv548mzBF"))
        assertNull(
            ShortVideoResolver.detectPlatform(
                "https://channels.weixin.qq.com/finder-preview/pages/sph?id=Axv548mzBF"
            )
        )
    }

    @Test
    fun findURLsFromString_extractsXiaohongshuShareTextAndToken() {
        val shareShort = "78 复制打开小红书，看【测试笔记】 http://xhslink.com/o/7TExNPA5QDJ 精彩内容"
        assertEquals(listOf("http://xhslink.com/o/7TExNPA5QDJ"), findURLsFromString(shareShort))
        val shareToken =
            "看这个视频 https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=ABQNiuPr9iBog5WzaYReZHkB_M-H0_ueF_FpSximzkuxc= 快来看"
        assertEquals(
            listOf(
                "https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=ABQNiuPr9iBog5WzaYReZHkB_M-H0_ueF_FpSximzkuxc="
            ),
            findURLsFromString(shareToken),
        )
    }

    @Test
    fun sanitizeJsUndefined_andUpgradeToHttps_preserveStringContents() {
        val raw = """{"a":undefined,"b":[1,undefined],"t":"title undefined test","u":"undefined_key"}"""
        assertEquals(
            """{"a":null,"b":[1,null],"t":"title undefined test","u":"undefined_key"}""",
            ShortVideoResolver.sanitizeJsUndefined(raw),
        )
        assertEquals(
            "https://sns-video-v6.xhscdn.com/a.mp4",
            ShortVideoResolver.upgradeToHttps("http://sns-video-v6.xhscdn.com/a.mp4"),
        )
        assertEquals(
            "https://sns-video-v6.xhscdn.com/a.mp4",
            ShortVideoResolver.upgradeToHttps("https://sns-video-v6.xhscdn.com/a.mp4"),
        )
    }

    @Test
    fun parseXiaohongshuInitialState_mobileDualStreamAndDesktopFallback() {
        val mobileJs =
            """
            {
              "noteData": {
                "data": {
                  "noteData": {
                    "noteId": "69ce30d3000000002100791c",
                    "title": "小红书双流测试",
                    "type": "video",
                    "time": 1775120595000,
                    "user": { "userId": "u1", "nickName": "测试博主" },
                    "extra": undefined,
                    "imageList": [{ "url": "http://sns-webpic-qc.xhscdn.com/cover.jpg" }],
                    "video": {
                      "consumer": { "originVideoKey": "spectrum/1040g35831uf1ht6g2s105n2tpiemlmg092dm8g8" },
                      "media": {
                        "video": { "duration": 36, "drmType": 0 },
                        "stream": {
                          "h264": [{
                            "masterUrl": "http://sns-video-v6.xhscdn.com/h264.mp4",
                            "backupUrls": ["http://sns-bak-v1.xhscdn.com/h264.mp4"],
                            "width": 1280, "height": 720, "duration": 35776, "size": 11217043,
                            "videoCodec": "h264"
                          }],
                          "h265": [{
                            "masterUrl": "http://sns-video-v6.xhscdn.com/h265.mp4",
                            "backupUrls": ["http://sns-bak-v1.xhscdn.com/h265.mp4"],
                            "width": 1280, "height": 720, "duration": 35776, "size": 8166984,
                            "videoCodec": "hevc"
                          }]
                        }
                      }
                    }
                  }
                }
              }
            }
            """.trimIndent()
        val parsed =
            ShortVideoResolver.parseXiaohongshuInitialState(
                jsonText = mobileJs,
                originalUrl = "https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=abc=",
                finalUrl = "https://www.xiaohongshu.com/discovery/item/69ce30d3000000002100791c?xsec_token=abc=",
            )
        val formats = parsed.videoInfo.formats.orEmpty()
        assertEquals(2, formats.size)
        // h265 无水印排在末尾，FormatPage 倒序后置顶；h264 不标无水印。
        assertEquals("hvc1", formats.last().vcodec)
        assertTrue(formats.last().format.orEmpty().contains("无水印"))
        assertTrue(formats.last().url.orEmpty().startsWith("https://"))
        assertTrue((formats.last().tbr ?: 0.0) > 500.0)
        assertEquals("avc1", formats.first().vcodec)
        assertFalse(formats.first().format.orEmpty().contains("无水印"))
        assertTrue(formats.first().url.orEmpty().startsWith("https://"))
        assertEquals(
            listOf("https://sns-bak-v1.xhscdn.com/h265.mp4"),
            parsed.backupMap["https://sns-video-v6.xhscdn.com/h265.mp4"],
        )
        assertEquals(
            "https://sns-video-bd.xhscdn.com/spectrum/1040g35831uf1ht6g2s105n2tpiemlmg092dm8g8",
            parsed.originVideoUrl,
        )
        assertEquals("https://sns-webpic-qc.xhscdn.com/cover.jpg", parsed.videoInfo.thumbnail)
        assertEquals("测试博主", parsed.videoInfo.uploader)
        assertEquals(ShortVideoResolver.EXTRACTOR_XIAOHONGSHU, parsed.videoInfo.extractor)
        assertNotNull(parsed.videoInfo.uploadDate)

        // 桌面端结构仅 h264 兼容 + 非法 originVideoKey（路径穿越）忽略
        val desktopJs =
            """
            {
              "note": {
                "currentNoteId": "69ce30d3000000002100791c",
                "noteDetailMap": {
                  "69ce30d3000000002100791c": {
                    "note": {
                      "title": "桌面端测试",
                      "user": { "nickname": "桌面作者" },
                      "imageList": [{ "urlDefault": "http://sns-webpic-qc.xhscdn.com/d.jpg" }],
                      "video": {
                        "consumer": { "originVideoKey": "../secret/file" },
                        "media": {
                          "video": { "duration": 20 },
                          "stream": {
                            "h264": [{
                              "masterUrl": "http://sns-video-v6.xhscdn.com/d.mp4",
                              "width": 1080, "height": 1920, "size": 5000000, "videoCodec": "h264"
                            }]
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
            """.trimIndent()
        val desktopParsed =
            ShortVideoResolver.parseXiaohongshuInitialState(
                jsonText = desktopJs,
                originalUrl = "https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=abc=",
                finalUrl = "https://www.xiaohongshu.com/explore/69ce30d3000000002100791c?xsec_token=abc=",
            )
        assertEquals("桌面作者", desktopParsed.videoInfo.uploader)
        assertNull(desktopParsed.originVideoUrl)
        assertEquals("1080P H.264", desktopParsed.videoInfo.formats?.single()?.format)
        assertEquals("https://sns-webpic-qc.xhscdn.com/d.jpg", desktopParsed.videoInfo.thumbnail)
    }

    @Test
    fun parseXiaohongshuInitialState_rejectsImageDrmAndEmptyShell() {
        val imageJs =
            """{"noteData":{"data":{"noteData":{"noteId":"abc","type":"normal","imageList":[{"url":"http://img.example.com/1.jpg"}],"video":{"media":{"stream":{}}}}}}}"""
        try {
            ShortVideoResolver.parseXiaohongshuInitialState(
                imageJs,
                "http://xhslink.com/o/7TExNPA5QDJ",
                "https://www.xiaohongshu.com/discovery/item/abc",
            )
            throw AssertionError("Expected image post exception")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains(ShortVideoResolver.ERROR_IMAGE_POST_PREFIX))
        }

        val drmJs =
            """{"noteData":{"data":{"noteData":{"noteId":"abc","video":{"media":{"video":{"drmType":1},"stream":{"h265":[{"masterUrl":"https://v.example.com/a.mp4"}]}}}}}}}"""
        try {
            ShortVideoResolver.parseXiaohongshuInitialState(
                drmJs,
                "https://www.xiaohongshu.com/explore/abc?xsec_token=x",
                "https://www.xiaohongshu.com/explore/abc?xsec_token=x",
            )
            throw AssertionError("Expected DRM exception")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains("DRM"))
        }

        val shellJs = """{"global":{"appSettings":{}},"noteData":{"data":{}}}"""
        try {
            ShortVideoResolver.parseXiaohongshuInitialState(
                shellJs,
                "https://www.xiaohongshu.com/explore/abc",
                "https://www.xiaohongshu.com/",
            )
            throw AssertionError("Expected token invalid exception")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains(ShortVideoResolver.ERROR_XHS_TOKEN_PREFIX))
        }
    }

    @Test
    fun errorDiagnostic_handlesXiaohongshuTokenAndWechatSph() {
        val tokenDiag =
            ErrorDiagnostic.diagnose(
                ShortVideoResolver.ShortVideoException(
                    "${ShortVideoResolver.ERROR_XHS_TOKEN_PREFIX}: missing token",
                    allowYtdlpFallback = false,
                )
            )
        assertEquals(R.string.diag_xhs_token_title, tokenDiag?.titleRes)

        val sphDiag =
            ErrorDiagnostic.diagnose(
                RuntimeException("ERROR: Unsupported URL: https://weixin.qq.com/sph/Axv548mzBF")
            )
        assertEquals(R.string.diag_wechat_sph_title, sphDiag?.titleRes)
    }

    @Test
    fun detectPlatform_andExtractVid_handleHaokanUrls() {
        assertEquals(
            ShortVideoResolver.Platform.HAOKAN,
            ShortVideoResolver.detectPlatform("https://haokan.baidu.com/v?vid=2343611976476416006"),
        )
        assertEquals(
            ShortVideoResolver.Platform.HAOKAN,
            ShortVideoResolver.detectPlatform("http://haokan.hao123.com/v?pd=wisenatural&vid=15887900289693254929"),
        )
        assertEquals(
            ShortVideoResolver.Platform.HAOKAN,
            ShortVideoResolver.detectPlatform("https://sv.baidu.com/videoui/page/videoland?vid=2343611976476416006"),
        )
        assertEquals(
            "2343611976476416006",
            ShortVideoResolver.extractHaokanVid("https://haokan.baidu.com/v?pd=share&vid=2343611976476416006"),
        )
        assertEquals(
            "15887900289693254929",
            ShortVideoResolver.extractHaokanVid("https://haokan.baidu.com/v/15887900289693254929"),
        )
        assertNull(ShortVideoResolver.detectPlatform("https://h5.pipix.com/s/OI2PNF-T0Mc"))
    }

    @Test
    fun parseHaokanResponse_parsesClarityFallbackAndRejectsErrno() {
        val sampleJson =
            """
            {
              "errno": 0,
              "data": {
                "apiData": {
                  "curVideoMeta": {
                    "id": "2343611976476416006",
                    "title": "好看视频多清晰度测试",
                    "duration": 587,
                    "publish_time": 1795615512,
                    "poster": "http://f7.baidu.com/cover.jpg",
                    "mth": { "author_name": "测试创作者" },
                    "clarityUrl": [
                      {
                        "key": "1080p", "rank": 3, "title": "蓝光",
                        "url": "http://vd2.bdstatic.com/1080p.mp4",
                        "videoBps": 2557, "vodVideoHW": "1080$$1920", "videoSize": 183.3
                      },
                      {
                        "key": "sd", "rank": 0, "title": "标清",
                        "url": "https://vd2.bdstatic.com/sd.mp4",
                        "videoBps": 592, "vodVideoHW": "360$$640", "videoSize": 42.4
                      },
                      {
                        "key": "sc", "rank": 2, "title": "超清",
                        "url": "https://vd2.bdstatic.com/sc.mp4",
                        "videoBps": 1254, "vodVideoHW": "720$$1280", "videoSize": 89.9
                      }
                    ]
                  }
                }
              }
            }
            """.trimIndent()
        val info =
            ShortVideoResolver.parseHaokanResponse(
                jsonText = sampleJson,
                originalUrl = "https://haokan.baidu.com/v?vid=2343611976476416006",
                fallbackVid = "2343611976476416006",
            )
        assertEquals(ShortVideoResolver.EXTRACTOR_HAOKAN, info.extractor)
        assertEquals("测试创作者", info.uploader)
        assertEquals("https://f7.baidu.com/cover.jpg", info.thumbnail)
        assertNotNull(info.uploadDate)
        val formats = info.formats.orEmpty()
        assertEquals(3, formats.size)
        // 按 rank 升序：标清 -> 超清 -> 蓝光（FormatPage 倒序置顶蓝光 1080P）
        assertEquals("hk-sd", formats.first().formatId)
        assertEquals("hk-1080p", formats.last().formatId)
        assertEquals("1080P 蓝光", formats.last().format)
        assertEquals(1920.0, formats.last().width ?: 0.0, 0.01)
        assertEquals(1080.0, formats.last().height ?: 0.0, 0.01)
        assertEquals(2557.0, formats.last().tbr ?: 0.0, 0.01)
        assertTrue((formats.last().fileSize ?: 0.0) > 180.0 * 1024.0 * 1024.0)
        assertTrue(formats.last().url.orEmpty().startsWith("https://"))

        val fallbackJson =
            """
            {
              "errno": 0,
              "data": {
                "apiData": {
                  "curVideoMeta": {
                    "id": "999",
                    "title": "playurl回退",
                    "playurl": "http://vd2.bdstatic.com/fallback.mp4",
                    "clarityUrl": []
                  }
                }
              }
            }
            """.trimIndent()
        val fallbackInfo =
            ShortVideoResolver.parseHaokanResponse(fallbackJson, "https://haokan.baidu.com/v?vid=999", "999")
        assertEquals("https://vd2.bdstatic.com/fallback.mp4", fallbackInfo.formats?.single()?.url)

        val errJson = """{"errno": 1001, "error": "not found"}"""
        try {
            ShortVideoResolver.parseHaokanResponse(errJson, "https://haokan.baidu.com/v?vid=0", "0")
            throw AssertionError("Expected ShortVideoException for errno!=0")
        } catch (e: ShortVideoResolver.ShortVideoException) {
            assertFalse(e.allowYtdlpFallback)
            assertTrue(e.message.orEmpty().contains("not found"))
        }
    }

    @Test
    fun taskError_persistsErrorMessageAcrossSerialization() {
        val serializer = Json { ignoreUnknownKeys = true }
        val rawMsg = "ERROR: Unsupported URL: https://weixin.qq.com/sph/Axv548mzBF"
        val original: Task.DownloadState =
            Task.DownloadState.Error(
                throwable = RuntimeException(rawMsg),
                action = Task.RestartableAction.FetchInfo,
                errorMessage = rawMsg,
            )
        val encoded = serializer.encodeToString(original)
        val decoded = serializer.decodeFromString<Task.DownloadState>(encoded) as Task.DownloadState.Error
        assertNull(decoded.throwable.message)
        assertEquals(rawMsg, decoded.errorMessage)
        assertEquals(rawMsg, decoded.effectiveThrowable().message)
        assertEquals(
            R.string.diag_wechat_sph_title,
            ErrorDiagnostic.diagnose(decoded.effectiveThrowable())?.titleRes,
        )
    }

    @Test
    fun compareQueueEntries_ordersActiveAscAndTerminalNewestFirst() {
        val prefs = DownloadUtil.DownloadPreferences.EMPTY
        val t1 = Task(url = "https://example.com/1", preferences = prefs)
        Thread.sleep(5)
        val t2 = Task(url = "https://example.com/2", preferences = prefs)
        Thread.sleep(5)
        val t3 = Task(url = "https://example.com/3", preferences = prefs)
        Thread.sleep(5)
        val t4 = Task(url = "https://example.com/4", preferences = prefs)

        val entries =
            listOf(
                t1 to Task.State(Task.DownloadState.Error(action = Task.RestartableAction.FetchInfo), null, Task.ViewState()),
                t2 to Task.State(Task.DownloadState.Completed("/a.mp4"), null, Task.ViewState()),
                t3 to Task.State(Task.DownloadState.Running(taskId = t3.id), null, Task.ViewState()),
                t4 to Task.State(Task.DownloadState.Completed("/b.mp4"), null, Task.ViewState()),
            )
        val sortedIds = entries.sortedWith { a, b -> compareQueueEntries(a, b) }.map { it.first.url }
        // 运行中(t3)最前；已结束桶内按 timeCreated 倒序：t4(新完成) -> t2(旧完成) -> t1(更旧失败)
        assertEquals(
            listOf(
                "https://example.com/3",
                "https://example.com/4",
                "https://example.com/2",
                "https://example.com/1",
            ),
            sortedIds,
        )
    }
}
