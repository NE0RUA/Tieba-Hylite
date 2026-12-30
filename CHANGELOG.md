**v1.2.0-fix2 紧急热更新日志**

### 紧急修复
- **修复 `v1.2.0-fix` 点击任意页面直接闪退的严重崩溃**：
  - 根因：新页面首次挂载 `HieOneShotDestinationContainer` 时，Compose `NodeCoordinator.updateLayerBlock` 会在首帧布局完成前以 `size = 0x0` 触发 `graphicsLayer` 回调；`computeHieOneShotFrame` 中的 `originRect.width.coerceIn(32f, w)` 在 `w = 1f < 32f` 时抛出 `IllegalArgumentException: Cannot coerce value to an empty range: maximum 1.0 is less than minimum 32.0`，导致所有接入卡片一镜到底的页面（帖子、贴吧、搜索、设置、个人页、通知等）点击即闪退。
  - 修复：为 `drawWithContent` 与 `graphicsLayer` 增加 `size < 2f` 及非有限值保护，并在 `computeHieOneShotFrame` / `HieMorphClipShape` 中动态收敛下界与全参数有限性校验，确保任何布局时序、超界坐标或弹簧过冲下均不会抛出异常；对硬件屏幕圆角读取补充 `runCatching` 兜底。
- **优化一镜到底转场时序与不透明背景表现**：
  - 将一镜到底外层占位转场调整为 `fadeIn(0.99f, tween(360))` / `fadeOut(0.99f, tween(300))`，避免原先 `0.999f -> 1f` 低于 Compose `SpringSpec` 默认可见阈值（`0.01f`）导致外层转场提前结束的问题，保证展开/返回收起全程不透底且平滑流畅。
  - 新增 `computeHieOneShotFrame` 零尺寸/极小容器/非有限值/弹簧过冲回归单元测试。
