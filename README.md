# BRICK-PRO-J2ME

TrimUI BRICK PRO 原厂系统的 Java ME（J2ME）游戏模拟器与数值修改器，基于 [FreeJ2ME-Plus](https://github.com/TASEmulators/freej2me-plus)。

## 安装与下载

- [v0.4.1 完整安装包（Release）](https://github.com/HumPhryone/BRICK-PRO-J2ME/releases/tag/v0.4.1)
- [安装及按键说明](tf-overlay/Apps/J2ME-Value-Editor/INSTALL.zh-CN.md)

游戏放在 TF 卡 `Roms/JAVA/`，刷新原厂游戏列表后，进入「游戏 → JAVA游戏」启动。L2+R2 呼出数值修改器。原生 RMS 存档可用，RetroArch 即时存读档尚未实现。

## 开发源码

当前 `main` 为 v0.4.1 源码归档，包含对应历史版本的完整 Java/C 上游源码和后续原始补丁、脚本和测试。维护者应先阅读：

- [AI-HANDOFF.md](AI-HANDOFF.md)：架构、目录、补丁链、兼容性和维护注意事项。
- [README.zh-CN.md](README.zh-CN.md)：构建方式、发布版哈希、已验证范围。

| 目录 | 内容 |
| --- | --- |
| `freej2me-plus/` | 上游及数值修改器源代码 |
| `source-patches/` | v0.4.1 原始补丁、辅助类和测试 |
| `tf-overlay/` | 原厂系统启动配置与适配脚本 |
| `reference/` | 原始编译参考 JAR |
| `build.py` | 宿主机构建及安装包重打包脚本 |

本源码不含游戏 ROM、存档、掌机 Java 运行时或 ARM64 预编译核心。安装请使用 Release，而不是复制本仓库源码到 TF 卡。已验证历史发布 JAR 的桌面回归测试；新增构建脚本尚需在 JDK 17 环境验证完整流程。

## 许可证

FreeJ2ME-Plus 派生源码沿用 GPL-3.0-or-later；第三方组件沿用各自原许可，见 [LICENSE](LICENSE) 和相关文件说明。上游对应提交：`dcd6cc9b2e9dfaedb9b187e849ab0f0d4cc1094a`。
