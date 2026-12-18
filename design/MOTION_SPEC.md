# 海豹视频下载（Seal）动态交互规格（Style B · 深海磨砂暗室风）

本规格遵循 `ui-design-prompts` 安卓动态交互标准与“材质保真与流畅度平衡红线”：所有高频动画仅驱动合成层属性（`graphicsLayer` 位移/缩放/透明度、颜色渐变），不在滚动列表项或动画每帧动态修改 `blurRadius` / 布局宽高 / 阴影半径。

| 动效 ID | 页面/对象 ID | 目的 | 触发与前置状态 | 起始 → 目标状态 | 变化属性 | 时长 / 弹簧参数 | 中断与反向 | 业务提交与恢复 | 减少动态效果替代 |
|---|---|---|---|---|---|---|---|---|---|
| M1 | `FloatingSplitDock.activeCapsule` | 解释 4 个顶层导航（队列/记录/命令/设置）之间的空间切换 | 点击底栏标签且非当前页 | 旧胶囊位置/透明度 → 新胶囊位置/高亮 | 背景色、内容色、轻量缩放 `0.94→1.0` | `animateColorAsState(200ms)` + `spring(dampingRatio=0.82f, stiffness=520f)` | 新点击立即重定向至最新目标路由 | `NavController.navigate` 立即同步提交，不依赖动画回调 | 直接切换高亮色与图标 |
| M2 | `FloatingSplitDock.downloadFab` | 强化主下载按钮按压触感与反馈 | 按下/松开右侧冰川青圆形下载钮 | `scale 1.0 → 0.92 → 1.0` | `graphicsLayer { scaleX; scaleY }` + 轻量触觉反馈 | `spring(dampingRatio=0.72f, stiffness=600f)` | 手指移出或取消立即弹回 `1.0` | 松开即发 `Action.ShowSheet()` | 无缩放，仅保留涟漪与触觉 |
| M3 | `FloatingSplitDock` 显隐 | 进入二级设置/日志/详情页时平滑让出底部空间，返回顶层时恢复 | `currentRoute in TopDestinations` 变化 | `alpha 0→1`, `translationY +24dp→0` | `AnimatedVisibility(fadeIn/Out + slideIn/OutVertically)` | `enter: 220ms FastOutSlowIn`, `exit: 160ms FastOutLinearIn` | 快速往返立即反向过渡，退出期间禁用点击 | 不影响导航栈状态 | 瞬时 `fadeIn/Out(80ms)` |
| M4 | `DeepSeaSegmentedTrack.activePill` | 清晰反馈队列筛选（全部/下载中/已取消/已完成）切换 | 点击未选中分段标签 | 旧项透明 → 新项 `#38BDF8→#0EA5E9` 胶囊 | 背景渐变、文字色 `#94A3B8↔#06202E` | `spring(dampingRatio=0.86f, stiffness=480f)` + `180ms` 色值过渡 | 连续切换直接更新 `activeFilter` | `derivedStateOf` 立即刷新列表 | 直接切色 |
| M5 | `VideoCardV2` 进度线与圆环 | 平滑呈现真实 `yt-dlp` 下载进度，避免跳变 | `Task.DownloadState.Running(progress)` 更新 | `prevProgress → progress` | `animateFloatAsState` 驱动 3dp 进度条宽度占比与 52dp 圆环弧度 | `ProgressIndicatorDefaults.ProgressAnimationSpec` | 任务取消/完成/失败立即切换状态分支 | 仅反映真实下载进度，不伪造进度 | 直接落点 |
| M6 | `SealModalBottomSheet` | 解释新建下载 / 任务操作表的层级进退 | 点击 FAB 或任务 `⋮` | 底部滑入 + `#05090EB8` 遮罩淡入 | `ModalBottomSheet` 默认跟手拖动 + `scrimColor` 淡入淡出 | M3 平台默认弹簧（`skipPartiallyExpanded` 按场景） | 下滑/点外部/返回键可随时关闭 | 关闭不取消已在后台运行的下载任务；未提交链接保留于输入态 | 系统动画缩放为 0 时直接显现 |
| M7 | `SealDialog` / `DropdownMenu` | 聚焦确认/单选/队列批量菜单 | 点击菜单 `⋮` 或触发确认弹窗 | `alpha 0→1`, `scale 0.96→1.0` | Compose M3 `Dialog` / `DropdownMenu` 缩放淡入 | M3 平台默认时序 | 返回键/点外部立即关闭 | 危险操作（清空队列、清理失效记录）须点击确认按钮才执行 | 直接显示/隐藏 |
