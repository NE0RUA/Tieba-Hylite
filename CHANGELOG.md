**v1.1.6-fix 更新日志**
- 修复渐进模糊末端在高饱和度图片上出现明显水平色差/饱和度断层的问题（`ProgressiveBlurDefaults.Saturation` 从 `1.5f` 调整为 `1.0f`，并优化过渡遮罩渐变曲线）
