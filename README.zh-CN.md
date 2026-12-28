# BRICK PRO JAVA游戏 v0.4.1 — 源码归档

对应 2026-12-20 的 `BRICK-PRO-J2ME-v0.4.1.zip`。本包用于开发维护，不是 TF 卡安装包。它由保留下来的原始 v0.2 完整修改源码与 v0.4.1 发布包内的原始补丁、脚本、配置组成；没有反编译或猜测替代原始源码。

## 文件结构

| 路径 | 用途 |
| --- | --- |
| `freej2me-plus/` | FreeJ2ME-Plus 上游完整 Java、C/libretro 源码、原 v0.2 修改器源码、GPL 许可证、上游构建文件 |
| `source-patches/` | 原 v0.4.1 发布包的全部 15 个 Java 补丁、兼容辅助类和回归测试，逐字节保留 |
| `tf-overlay/Apps/J2ME-Value-Editor/` | 原 v0.4.1 应用入口、字体探测源码、RetroArch 启动脚本、核心设置、图标、204 字节内部启动标记 JAR（不是游戏） |
| `tf-overlay/Emus/JAVA/` | 原厂游戏分类入口、JAVA游戏图标和 ROM 路径配置 |
| `reference/` | 原始上游 JAR 及 v0.2 补丁前 JAR，用于保持发布版依赖与未改动类不变；二进制是编译参考，不是源码的替代品 |
| `build.py` | 本次补充的宿主机开发构建脚本 |
| `AI-HANDOFF.md` | 给后续维护者的项目说明和改动位置 |

## 构建（Windows、Linux、macOS）

在电脑上解压此源码包，不要解压到 TF 卡。准备 Python 3.9+（建议 3.11）和 JDK 17（必须是 JDK 而非 JRE）。JDK 17 用来执行原有字节码补丁工具，生成的掌机运行辅助类仍以 Java 8 为目标。

```sh
python build.py --jdk "C:/Program Files/Java/jdk-17"
```

也可先正确设置 `JAVA_HOME`，直接执行 `python build.py`。默认重新编译修改器及其接入层的四个 Java 源文件，保留其他历史 JAR 成员，再依次执行颜色、文件名扫描、生命周期补丁。产物是 `build/freej2me_plus-lr.jar`。

如果只修改 `source-patches/`、启动脚本或配置，建议从发布时完全一致的 v0.2 编译产物起步，避免切换编译器造成不必要的变化：

```sh
python build.py --baseline
```

若还要修改 `freej2me-plus/src` 中其他类（例如平台 API），用 `--extra-source` 指定相对该目录的 Java 文件，可多次传入；不要与 `--baseline` 一起使用。

```sh
python build.py --extra-source org/recompile/mobile/Mobile.java
```

原 v0.2 使用 Eclipse ECJ 直接编译四个修改文件，构建时验证 10 个生成的 class 与历史 v0.2 JAR 逐字节一致。此次新增的 `build.py` 默认使用 JDK 17 的 `javac --release 8`，不是原始的 ECJ 命令，JAR 字节及时间戳不保证完全相同。必须针对生成的 JAR 重新回归测试，尤其是修改字节码补丁所针对的类之后。原始 Ant 完整构建配置也在 `freej2me-plus/build.xml`；它本身不自动应用本项目后续补丁。

### 生成完整安装包

如果有原始 `BRICK-PRO-J2ME-v0.4.1.zip`（原发布版 SHA256 见下文），把它留在电脑上，在源码目录运行：

```sh
python build.py --baseline --release-zip "BRICK-PRO-J2ME-v0.4.1.zip"
```

生成 `build/BRICK-PRO-J2ME-v0.4.1-rebuilt.zip`，复用原发布包的 ARM64 Java 8、字体及 native libretro 核心，替换重建的 Java JAR、脚本与配置。若编辑了四个修改器 Java 文件，请去掉 `--baseline`。注意必须输出到电脑，不自动安装进 TF 卡。修改版本时维护者应更新版本号、更新日志并先备份存档。不要把这个开发源码包直接覆盖进 TF 卡。

## 版本来源

* 上游源码：https://github.com/TASEmulators/freej2me-plus/tree/dcd6cc9b2e9dfaedb9b187e849ab0f0d4cc1094a
* ARM64 核心的历史来源：https://github.com/jukaLang/JukaHubV2/releases/tag/cores-aarch64
* 发布包的 Java 8 运行时：Eclipse Temurin 8u514-b01，原发行包自带。请保留原有 TF 运行环境，不用开发机的 Windows Java 覆盖它。
* FreeJ2ME-Plus 及本项目衍生代码适用随上游文件附带的许可证（GPL-3.0-or-later；第三方组件保留其原始许可证）。

| 历史文件 | SHA256 |
| --- | --- |
| 原 v0.4.1 发布 ZIP（43,698,258 字节） | `c7b6f210ec6ca5a658d6f3777b18d8f86be24fdeb7b1c53a167d2f4fde7ae25a` |
| 原 v0.4.1 发布版核心 JAR | `43473da8d19d60bed047e49a2f86cf990c391e87f66a44dfa5fa910cbb6327a3` |
| `reference/upstream-lr.jar` | `ee74481a808f170453165f62ab5b44dabf49234f45e3542c3f509abdca6cea6c` |
| `reference/v0.2-prepatch.jar` | `ef04cfccb9a97e7cc3417bc52ca53a414c8d4d50798ca9f9b4441a96c561959b` |

## 验证范围

* 原始 v0.4.1 历史 ZIP CRC 全部通过。
* 与原始 v0.2 编译 JAR 比较：新增四个、修改六个 class，没有其他成员差异。见 `AI-HANDOFF.md`。
* 本次在 Windows Java 8 中实际编译并运行发布版自带测试：整数及数组数值搜索和修改、颜色（红绿蓝及白色）、映射输出、修改器退出和 MIDlet 退出（应用列表与原厂直启两条流程）、86 个模拟测试 JAR 的文件名扫描/URI/会话恢复、中文空格文件名直接选择并加载 MIDlet。没有使用真实游戏 ROM。
* 本次没有 JDK 17 完整开发工具链或 BRICK PRO 真机：新补充的 `build.py` 没有完整执行三阶段字节码补丁构建；运行测试对象是历史发布 JAR，而不是新编译的最终产物。Linux ASCII locale 的软链接兼容逻辑仍需 Linux/设备回归。
* 归档保留历史逻辑，不改变 v0.4.1 实际功能；空列表提示可能仍写 Roms/J2ME（真正读取目录由 `launch.sh` 指定为 Roms/JAVA）。即时存档未实现。不要把历史缺陷误当作新修复。

本包不含掌机 Java 运行时、ARM64 编译后的 `.so`、字体、游戏 ROM、游戏存档或用户配置。运行版仍以原发布包为准。
