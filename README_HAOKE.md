# 海豹视频下载（Seal 浩科优化版 / Haoke Edition）

> **声明 / Notice**：本仓库为基于开源项目 [JunkFood02/Seal](https://github.com/JunkFood02/Seal)（`GPL-3.0`，上游基线 `v2.0.0-alpha.5` / `5a4f5fb920e668424b4ffffa321d36f269c2e019`）的二次优化与界面重设计版本对应的完整机器可读源码，**非上游官方发布**。原项目名称、图标、商标及上游代码版权均归原权利人所有。
>
> This repository publishes the corresponding machine-readable modified source code for the **Haoke Edition** of [JunkFood02/Seal](https://github.com/JunkFood02/Seal) (`GPL-3.0`, upstream baseline `v2.0.0-alpha.5` / `5a4f5fb9`). It is **not** an official upstream release; original copyrights, names, icons, and trademarks remain with their respective owners.

## 当前版本与产物信息 / Release Info

- **版本号 / Version**：`2.0.0-alpha.5-haoke.5`（`arm64-v8a` `versionCode: 200000192`）
- **应用包名 / Application ID**：`com.junkfood.seal.haoke`（独立包名与独立签名，`FileProvider` 隔离为 `com.junkfood.seal.haoke.provider`，可与官方原版 `com.junkfood.seal` 安全共存）
- **系统与架构 / Requirements**：Android 7.0+（`minSdk 24`，`targetSdk 35`），`arm64-v8a`
- **正式安装包 / APK**：`海豹视频下载_v2.0.0-alpha.5-haoke.5_arm64-v8a.apk`
  - **大小 / Size**：`66,576,326` bytes（`63.49 MB`）
  - **SHA-256**：`4bd7b1f340d68b8a72c899c22f6589a396241c7a43a07cde7adc748945728a49`
  - **签名 / Signature**：APK Signature Scheme v2 + v3，`RSA-4096`（`CN=Haoke Tools, OU=Seal, O=Haoke, C=CN`）
  - **证书 SHA-256**：`19b7b7792e7cdeacf738d02299a7fe3174a7a80f18ae66c4f6d77549fe5a93e0`
- **开源协议 / License**：GNU General Public License v3.0（详见 [LICENSE](LICENSE)）
- **统一公开入口 / Download & Info**：[浩科工具站 (haoke.org)](https://www.haoke.org)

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
   - 新增纯 Kotlin 原生解析与流式下载模块 `ShortVideoResolver.kt`（复用现有 `OkHttp` + `kotlinx.serialization`，**零新增第三方依赖**；公开分享页解析思路参考开源项目 [wujunwei928/parse-video](https://github.com/wujunwei928/parse-video)，`MIT License`，`Copyright (c) 2022 wujunwei928`，与 `GPL-3.0` 兼容）。仅通过标准 HTTP `GET` 解析公开分享页内嵌 JSON（`window._ROUTER_DATA` / `window.INIT_STATE`），**不**伪造反爬签名，**不**绕过验证码/登录墙/DRM；遇图集或人机验证返回清晰提示。
   - 抖音支持 `v.douyin.com` 短链、`douyin.com/video/...`、`jingxuan?modal_id=...`、`iesdouyin.com/share/video/...` 等链接无水印直连解析（提供 `1080P 无水印` / `720P 无水印` 双档探活去重）；快手支持 `v.kuaishou.com`、`kuaishou.com/short-video/...`、`m.gifshow.com`、`m.chenzhongtech.com` 多编码解析（`H.264` 优先、`H.265` 可选、备用 CDN 自动切换与过期 403/404/410 自动重解析一次）。特殊后处理选项（提取音频/裁剪/写元数据/封图/aria2c/分章）自动将直链交由 `yt-dlp` 管线处理。
   - 修复多项链路与体验缺陷：`getPlaylistOrVideoInfo`/`fetchVideoInfoFromUrl` 改用 `-o OUTPUT_TEMPLATE_DEFAULT`（配合 `onFinishDownloading` 去后缀）消除 `Deprecated Feature` 告警；`Cookie.toNetscapeCookieString()` 恒定输出 7 列并清洗空名/异常行及转换 Chromium 过期时间戳；`DownloaderV2` 与 `DownloadDialogViewModel` 完善直连取消、`CancellationException` 过滤与弹窗状态竞态防护；`DownloadPageV2` 消除快速开关输入弹窗的空灰遮罩并实时刷新偏好；`FormatPage` 冰川青 `ExtendedFloatingActionButton` 与底部 `96dp` 留白；修正 `FormatItem.containsAudio` 笔误；`InputUrlDialog` 收藏链接自动提取干净 URL；`WebViewPage` 标题省略号与中英文无障碍标签；设置页「后台下载设置」副标题精简为单行无换行；修复快手码率单位（避免误把 kbps 再除 1000）与抖音两列画质标签孤立换行。

## 验证状态与已知限制 / Verification & Known Limits

- **单元测试 / Unit Tests**：`AUTO TESTED` — `:app:testGenericDebugUnitTest` **21/21 PASS**（`ExampleUnitTest: 2`、`HaokeUpdateValidatorTest: 7`、`LanguageSettingsTest: 4`、`ShortVideoResolverTest: 8`，0 失败、0 跳过，`app` 模块 0 条非弃用 Kotlin 告警）。
- **构建与 Lint**：`AUTO TESTED` — `:app:assembleGenericRelease -PnoSplits`（含 R8 压缩、资源裁剪与 `:app:lintVitalGenericRelease`）通过（`2m 35s`）；`zipalign` 与 `apksigner verify`（v2/v3，RSA-4096）通过；100 条 `application-label*`（8 `zh*` = `海豹视频下载`，92 非 `zh` = `Seal`）与 3 条桌面快捷方式词条全零错误；881 个 ZIP 条目零敏感泄漏。
- **物理真机实测 / Physical Device**：`DEVICE TESTED` — 一加 `PKG110`（Android 17 / SDK 37，`arm64-v8a`，`1080×2376` @ `480dpi`，`zh-CN`，内置 `yt-dlp 2026.12.17.232812`）：
  - **安装、冷启动与流畅度（`haoke.5` 终包）**：覆盖安装成功，冷启动 `TotalTime: 214 ms`（首包 `260 ms`），`logcat` 全程 `0` 崩溃；`dumpsys gfxinfo` 实采 `1,841` 帧，`Janky frames: 37 (2.01%)`，帧耗时 `p50: 8ms` / `p90: 11ms` / `p95: 12ms` / `p99: 38ms`（GPU `p50: 3ms` / `p99: 10ms`）。
  - **界面与细项复核**：设置页「后台下载设置」副标题单行对齐；快速开关「新下载任务」弹窗无灰屏遮罩；`WebViewPage` 顶栏标题省略号正常且桌面切换按钮为中文「切换为移动版网页」；Cookies 列表由 38 条自动清洗为 36 条（剔除 2 条异常项）；`haoke.5` 终包复核快手码率显示正确（`1006.0 Kbps` / `514.2 Kbps`）且抖音两列标签单行无换行（`1080P 无水印` / `720P 无水印`）。
  - **平台端到端实测（均已检验文件头）**：
    - **抖音（关闭 Cookie 免登录）**：`douyin.com/video/7720622179963948303` 秒级解析出 `1080P`（`88.02 MB`）与 `720P`（`66.32 MB`），`haoke.5` 首包在约 13 秒内完成 `1080P` 无水印下载（`92,292,968` 字节，`ftypisom` 有效 MP4）。
    - **快手（关闭 Cookie 免登录）**：`kuaishou.com/short-video/3xaz5gcx2mny6ha` 秒级解析出 `H.264`（`1.39 MB`）与 `H.265`（`0.71 MB`），完成下载（`1,454,714` 字节，`ftypisom` 有效 MP4）。
    - **本地离线提取 MP3（内置 FFmpeg）**：对刚下载的快手 MP4 执行 `⋮ → 提取音频 → MP3`，成功在 `Download/Seal/Audio/` 生成有效 `ID3v2.4` MP3（`165,595` 字节）。
    - **B 站（开启 Cookie 回归）**：`BV1GJ411x7h7` 解析正常，`30216 - audio only` 成功下载为 `1,814,821` 字节 `.m4a`；无效链接错误输出与 `logcat` 均**不再出现** `Deprecated Feature` 输出模板告警和 `skipping cookie file entry` 6 列 Cookie 告警。
  - **注**：上述 `88.02 MB` 抖音下载、`1.39 MB` 快手下载、`165,595` 字节 MP3 提取与 B 站回归在 `haoke.5` 首包完成；终包（仅修正快手码率单位显示与抖音标签文案）复测了冷启动、`gfxinfo` 与双端 `FormatPage`。
- **更新通道绑定 / Update Channel Binding**：浩科工具站尚无 Seal 既有目录条目，本包 `HaokeUpdateController.SOFTWARE_ID` 保持空串以安全关闭（未写入占位符）；待官网创建条目并完成通道 `register` 后，需将真实 `softwareId` 编译进下一版正式包方可接收线上更新弹窗。

## English Summary

- **Strict Bilingual Locale (`locales[0]`)**: Simplified Chinese (`海豹视频下载`) for any primary `zh` locale; English (`Seal`) for all other primary locales, with 69 pre-launch/shortcut resource folders aligned and `uiMode`-safe `Configuration` wrapping.
- **Engine & Stability**: Upgraded `youtubedl-android` to `0.18.1` (QuickJS, 16 KB page alignment, `pstree`), hardened `ACTION_VIEW` and custom-command argument handling, and fixed cold-start share intents, error notification strings, mobile-network enforcement, MMKV debounce, and off-main-thread file-size computation.
- **13 Feature Additions**: Prefer original audio & language tags, plain-language error diagnostics with one-tap settings jump, batch queue controls, Netscape `cookies.txt` import/export, offline MP3/M4A extraction via bundled FFmpeg, configurable concurrency (`1/2/3/5`), opt-in clipboard auto-read & `.txt` batch import, FAT32/exFAT filename sanitization, missing-history cleanup & re-download, pre-download free-space check & launcher shortcuts, JS runtime policy & opt-in EJS remote components, preserve upload timestamp, and temp/APK cache stats & cleanup.
- **Deep-Sea Matte Dark UI & Adaptive Icon**: Redesigned dark studio theme with zero M3 surface-tint lilac wash, `#0B1117` launch window background, floating split bottom dock, refreshed task/history/settings cards & dialogs, and a matching multi-density Android Adaptive Icon (`design/` holds the workbench spec, tokens, and motion spec).
- **Signed Update Client (v1)**: Ed25519-pinned, rollback-checked update notification client (`com.junkfood.seal.updates`) with incompatible upstream GitHub APK self-updates disabled. No new permissions, background services, or telemetry.
- **Physical-Device Fixes (`haoke.4`)**: Fixed `App.onCreate` cold-start crash (`applicationScope` init ordering & lazy `templateListStateFlow`), hid floating dock during `FormatPage`/`PlaylistSelectionPage`, restored top-bar padding on scrollable screens, darkened and aligned `PreferencesHintCard`, fixed status-bar icon contrast above modal sheets, refined empty-state wrap, added desktop/mobile toggle in built-in cookie `WebViewPage` (defaulting to desktop for `douyin.com`), and updated `ErrorDiagnostic` for `fresh cookies` / `ttwid`.
- **Direct Douyin & Kuaishou Public Video Resolver (`haoke.5`)**: Added pure-Kotlin `ShortVideoResolver.kt` (no new dependencies; public share-page parsing design inspired by `wujunwei928/parse-video`, MIT License, Copyright (c) 2022 wujunwei928) supporting cookie-less Douyin (`1080P`/`720P` watermark-free) and Kuaishou (`H.264`/`H.265` with backup CDN & expiry re-resolve) public videos, falling back to `yt-dlp` for post-processing options. Fixed `OUTPUT_TEMPLATE_DEFAULT` deprecation warnings, 7-column Netscape cookie serialization & Chromium expiry conversion, sheet hide/show race, `FormatPage` FAB styling & `96dp` bottom clearance, `FormatItem.containsAudio` typo, clean URL bookmarking, WebView title ellipsis & localized labels, single-line battery hint, Kuaishou bitrate units, and Douyin two-column format labels.

## 构建说明 / Build

```bash
./gradlew :app:assembleGenericRelease -PnoSplits
```

完整构建依赖与上游说明请参阅 [README.md](README.md)。
