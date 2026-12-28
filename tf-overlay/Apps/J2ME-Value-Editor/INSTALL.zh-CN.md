# BRICK PRO JAVA游戏 v0.4.1（完整安装包）

## 安装（原厂 TrimUI OS）
1. 退出游戏并备份旧存档目录 Apps/J2ME-Value-Editor/saves；建议同时备份 Emus/JAVA 原有配置和启动脚本。
2. 将压缩包中的 Apps、Emus、Roms 文件夹复制到 TF 卡根目录，合并并覆盖同名文件。不要先删除旧应用目录或 Emus/JAVA 目录。
3. 游戏改为放在 Roms/JAVA 第一层，保留 .jar 原文件名。升级时，把旧 Roms/J2ME 的 JAR 移到 Roms/JAVA；同名文件先确认内容，不要盲目覆盖。原有 Roms/JAVA 的游戏无需移动。现有封面可从 Imgs/J2ME 移至 Imgs/JAVA（可选）。不要移动或删除 saves 目录。
4. 安全弹出 TF 卡，重启掌机；进入「游戏」，按 MENU 选择刷新 ROM 列表。
5. 进入「JAVA游戏」，直接选择游戏启动。应用中的「JAVA游戏」是备用入口，显示原模拟器内的列表。

需要原厂基础包中的 RetroArch/ra64.trimui。已内置 ARM64 Java 8、字体、FreeJ2ME-Plus 核心与修改器，不需要 JukaHub 或 FreeJ2ME-MiyooMini。
Emus/JAVA 配置指向 Apps/J2ME-Value-Editor 中的模拟器；请保留此实际文件夹名。两种入口共用存档。本包不包含游戏或示例 ROM，也不提供即时存档兼容支持。

## v0.4.1 更新
- 两种入口统一读取 Roms/JAVA，封面目录统一为 Imgs/JAVA。原有存档目录不变；模拟测试已验证中文路径迁移后读取旧 RMS 存档。

## v0.4 更新
- 整合 v0.3 的颜色修复、中文文件名支持、字体兼容、退出流程及原有按键映射。
- 原厂游戏分类直启 JAR；入口名「JAVA游戏」，使用用户提供的图标。
- 正常 MIDlet 退出和修改器中的 Return to game list：从「游戏」分类启动时返回原厂列表；从「应用」启动时返回内部列表。
- 不安装额外模拟器，不覆盖已有存档或 ROM。启动时仅清除旧应用目录中原来附带的 cang.jar Demo。
- 源码补丁保留在应用目录内的 source-patches，供后续维护，不需要单独安装，TF 卡根目录无该文件夹。

## 操作
A 确认/Fire，B 返回/右软键（取决于游戏），Y 数字9、Start 数字7、X 数字0、Select 左软键、L/R 数字1/3。
方向键移动，左摇杆可用九宫格；其余按键沿用核心映射。右摇杆保留原有指针逻辑。
修改器：L2+R2 呼出。New search 输入当前数值；使该数值在游戏中变化，Narrow matches 输入新值；View matches 选择结果并写入新值。
左右选择数字位，上下调整，A 确认、B 返回。支持有符号32位整数及整数数组；编码或短暂计算值可能搜不到。

## 退出和存档
游戏内正常退出，或通过 L2+R2 打开的修改器选择 Return to game list。
请先使用游戏自带存档；直接返回可能丢失未保存的进度。即时存档功能未实现，不能依赖 RetroArch 的即时存读档。
遇到异常可使用原厂底部菜单键退出模拟器。

## 排查
- 启动日志：Apps/J2ME-Value-Editor/launch.log，包含日期、Java 字体探测、核心日志与游戏选择信息。
- 若游戏分类没有出现，重启并刷新 ROM 列表，检查 Emus/JAVA/config.json 及 Roms/JAVA 下是否存在 .jar。
- 若启动异常，保留日志和 saves 目录；不要格式化或删除存档。
- 桌面 Linux 已验证中文/空格 JAR 的选择及加载，模拟原厂启动器与退出回列表，原有颜色及数值修改回归测试。未连接 BRICK PRO 真机，仍需实机验证。

## 来源
FreeJ2ME-Plus: https://github.com/TASEmulators/freej2me-plus/tree/dcd6cc9b2e9dfaedb9b187e849ab0f0d4cc1094a
ARM64 核心: https://github.com/jukaLang/JukaHubV2/releases/tag/cores-aarch64
运行时 Eclipse Temurin 8u514-b01: https://github.com/adoptium/temurin8-binaries/releases/tag/jdk8u514-b01
字体 zpix 沿用 v0.3，SHA256: 50880b1ac5536f285830a7d362203e319995e1d153f475f7b314ddadc738bc4d。
source-patches 保留兼容层、字节码补丁与测试源码，不是完整上游源码。
