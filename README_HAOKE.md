# 海豹视频下载（Seal 浩科优化版 / Haoke Edition）

> **声明 / Notice**：本仓库为基于开源项目 [JunkFood02/Seal](https://github.com/JunkFood02/Seal)（`GPL-3.0`，上游基线 `v2.0.0-alpha.5` / `5a4f5fb920e668424b4ffffa321d36f269c2e019`）的二次优化与界面重设计版本对应的完整机器可读源码，**非上游官方发布**。原项目名称、图标、商标及上游代码版权均归原权利人所有。
>
> This repository publishes the corresponding machine-readable modified source code for the **Haoke Edition** of [JunkFood02/Seal](https://github.com/JunkFood02/Seal) (`GPL-3.0`, upstream baseline `v2.0.0-alpha.5` / `5a4f5fb9`). It is **not** an official upstream release; original copyrights, names, icons, and trademarks remain with their respective owners.

## 当前版本与产物信息 / Release Info

- **版本号 / Version**：`2.0.0-alpha.5-haoke.8`（`arm64-v8a` `versionCode: 200000222`）
- **应用包名 / Application ID**：`com.junkfood.seal.haoke`（独立包名与独立签名，`FileProvider` 隔离为 `com.junkfood.seal.haoke.provider`，可与官方原版 `com.junkfood.seal` 安全共存）
- **系统与架构 / Requirements**：Android 7.0+（`minSdk 24`，`targetSdk 35`），`arm64-v8a`
- **正式安装包 / APK**：`海豹视频下载_v2.0.0-alpha.5-haoke.8_arm64-v8a.apk`
  - **大小 / Size**：`66,506,495` bytes（`63.43 MiB`）
  - **SHA-256**：`c64a7bf1ac7f242e0dcf3804bd25624802a0a36d73f016776535bfe2e85713ff`
  - **签名 / Signature**：APK Signature Scheme v2 + v3，`RSA-4096`（`CN=Haoke Tools, OU=Seal, O=Haoke, C=CN`）
  - **证书 SHA-256**：`19b7b7792e7cdeacf738d02299a7fe3174a7a80f18ae66c4f6d77549fe5a93e0`
- **开源协议 / License**：GNU General Public License v3.0（详见 [LICENSE](LICENSE)）
- **本版源码 / Source** [v2.0.0-alpha.5-haoke.8](https://github.com/zh1414319052-lgtm/seal-haoke/tree/v2.0.0-alpha.5-haoke.8) · [源码 ZIP](https://github.com/zh1414319052-lgtm/seal-haoke/archive/refs/tags/v2.0.0-alpha.5-haoke.8.zip)
- **统一公开入口 / Download & Info**：[海豹视频下载 - 浩科工具站](https://www.haoke.org/software/17b11b1a2edf635b)

## 相对上游的主要改动（2026-12-19）

1. **双语与系统首选语言严格对齐**：严格按系统首选语言第一项（`locales[0]`）切换简体中文（`海豹视频下载`）与英文（`Seal`），修复次选中文带偏、繁体目录与 69 个预启动/桌面快捷方式标签回退，以及 `Configuration` 覆盖冻结深浅主题的问题。
2. **核心引擎与稳定性修复（`haoke.1` 延续）**：升级 `youtubedl-android` 至 `0.18.1`（QuickJS 运行时、16 KB 页大小、`pstree`）；加固 `ACTION_VIEW` 与自定义命令参数注入防护；修复冷启动分享链接、错误通知文案对调、自定义命令重试与 `config.txt` 隔离、移动网络开关校验、MMKV 进度防抖、排序缓存与主线程文件大小计算等问题。
3. **13 项实用功能增强（`haoke.2` 延续）**：优先原声音轨与语言标签、白话错误诊断与一键跳转修复、队列批量管理菜单、Netscape `cookies.txt` 导入导出、本地离线提取 MP3/M4A 音频（基于内置 FFmpeg）、自定义最大并发下载数（1/2/3/5）、可选自动读取剪贴板（默认关闭）与 `.txt` 批量导入、FAT32/exFAT 文件名清理、历史失效记录清理与忽略归档重下、下载前剩余空间校验与桌面长按快捷方式、JS 运行时策略与可选 EJS 远程脚本开关（默认关闭）、保留视频原始发布时间、临时文件/旧 APK 缓存统计清理。
4. **「深海磨砂暗室风」界面重设计与同风格自适应图标（`haoke.3` 新增）**：
   - 全栈深海暗室色板与 Material 3 `surfaceContainer*` / `surfaceTint` 显式覆写（冷启动 `#0B1117` 背景，消除白闪与默认紫调），保留动态取色与浅色模式兼容。
   - 底部悬浮双段导航胶囊（队列 / 记录 / 命令 / 设置）+ 独立冰川青下载按钮，支持多选自动隐藏与滚动避让。
   - 重绘下载任务卡片（状态磨砂胶囊、底部齐平动画进度条、修正取消按钮图标语义为关闭）、下载记录卡片、分组设置卡片、链接输入弹窗、抽屉品牌头与全量 `DropdownMenu` / `SealDialog` / `ModalBottomSheet` 主题。
   - 替换全密度 Android Adaptive Icon（`ic_launcher_foreground.png`、径向渐变 `ic_launcher_background.xml`、保留单色 `ic_launcher_monochrome.xml`）及应用内全彩品牌图标 `ic_seal_brand.png`。
   - 配套设计基准、导出令牌与动效规范保留在 [design/](design/) 目录（离线导出图使用 `Noto Sans SC`，SIL OFL 1.1；APK 运行时复用 Android 系统 `FontFamily.SansSerif`）。
5. **浩科签名版本更新通知（Android v1）**：接入基于 `bcprov-jdk18on:1.80.2`（MIT-style）的 `Ed25519` 公钥固定、严格 JSON 解析、时效与单调修订防回滚校验客户端（`com.junkfood.seal.updates`），停用不兼容的上游 GitHub APK 自动覆盖；仅在用户点击后用外部浏览器打开经签名校验的 `https://haoke.org` 版本页，无新增权限、无后台常驻服务、无遥测。
6. **真机实测崩溃与交互修复（`haoke.4` 新增，2026-12-19）**：
   - 修复 `haoke.3` 物理真机冷启动崩溃：`App.onCreate` 在 `syncLanguageFromPreference()` 触发 `PreferenceUtil.<clinit>` 之前先初始化 `applicationScope` / `packageInfo` / `clipboard` / `connectivityManager`，并在启动 IO 协程前初始化下载目录；`PreferenceUtil.templateListStateFlow` 改为 `by lazy`；`DatabaseUtil` 改用 `context.applicationContext`。
   - 修复 `FormatPage` / `PlaylistSelectionPage` 底部下载按钮被悬浮双段底栏遮挡（`AppEntry` 在 `selectionState !is SelectionState.Idle` 时自动隐藏底栏并同步至更新弹窗遮罩判断）。
   - 修复 `SettingsPage` / `VideoListPage` / `TaskListPage` 列表向上滚动时文字穿透压在透明 `DeepSeaTopBar` 下的问题（恢复 `innerPadding.calculateTopPadding()`）。
   - 修复 `PreferencesHintCard`（如“后台下载设置”）在深色画布下显示浅白底色与边距不齐（改用深海 `surfaceCardElevated` + 细描边，设置页内 `horizontalPadding = 0.dp` 齐平对齐）；加深底部悬浮底栏背景与底部渐暗护罩。
   - 修复 `SealModalBottomSheet` 弹出时深色遮罩上方状态栏时间变黑（通过 `DialogWindowProvider` 同步 `WindowCompat.getInsetsController` 浅色/深色状态栏与导航栏图标）。
   - 优化空队列提示文案字号与水平边距，避免单字孤立换行。
   - 内置 Cookie 浏览器（`WebViewPage`）新增桌面/移动视图切换按钮（`douyin.com` 默认开启桌面视图，动态改写系统默认 WebView UA 与视口并同步 `USER_AGENT_STRING`，避免被重定向至 App 下载落地页）；`ErrorDiagnostic` 新增 `fresh cookies` / `cookies are needed` / `ttwid` 识别（优先于 HTTP 403），引导至「去配置 Cookie」。
7. **抖音/快手免 Cookie 公开视频直连与体验精修（`haoke.5` 新增，2026-12-19）**：
   - 新增纯 Kotlin 原生解析与流式下载模块 `ShortVideoResolver.kt`（复用现有 `OkHttp` + `kotlinx.serialization`，**零新增第三方依赖**；抖音/快手/小红书/好看视频公开页面与接口解析思路参考开源项目 [wujunwei928/parse-video](https://github.com/wujunwei928/parse-video)，`MIT License`，`Copyright (c) 2022 wujunwei928`，与 `GPL-3.0` 兼容；小红书 `originVideoKey` CDN 路径思路参考 [yt-dlp](https://github.com/yt-dlp/yt-dlp)，`The Unlicense`）。仅通过标准 HTTP `GET` 解析公开分享页内嵌 JSON（`window._ROUTER_DATA` / `window.INIT_STATE` / `window.__INITIAL_STATE__`）或好看视频公开 JSON 接口，**不**伪造反爬签名，**不**绕过验证码/登录墙/DRM；遇图集、受保护或人机验证返回清晰提示。
   - 抖音支持 `v.douyin.com` 短链、`douyin.com/video/...`、`jingxuan?modal_id=...`、`iesdouyin.com/share/video/...` 等链接无水印直连解析（提供 `1080P 无水印` / `720P 无水印` 双档探活去重）；快手支持 `v.kuaishou.com`、`kuaishou.com/short-video/...`、`m.gifshow.com`、`m.chenzhongtech.com` 多编码解析（`H.264` 优先、`H.265` 可选、备用 CDN 自动切换与过期 403/404/410 自动重解析一次）。特殊后处理选项（提取音频/裁剪/写元数据/封图/aria2c/分章）自动将直链交由 `yt-dlp` 管线处理。
   - 修复多项链路与体验缺陷：`getPlaylistOrVideoInfo`/`fetchVideoInfoFromUrl` 改用 `-o OUTPUT_TEMPLATE_DEFAULT`（配合 `onFinishDownloading` 去后缀）消除 `Deprecated Feature` 告警；`Cookie.toNetscapeCookieString()` 恒定输出 7 列并清洗空名/异常行及转换 Chromium 过期时间戳；`DownloaderV2` 与 `DownloadDialogViewModel` 完善直连取消、`CancellationException` 过滤与弹窗状态竞态防护；`DownloadPageV2` 消除快速开关输入弹窗的空灰遮罩并实时刷新偏好；`FormatPage` 冰川青 `ExtendedFloatingActionButton` 与底部 `96dp` 留白；修正 `FormatItem.containsAudio` 笔误；`InputUrlDialog` 收藏链接自动提取干净 URL；`WebViewPage` 标题省略号与中英文无障碍标签；设置页「后台下载设置」副标题精简为单行无换行；修复快手码率单位（避免误把 kbps 再除 1000）与抖音两列画质标签孤立换行。
8. **移除赞助与 Telegram 频道入口 + 小红书直连解析与视频号诊断（`haoke.6` 新增，2026-12-19）**：
   - 按用户要求移除侧边抽屉（`NavigationDrawer`）、设置页赞助提示卡片（`SettingsPage`）及关于页（`AboutPage`）的「赞助」与「Telegram 频道」入口（并移除 `Route.DONATE` 导航注册），完整保留 `LICENSE`、版权声明、致谢、README、版本发布、`Matrix 空间` 与 YouTube `SponsorBlock` 功能。
   - 扩展 `ShortVideoResolver.kt` 支持小红书/RedNote 免 Cookie 公开视频直连解析（`xhslink.com`、`xhslink.cn`、`xiaohongshu.com`、`rednote.com` 等域名；无需开启明文 HTTP，自动将短链与 CDN `http://` 地址升级为 `https://`；字符串感知清洗 `__INITIAL_STATE__` 中的 JS `undefined` 字面量；兼容移动端 `noteData.data.noteData` 与桌面端 `note.noteDetailMap.<id>.note` 双结构；优先 `h265` 无水印转码流，同时提供 `h264` 兼容流与经 `Range` `ftyp` 探活的 `originVideoKey` 原画无水印档位，默认一键下载选转码流以避免误拉超大原片）。
   - `ErrorDiagnostic.kt` 与中英文词条新增「小红书链接缺少或过期校验参数」（引导从 App「分享 → 复制链接」重新获取）与「暂不支持微信视频号直连下载」白话提示（经核实微信视频号公开分享页与匿名接口不暴露视频直链，暂不集成需桌面 HTTPS 代理装根证书拦截解密或第三方元宝个人登录态中转的方案）。
9. **YouTube 下载界面假死根治 + 队列体验与好看视频直连（`haoke.7` 新增，2026-12-19）**：
   - 修复大体积 YouTube 视频下载时 UI 假死 4 大根因：`DownloadDialog` / `ActionSheet` / `QuickDownloadActivity` 改为 `key(sessionKey)` 独立会话 `SheetState`、`withTimeoutOrNull(350L) { sheetState.hide() }` + `try/finally` 及直接 `onDismissRequest`（并兜底 `Action.HideSheet` 在 `StateFlow` 抑制重发时立即关闭弹窗），消除跨会话复用挂起产生的全屏透明幽灵窗口；`PreferenceUtil.encodeTaskListBackup` 写入前剥离 `videoInfo = null` 并在文件超 `512 KB` 时调用 `kv.trim()`，彻底消除 `MMKV` 膨胀至 `8.23 MB` 导致的频繁 `fsync`（实测压降至约 `9.5 KB`），恢复任务无 `videoInfo` 时自动转为 `FetchInfo`；`DownloaderV2` 增加 UI（`250ms` / 1% 最小 `150ms`）与通知（`1000ms`）进度节流并改用非进度签名去重与移除 `Log.d` 循环；`NotificationUtil` 改用 `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`，消除 `NotificationManager: Shedding notify` 限流风暴；`DownloadUtil.downloadVideo` 补充 `--socket-timeout 20`、`--retries 10`、`--fragment-retries 10`。
   - 修复队列 3 项体验缺陷：`Task.DownloadState.queueDisplayRank()` 与 `compareQueueEntries()` 将活跃任务置前（按创建时间升序），已结束任务（已完成/已取消/发生错误）同桶按创建时间倒序排列，使新下完视频直接置顶不再沉底；新增 `sortedTasks: List<Task>` 键控与自动滚顶；`SubHeader` 新增 `otherCount`（复用 `R.plurals.item_count`），不再将未解析/失败纯 URL 误计为「音频」；`Task.DownloadState.Error` 新增持久化 `errorMessage` 与 `effectiveThrowable()`，`ActionSheet` 强杀重启后仍完整显示诊断提示卡片。
   - 扩展 `ShortVideoResolver.kt` 支持百度好看视频（`haokan.baidu.com`、`haokan.hao123.com`、`sv.baidu.com`）免 Cookie 公开 JSON 接口解析（`clarityUrl` 按 `rank` 升序、`vodVideoHW` `height$$width`、`videoSize` MB、`videoBps` kbps、`playurl` 回退与 `errno!=0` 拒析）。
10. **浩科更新提醒（`haoke.8`）**
    - 进入下载队列首页后，海豹会在前台检查浩科稳定通道，绑定的软件 ID 为 `17b11b1a2edf635b`。只有签名校验通过、新版兼容且版本号更高时才会提示。点击「前往查看」打开版本页，由用户确认下载安装。
    - 「设置 → 关于 → 自动更新」显示最近一次检查的时间、方式和结果。也可以点击「检查浩科版更新」立即检查。
    - `haoke.7` 未绑定软件 ID。首次升级请手动覆盖安装 `haoke.8`，无需卸载旧版。

## 验证状态与已知限制 / Verification & Known Limits

- **单元测试** 运行 `:app:testGenericDebugUnitTest`，32 项全部通过，含 8 项更新检查测试、18 项短视频与队列测试、4 项语言测试和 2 项基础测试。
- **构建与签名** `:app:assembleGenericRelease -PnoSplits`、`:app:lintVitalGenericRelease`、`zipalign` 和 `apksigner verify` 均通过。使用原有正式证书，权限列表与 `haoke.7` 相同。
- **真机验证** 在一加 PKG110（Android 17，arm64-v8a）上从 `haoke.7` 覆盖安装。自动和手动检查均通过，一分钟内重复返回首页跳过请求，之后恢复自动检查。设备安装包与上列 SHA-256 一致。测试时线上没有更高版本，新版本提示、稍后提醒和忽略版本通过单元测试验证。

### 以前版本的测试记录 / Earlier versions

  - **修复前后对比（`haoke.7`）**：`MainActivity` 窗口数从 `2`（全屏透明幽灵窗吞触摸）降至始终 **`1`**（弹窗/操作菜单 `5×` 开关 + 输入取消 `3×` + 配置取消 `5×` + 下载中滑动切 Tab 均 `1` 窗）；`MMKV actualSize` 从 **`8,231,799` B（`8.23 MB`）** 降至 **`9,526` B（`9.3 KB`）**；`NotificationManager: Shedding notify` 从 **`9.06/s` 限流风暴**降至 **`0`**；`dumpsys gfxinfo` 抖动帧从 **`5.86%`（`289/4929`）** 降至 **`1.78%`（`82/4612`）**，最终包稳态 **`1.46%`（`90/6169`）**；冷启动 `TotalTime: 240 ms`（`am force-stop` 重启 `256 ms`），全程 `CRASH_ANR_COUNT=0`；`Axv548mzBF` 强杀重启后仍完整显示「暂不支持微信视频号直连下载」诊断卡片。
  - **热门短视频平台实测汇总（`haoke.7` 16 平台真机实测 + 3 平台本机只读探测）**：
    - **实下载并验魔数通过（3）**：百度好看视频（`1s` 解析 4 档清晰度，`360P 标清` `44,707,793` B `ftypisom`）、YouTube Shorts `i1RqviLDKLU`（`26,540,967` B `1a 45 df a3` WebM）、快手 `3xaz5gcx2mny6ha`（`6.9s` 2 档，`1,454,714` B `ftypisom`）。
    - **免 Cookie 解析通过（2）**：抖音 `7720622179963948303`（`6.9s` 双档无水印）、小红书 `69ce30d3000000002100791c?xsec_token=...`（`6.8s` 3 档含原画/`720P` 无水印/`H.264`）。
    - **真机实测受限于上游提取器 / Cookie / 网络 / TLS 指纹（9）**：B 站 `BV1GJ411x7h7` 与 `b23.tv/SypEigu`（免 Cookie `TIMEOUT 39.6s / 35.5s`；注 `haoke.5` 开启 Cookie 曾下载 `.m4a` 成功）、微博（`SSL: UNEXPECTED_EOF_WHILE_READING`）、TikTok（`no impersonate target is available`）、X/Twitter（首条无视频 / 备选 `TIMEOUT 31.6s`）、Instagram Reels（需登录/Cookie，触发诊断卡）、AcFun（`KeyError('currentVideoInfo')`）、今日头条（`No video formats found!`）、Vimeo（`no impersonate target is available`，触发 Cookie 诊断卡）。
    - **真机确认不支持（2）**：微信视频号 `weixin.qq.com/sph/...`（匿名无直链，触发白话诊断）、夸克/神马 `page.sm.cn`（纯客户端渲染壳）。
    - **本机只读探测不可用（3）**：皮皮虾（`cell_comments: []`）、微视（`HTTP 404`）、西瓜短链（`HTTP 500`）。
  - **已知边界**：压测快速切页/弹窗竞态中偶发 1 次悬浮底栏消失，重启后恢复；`Download/Seal/` 仍仅构建 `arm64-v8a` 单架构包。
  - **历史回归基线（`haoke.5`–`haoke.6`）**：抖音 `1080P`（`92,292,968` B）、小红书 `720P 无水印`（`8,167,349` B）、内置 FFmpeg 离线提取 MP3（`165,595` B）、B 站 Cookie `.m4a`（`1,814,821` B）、抽屉/设置/关于页已移除赞助与 Telegram 入口。

## English Summary

- **Strict Bilingual Locale (`locales[0]`)**: Simplified Chinese (`海豹视频下载`) for any primary `zh` locale; English (`Seal`) for all other primary locales, with 69 pre-launch/shortcut resource folders aligned and `uiMode`-safe `Configuration` wrapping.
- **Engine & Stability**: Upgraded `youtubedl-android` to `0.18.1` (QuickJS, 16 KB page alignment, `pstree`), hardened `ACTION_VIEW` and custom-command argument handling, and fixed cold-start share intents, error notification strings, mobile-network enforcement, MMKV debounce, and off-main-thread file-size computation.
- **13 Feature Additions**: Prefer original audio & language tags, plain-language error diagnostics with one-tap settings jump, batch queue controls, Netscape `cookies.txt` import/export, offline MP3/M4A extraction via bundled FFmpeg, configurable concurrency (`1/2/3/5`), opt-in clipboard auto-read & `.txt` batch import, FAT32/exFAT filename sanitization, missing-history cleanup & re-download, pre-download free-space check & launcher shortcuts, JS runtime policy & opt-in EJS remote components, preserve upload timestamp, and temp/APK cache stats & cleanup.
- **Deep-Sea Matte Dark UI & Adaptive Icon**: Redesigned dark studio theme with zero M3 surface-tint lilac wash, `#0B1117` launch window background, floating split bottom dock, refreshed task/history/settings cards & dialogs, and a matching multi-density Android Adaptive Icon (`design/` holds the workbench spec, tokens, and motion spec).
- **Signed Update Client (v1)**: Starting with `haoke.8`, the home screen checks the stable channel for `17b11b1a2edf635b` in the foreground. Manual checks are available in Settings → About. Install over `haoke.7` manually to enable these checks. Ed25519-pinned, rollback-checked update notification client (`com.junkfood.seal.updates`) with incompatible upstream GitHub APK self-updates disabled. No new permissions, background services, or telemetry.
- **Physical-Device Fixes (`haoke.4`)**: Fixed `App.onCreate` cold-start crash (`applicationScope` init ordering & lazy `templateListStateFlow`), hid floating dock during `FormatPage`/`PlaylistSelectionPage`, restored top-bar padding on scrollable screens, darkened and aligned `PreferencesHintCard`, fixed status-bar icon contrast above modal sheets, refined empty-state wrap, added desktop/mobile toggle in built-in cookie `WebViewPage` (defaulting to desktop for `douyin.com`), and updated `ErrorDiagnostic` for `fresh cookies` / `ttwid`.
- **Direct Douyin & Kuaishou Public Video Resolver (`haoke.5`)**: Added pure-Kotlin `ShortVideoResolver.kt` (no new dependencies; public share-page parsing design inspired by `wujunwei928/parse-video`, MIT License, Copyright (c) 2022 wujunwei928) supporting cookie-less Douyin (`1080P`/`720P` watermark-free) and Kuaishou (`H.264`/`H.265` with backup CDN & expiry re-resolve) public videos, falling back to `yt-dlp` for post-processing options. Fixed `OUTPUT_TEMPLATE_DEFAULT` deprecation warnings, 7-column Netscape cookie serialization & Chromium expiry conversion, sheet hide/show race, `FormatPage` FAB styling & `96dp` bottom clearance, `FormatItem.containsAudio` typo, clean URL bookmarking, WebView title ellipsis & localized labels, single-line battery hint, Kuaishou bitrate units, and Douyin two-column format labels.
- **Sponsor/Telegram Removal & Xiaohongshu Resolver (`haoke.6`)**: Removed Sponsor and Telegram channel entries from the navigation drawer, settings hint card, and About screen (along with `Route.DONATE`) while keeping GPL-3.0 attribution, credits, README, releases, Matrix, and SponsorBlock. Extended `ShortVideoResolver.kt` to support cookie-less Xiaohongshu/RedNote public videos (`xhslink.com`, `xhslink.cn`, `xiaohongshu.com`, `rednote.com`) with HTTP-to-HTTPS upgrade, string-aware JS `undefined` sanitization, mobile/desktop payload support, `h265` watermark-free priority, `h264` fallback, and Range-probed `originVideoKey` original quality (`yt-dlp` Unlicense reference). Added plain-language diagnostics for invalid/missing Xiaohongshu `xsec_token` and unsupported WeChat Channels (`weixin.qq.com/sph/...`).
- **YouTube Download Freeze Fixes, Queue Polish & Haokan Resolver (`haoke.7`)**: Eliminated ghost transparent modal windows using session-keyed `SheetState`, `withTimeoutOrNull(350ms)` `try/finally` dismissal, and `Action.HideSheet` fallback; stripped `videoInfo` before MMKV backup with `kv.trim()` above `512 KB` (reducing live `actualSize` from `8.23 MB` to `9.5 KB`); added UI/notification progress throttling (`250ms`/`1000ms`), `FLAG_UPDATE_CURRENT`, non-progress backup signatures, and yt-dlp download timeouts/retries (`--socket-timeout 20 --retries 10 --fragment-retries 10`), removing `NotificationManager` shedding storms and cutting janky frames from `5.86%` to `1.46%`. Fixed queue sorting (active ascending, terminal newest-first), `SubHeader` item counts, and persistent `errorMessage` diagnostics across restarts. Added cookie-less Baidu Haokan video resolution (`haokan.baidu.com`, `haokan.hao123.com`, `sv.baidu.com`) with multi-clarity `clarityUrl` support and completed a 19-platform verification matrix.

## 构建说明 / Build

```bash
./gradlew :app:assembleGenericRelease -PnoSplits
```

构建需要 JDK 21 和 Android SDK 35。产物位于 `app/build/outputs/apk/generic/release/`。自行构建请使用自己的证书签名。完整构建依赖与上游说明请参阅 [README.md](README.md)。
