# BRICK PRO JAVA游戏 v0.5.1 完整安装包

适用于 TrimUI BRICK PRO 原厂系统，基于 FreeJ2ME-Plus。此包可直接全新安装或覆盖升级，无需先安装 v0.4.1。

## 安装
1. 退出游戏，备份 TF 卡上的 Apps/J2ME-Value-Editor/saves、cheat-tables 以及原有的 Emus/JAVA 配置。
2. 将 ZIP 解压到 TF 卡根目录，合并 Apps、Emus、Roms，同名文件覆盖；不要先删除已有目录。
3. 将自己拥有的 .jar 游戏放入 Roms/JAVA。原有游戏 ROM 不需要重新复制。
4. 安全弹出 TF 卡，重启掌机，原厂游戏列表中刷新 ROM，然后选择「JAVA游戏」。
5. 需原厂系统自带 RetroArch/ra64.trimui；本包包含 ARM64 Java 8、FreeJ2ME-Plus 核心、启动器和字体。不需要 JukaHub。

## v0.5.1 功能
- L2+R2 呼出中文数值修改器，方向键选择，A 确认，B 返回。
- 游戏速度直接用左右键调整 0.5x 至 3.0x（11 档），每次游戏启动默认为 1.0x。
- 搜索、再次筛选及修改数值；按 JAR SHA-256 保存可重新定位的候选记录至 Apps/J2ME-Value-Editor/cheat-tables。
- 改名或移动相同 JAR 不改变搜索记录标识；历史候选可能因游戏状态变化而失效，修改前务必核对。
- 继承 v0.4.1 的正常颜色、按键映射、中文文件名与原厂列表直接启动。
- 即时存档尚未实现，请使用游戏内自带的存档功能。

## 注意
完整包包含启动运行所需文件与空 ROM 目录，不包含游戏 ROM、已有用户存档或搜索记录。覆盖升级前仍建议备份存档及自定义配置。此前桌面 Java 8 测试已通过，BRICK PRO 真机全面验证尚未完成。
FreeJ2ME-Plus: https://github.com/TASEmulators/freej2me-plus