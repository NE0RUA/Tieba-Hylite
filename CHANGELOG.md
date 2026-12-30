**v1.2.0-fix 热更新日志**

### 问题修复
- **彻底修复打开新页面时背景变透明的问题**：
  - 移除进入页面转场的 `fadeIn`，保证进入页从首帧起始终 `alpha = 1.0`。
  - 通过 `wrapNavGraphWithHieOneShot` 为全部全屏路由提供统一的不透明主题背景容器 `HieOneShotDestinationContainer`（非透明主题恒为 `ExtendedTheme.colors.background`，透明壁纸主题在转场过渡期自动叠加柔光遮底并在静止时恢复透明），彻底避免 `MyScaffold` / `SettingsScaffold` 的 `Color.Transparent` 导致上一页透底。

### 新增 HIE v1.5.0 一镜到底（One-Shot Shared-Element Morph）
- 新增 `HieOneShotNavMorph.kt`：基于 HIE v1.5.0 `HieScale203` 各向异性曲线（`horizontalCenter` / `widthProgress` / `heightProgress`）、`HieSpring.ONE_SHOT_EXPAND` / `ONE_SHOT_COLLAPSE` 与 `HieGeometryKit.resolveScreenCornerRadiusPx` 硬件屏幕圆角，实现全链路绘制阶段零重组、等比无拉伸的卡片一镜到底展开与返回原位收起。
- 已为帖子信息流卡片（`FeedCard`）、首页贴吧卡片（`ForumItem`）、悬浮搜索按钮（`FloatingSearchButton`）、设置/个人页行项（`SettingsRow`）、消息通知卡片（`NotificationsListPage`）及搜索结果卡片（`SearchForumPage` / `SearchUserPage`）接入无状态点击坐标捕获。
- 搭配底层页面 `0.935f` HyperOS 景深后退缩放与轻柔玻璃描边，返回时可流畅收缩回对应卡片位置（多级页面连续返回均可记住各自来源卡片）。
