# BRICK-PRO-J2ME

TrimUI BRICK PRO 原厂系统的 FreeJ2ME-Plus Java ME 模拟器适配版。

**当前版本：v0.5.1** · [下载完整安装包与源码](https://github.com/HumPhryone/BRICK-PRO-J2ME/releases/tag/v0.5.1)

- 原厂「游戏 → JAVA游戏」直接启动 `Roms/JAVA` 中的 JAR。
- L2+R2 呼出中文数值修改器，主菜单左右直接调节 0.5x–3.0x 的 11 档速度。
- 按游戏 SHA-256 保存、重新定位数值搜索候选；不自动写入历史值。
- 保留 0.4.1 的字体、原有按键映射、颜色和游戏退出修复。

完整包解压到 TF 卡根目录即可全新安装或覆盖升级，无需事先安装旧版。升级前备份存档与自定义设置。

- [详细中文说明、构建方法](README.zh-CN.md)
- [AI 开发交接](AI-HANDOFF.md)
- [发布规范](RELEASING.md)
- [完整 Java 源码](freej2me-plus/src/)
- [TF 卡布局](tf-overlay/)

基于 [FreeJ2ME-Plus](https://github.com/TASEmulators/freej2me-plus)，遵守 GPL-3.0-or-later；Noto Sans SC 字体遵守 SIL OFL 1.1。历史 ARM64 核心复用，v0.5.1 不具备即时存档，尚未完成全面真机验证。

NANO 版本独立维护：[BRICK-PRO-NANO-J2ME](https://github.com/HumPhryone/BRICK-PRO-NANO-J2ME)。
