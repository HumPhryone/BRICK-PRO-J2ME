# 后续 AI / 开发者维护说明

## 项目约束

- 机型：TrimUI BRICK PRO，原厂 TrimUI OS，ARM64，已有系统的 RetroArch `RetroArch/ra64.trimui`。本项目不是独立系统，也不是 JukaHub。
- 原厂「游戏 → JAVA游戏」入口：`Emus/JAVA/config.json`、`Emus/JAVA/launch.sh`；通过 `BRICK_J2ME_DIRECT=1` 调用实际应用目录 `Apps/J2ME-Value-Editor/launch.sh`。应用入口供备用，两条入口共用存档。
- ROM `Roms/JAVA/*.jar`，封面 `Imgs/JAVA/`。继续保留 `Apps/J2ME-Value-Editor/saves/`；不要改实际目录名称，不要迁移或覆盖用户存档。不要附带 demo、其他模拟器或多余 TF 根目录。`source-patches` 是开发源码，非 TF 根目录运行依赖。
- L2+R2 呼出数值修改器；A 确认/Fire、B 返回/右软键、Y 9、Start 7，保留现有按键。本版本不支持即时存读档，依赖游戏自身 RMS 保存。
- 严禁将开发机的 Java 17 class 直接用于掌机 Java 8。运行辅助类使用 class major 52 或更低。构建过程中补丁工具本身可使用 JDK 17。

## 改代码应改哪里

| 模块 | 维护位置 |
| --- | --- |
| 搜索候选、二次筛选、写入整数/数组 | `freej2me-plus/src/org/recompile/freej2me/ValueSearch.java` |
| 修改器菜单及交互 | 同目录 `ValueMenu.java`；退出菜单项由 `source-patches/LifecyclePatch.java` 和 `ReturnFlow.java` 注入 |
| Java 进程、画面传输、游戏库和按键入口 | 同目录 `Libretro.java`（`Libretro$LibretroIO` 的退出标志由生命周期补丁注入） |
| 游戏列表显示 | 同目录 `GameLibrary.java`；文件扫描改由 `ScanPatch.java` 调用 `UnicodeFiles.java` |
| 中文及非 UTF-8 本地文件名 | `source-patches/UnicodeFiles.java`（保留显示名，通过安全临时链接兼容 Linux 非 UTF-8 JVM locale） |
| 颜色异常/整屏绿色 | `source-patches/Patch.java`，替换 `PlatformGraphics.flushGraphics` 中的 backlight 和 funlights 访问，避免影响正常色彩 |
| 退出游戏、返回列表、A/B 映射 | `source-patches/LifecyclePatch.java`、`ReturnFlow.java`，及 `tf-overlay/Apps/J2ME-Value-Editor/launch.sh` |
| 原厂游戏类目直接启动 | `source-patches/DirectLaunch.java`；`tf-overlay/Emus/JAVA/` 及应用 `launch.sh` |
| 字体探测、环境、崩溃日志 | `tf-overlay/Apps/J2ME-Value-Editor/fontfix/FontCheck.java`、`fontfix/bin/java`、`launch.sh` |
| native libretro 层 | `freej2me-plus/src/libretro/`；历史发布使用已编译的 ARM64 核心，未重新交叉编译 |

## 原始补丁链

v0.2 基础 Java 类已在 `freej2me-plus/src` 中；v0.3–v0.4.1 的历史实现是补丁工具对 JAR 中已有 class 的**字节码修改**，不是对所有原始 `.java` 直接改写。必须保留并应用这些补丁，不可只运行上游 Ant 就认为构建了 v0.4.1。

1. `Patch.java` 对 `PlatformGraphics.class` 修复显示颜色。
2. `ScanPatch.java` 对 `GameLibrary.class` 注入 `UnicodeFiles.listFiles`，并加入编译后的 `UnicodeFiles`（含内部类）及 `DirectLaunch`。
3. `LifecyclePatch.java` 修改 `Libretro$LibretroIO.class`、`ValueMenu.class`、`Mobile.class`、`MobilePlatform.class`，加入 `ReturnFlow`。
4. 运行布局与 ROM 路径采用 `tf-overlay` 的 v0.4.1 现有脚本、配置。`BRICK_J2ME_EXIT_REQUEST` 文件存在时由启动脚本关闭 RetroArch；未设置时沿用 native/JVM restart handshake 返回应用内列表。

核对历史 v0.2 JAR → v0.4.1 JAR 的成员差异：

```text
新增:
 org/recompile/freej2me/DirectLaunch.class
 org/recompile/freej2me/ReturnFlow.class
 org/recompile/freej2me/UnicodeFiles.class
 org/recompile/freej2me/UnicodeFiles$NamedFile.class
修改:
 org/recompile/freej2me/GameLibrary.class
 org/recompile/freej2me/Libretro$LibretroIO.class
 org/recompile/freej2me/ValueMenu.class
 org/recompile/mobile/Mobile.class
 org/recompile/mobile/MobilePlatform.class
 org/recompile/mobile/PlatformGraphics.class
删除: 无
```

这些变更全部有本源码包中保留的原始补丁/辅助类对应。不要在不理解原字节码补丁时把这些方法简单覆盖回上游版本。若后续改为直接整合补丁到 Java 源文件，要移除对应重复注入，并重新检验全部行为；本次归档没有进行这种重构。

## 回归与交付

源码里保留的 `*Check.java` 和 `Probe.java` 是开发测试，可在普通电脑上对已编译的 libretro JAR 测试。`ScanCheck` 需要 86 个测试 Jar，文件名和 Manifest 等结构见源码；`DirectCheck` 和 `RomMoveCheck` 用名为 `苍神录 测试.jar` 的空白自制 Probe MIDlet，而不使用苍神录商业游戏。先验证颜色、搜索、退出、中文路径及 RMS 迁移，再上真机。启动日志为 `Apps/J2ME-Value-Editor/launch.log`。

优先使用 `build.py --baseline` 复现原字节码补丁链，然后再修改。若修改 v0.2 四个核心 Java 文件，改用默认重新编译模式。新增完整构建脚本尚未在 JDK 17 环境中跑完，不要只凭脚本存在声称新产物已验证。保留原发布 ZIP 和存档作为回滚依据。
