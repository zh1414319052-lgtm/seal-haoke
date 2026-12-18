# 海豹视频下载（Seal 浩科优化版 / Haoke Edition）

> **声明 / Notice**：本仓库为基于开源项目 [JunkFood02/Seal](https://github.com/JunkFood02/Seal)（`GPL-3.0`，上游基线 `v2.0.0-alpha.5` / `5a4f5fb920e668424b4ffffa321d36f269c2e019`）的二次优化与界面重设计版本对应的完整机器可读源码，**非上游官方发布**。原项目名称、图标、商标及上游代码版权均归原权利人所有。
>
> This repository publishes the corresponding machine-readable modified source code for the **Haoke Edition** of [JunkFood02/Seal](https://github.com/JunkFood02/Seal) (`GPL-3.0`, upstream baseline `v2.0.0-alpha.5` / `5a4f5fb9`). It is **not** an official upstream release; original copyrights, names, icons, and trademarks remain with their respective owners.

## 当前版本与产物信息 / Release Info

- **版本号 / Version**：`2.0.0-alpha.5-haoke.3`（`arm64-v8a` `versionCode: 200000172`）
- **应用包名 / Application ID**：`com.junkfood.seal.haoke`（独立包名与独立签名，`FileProvider` 隔离为 `com.junkfood.seal.haoke.provider`，可与官方原版 `com.junkfood.seal` 安全共存）
- **系统与架构 / Requirements**：Android 7.0+（`minSdk 24`，`targetSdk 35`），`arm64-v8a`
- **正式安装包 / APK**：`海豹视频下载_v2.0.0-alpha.5-haoke.3_arm64-v8a.apk`
  - **大小 / Size**：`66,551,750` bytes（`63.47 MB`）
  - **SHA-256**：`86c538e4a629b2f5c5f5a5278bd6de718f2ecc3cc014126b3dabdd4103bc7dda`
  - **签名 / Signature**：APK Signature Scheme v2 + v3，`RSA-4096`（`CN=Haoke Tools, OU=Seal, O=Haoke, C=CN`）
  - **证书 SHA-256**：`19b7b7792e7cdeacf738d02299a7fe3174a7a80f18ae66c4f6d77549fe5a93e0`
- **开源协议 / License**：GNU General Public License v3.0（详见 [LICENSE](LICENSE)）
- **统一公开入口 / Download & Info**：[浩科工具站 (haoke.org)](https://www.haoke.org)

## 相对上游的主要改动（2026-12-18）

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

## 验证状态与已知限制 / Verification & Known Limits

- **单元测试 / Unit Tests**：`AUTO TESTED` — `:app:testGenericDebugUnitTest` **13/13 PASS**（`ExampleUnitTest: 2`、`HaokeUpdateValidatorTest: 7`、`LanguageSettingsTest: 4`，0 失败、0 跳过）。
- **构建与 Lint**：`AUTO TESTED` — `:app:assembleGenericRelease -PnoSplits`（含 R8 压缩、资源裁剪与 `:app:lintVitalGenericRelease`）通过；`zipalign` 与 `apksigner verify`（v2/v3）通过；100 条 `application-label*`（8 `zh*` = `海豹视频下载`，92 非 `zh` = `Seal`）与 3 条桌面快捷方式词条全零错误；881 个 ZIP 条目零敏感泄漏。
- **物理真机实测 / Physical Device**：`NOT TESTED`（打包时无已连接真机，未以模拟器替代；UI 实机观感、功能运行与 Release 流畅度待真机复测）。
- **更新通道绑定 / Update Channel Binding**：浩科工具站尚无 Seal 既有目录条目，本包 `HaokeUpdateController.SOFTWARE_ID` 保持空串以安全关闭（未写入占位符）；待官网创建条目并完成通道 `register` 后，需将真实 `softwareId` 编译进下一版正式包方可接收线上更新弹窗。

## English Summary

- **Strict Bilingual Locale (`locales[0]`)**: Simplified Chinese (`海豹视频下载`) for any primary `zh` locale; English (`Seal`) for all other primary locales, with 69 pre-launch/shortcut resource folders aligned and `uiMode`-safe `Configuration` wrapping.
- **Engine & Stability**: Upgraded `youtubedl-android` to `0.18.1` (QuickJS, 16 KB page alignment, `pstree`), hardened `ACTION_VIEW` and custom-command argument handling, and fixed cold-start share intents, error notification strings, mobile-network enforcement, MMKV debounce, and off-main-thread file-size computation.
- **13 Feature Additions**: Prefer original audio & language tags, plain-language error diagnostics with one-tap settings jump, batch queue controls, Netscape `cookies.txt` import/export, offline MP3/M4A extraction via bundled FFmpeg, configurable concurrency (`1/2/3/5`), opt-in clipboard auto-read & `.txt` batch import, FAT32/exFAT filename sanitization, missing-history cleanup & re-download, pre-download free-space check & launcher shortcuts, JS runtime policy & opt-in EJS remote components, preserve upload timestamp, and temp/APK cache stats & cleanup.
- **Deep-Sea Matte Dark UI & Adaptive Icon**: Redesigned dark studio theme with zero M3 surface-tint lilac wash, `#0B1117` launch window background, floating split bottom dock, refreshed task/history/settings cards & dialogs, and a matching multi-density Android Adaptive Icon (`design/` holds the workbench spec, tokens, and motion spec).
- **Signed Update Client (v1)**: Ed25519-pinned, rollback-checked update notification client (`com.junkfood.seal.updates`) with incompatible upstream GitHub APK self-updates disabled. No new permissions, background services, or telemetry.

## 构建说明 / Build

```bash
./gradlew :app:assembleGenericRelease -PnoSplits
```

完整构建依赖与上游说明请参阅 [README.md](README.md)。
