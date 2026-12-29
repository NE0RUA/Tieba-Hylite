**v1.2.0 更新日志**

### 品牌与视觉焕新
- 软件正式更名为 **Hyper-Tieba**，并更新相关弹窗文案、默认图标名称与启动屏字标（`Hyper-Tieba`）。
- 使用画图模型重新设计 **HyperOS 4 × iOS 26 Liquid Glass** 风格图标（液态蓝渐变背景 + 磨砂气泡 `H` 镂空前景），重切 `mdpi`～`xxxhdpi` 全部自适应图标与圆形/方圆图标及启动屏素材。

### 深度融入 Hyper-Interaction-Engine (HIE v1.5.0)
- 引入 `cn.hie.engine` 核心物理与光学模块及可选 `cn.hie.engine.compose` 桥接模块（同步修正上游 `HieComposeGlassBatch.kt` 的 `CompositingStrategy` 导入）。
- 新增 `HieComposeBridge`，封装预分配弹簧预设、`Scale203` 曲线、`applyHieHyperMixTint` 微染色及并发粒子爆裂点赞动画 `HieLikeBurstIcon`（已接入帖子/楼层/信息流点赞按钮）。
- 页面切换升级为 HyperOS 4 景深转场（背景页 `0.935f` 缩放后退 + 视差淡入淡出），底部弹窗圆角对齐 `28dp`。
- 悬浮底栏、顶部标签栏与帖子底部浮条统一升级为 HIE 三层漫反射玻璃阴影（`BalancedDiffuse` / `TopBarDiffuse`），保留安全 `blur()` 管线。
- 首页滚动收起底栏接入 `rememberHieDockScrollConnection(thresholdDp = 6f)`（严格 `UserInput` 滞回）；悬浮底栏与顶部标签栏统一采用 `SearchTabBar` Folme 弹簧，按压/拖动悬浮底栏新增径向液态高光。
- 图片预览升级为 `HieScale203` 各向异性展开与动态圆角（`6dp -> 0dp`），非透明卡片叠加 `0.5%` 单次 `HyperMix` 主题微染色。

### 性能优化
- **Sketch 静态图解码优化**：为 GIF/WebP/HEIF 动图包装器分别限定 MIME，并在读取 `info.isAnimated` 后立即通过无栈异常中止，消除静态图最多 3 次无效整图解码。
- **冷启动解阻塞**：使用系统 `Application.getProcessName()`，将 `WebSettings.getDefaultUserAgent` 与 OAID IPC 移出主线程后台异步初始化。
- **DataStore 订阅合并**：将约 40 个独立协程与阻塞读取收敛为单一共享 `cachedPrefs` 收集器（保留乐观写后立即可读）。
- **状态流与帖子解析优化**：`collectPartialAsState` 直接以 `StateFlow.value` 作为首帧初值并移除多余 `flowOn(Dispatchers.IO)`；`PbPageRepository` 使用 `userMap` 将作者匹配降至 `O(1)` 并增加缺失用户兜底。

### 问题修复
- 修复点开帖子时偶现“这里什么都没有”空白页、需手动刷新才能加载的问题（`BaseViewModel` 改为 `Channel(UNLIMITED)` + 单 FIFO IO 泵 -> `MutableSharedFlow(replay = 16, extraBufferCapacity = 64)` 防止早发 `Init`/`Load` 丢失；`ThreadUiState.isRefreshing` 默认改为 `true`；保护 `Init.Success.reduce` 不覆盖已有数据/错误态；`ThreadPage` `LazyLoad` 绑定 `threadId`）。

### 测试
- 新增 `HieAndMviUnitTest`（10 个用例，覆盖 HIE 弹簧收敛、`Scale203`、`HieRotationSpec`、`HieGlassRegionPlanner`、`HieDockScrollCollapseAccumulator`、`HieCommentWaveHelper`、`HieHyperMixTint` 及 50 轮早发 Intent 零丢失验证）。
