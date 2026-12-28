# BRICK PRO J2ME v0.5.1 — 后续开发说明

此源码包继承 v0.4.1 完整源码归档。优先读取 README.zh-CN.md。实际编译入口 build.py 从精确的 v0.4.1 发布核心 JAR 叠加编译修改的类，不再重复注入旧 LifecyclePatch 中 ValueMenu 与 Libretro 的补丁。历史 source-patches 保留作参考，不能再对 v0.5.1 JAR 重跑。

- ValueMenu.java：简体中文 UI、独立 480×360 画面、主菜单左右键直接调速、候选表自动保存/加载，保留手动写入确认。
- ValueSearch.java：扫描并保存明确的反射定位路径。静态字段、MIDlet 对象根、数组路径；临时容器元素/显示对象不持久化。恢复不写值，动态对象路径复核。
- CheatTable.java：基于 JAR SHA-256 的版本隔离，UTF-8 .j2ct 文件，临时文件+原子重命名，搜索失败不覆盖旧结果。
- MIDletEnhancements.java：连续虚拟时钟和 Thread.sleep 比例处理；MobilePlatform.java：暂停边界、模拟器帧率比例。
- Libretro.java：关联实际 JAR（非 library.jar 标记），在暂停后尝试首次自动恢复，独立菜单分辨率及关闭时恢复游戏分辨率，ReturnFlow.restartFlag() 直接接入，历史颜色修复与 A/B 映射保留在基线 JAR。
- tf-overlay/Apps/J2ME-Value-Editor/launch.sh：设置独立记录目录、TF 根路径，其他启动逻辑保留。ui/ 字体单独加载。
- tests/V05Check.java 与 TableProbe.java：实际 Java 8 测试，不含任何游戏 ROM。
- 请不要覆盖用户 ROM、自带游戏 RMS 存档、其他模拟器配置。不要把源码或 source-patches 复制进 TF 卡根目录。即时存档不在本次改动范围。


## 构建与发布

运行 `build.py --release-zip <v0.4.1 完整包路径>`（详见 README.zh-CN.md），使用 release 基线 JAR 保留历史字节码补丁。后续版本只发布完整安装包和源码包，不发布增量包；参见 RELEASING.md。
