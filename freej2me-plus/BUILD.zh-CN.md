# BRICK PRO · J2ME 通用数值修改器 v0.2 源码

基于 FreeJ2ME-Plus `dcd6cc9b2e9dfaedb9b187e849ab0f0d4cc1094a`。游戏库在 `src/org/recompile/freej2me/GameLibrary.java`，修改器在同目录的 `ValueMenu.java`、`ValueSearch.java`，画面和按键接入在 `Libretro.java`。`brick-pro-app/` 包含 TF 卡应用的启动脚本和设置。开源许可见 `LICENSE` 及原仓库的文件说明。

用 JDK 8 和 Apache Ant 重建 Java 核心。

```sh
ant -Dsource.version=1.8 -Dtarget.version=1.8 jar-libretro
```

将 `build/freej2me_plus-lr.jar` 放进应用目录下的 `system/`。发行包基于 JukaHub 的同版本原始 JAR，替换了上述四个 Java 单元的编译产物，沿用 JukaHub 发布的 ARM64 `freej2me_plus_libretro.so`。

[对应上游源码](https://github.com/TASEmulators/freej2me-plus/tree/dcd6cc9b2e9dfaedb9b187e849ab0f0d4cc1094a) · [ARM64 核心发布记录](https://github.com/jukaLang/JukaHubV2/releases/tag/cores-aarch64)
