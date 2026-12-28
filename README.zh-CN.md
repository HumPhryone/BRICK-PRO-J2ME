# BRICK PRO JAVA游戏 v0.5.1

基于已发布 v0.4.1 的改进版本（TrimUI BRICK PRO / 原厂 TrimUI OS）。
源码包只在电脑上解压，不能当作 TF 卡安装包。

## v0.5.1 改动

- 选中主菜单的「游戏速度」直接按左右键调整，立即应用，无需进入二级菜单或按 A 确认；最低 0.5x、最高 3.0x 停止。

其余功能继承 v0.5。

- L2 + R2 游戏修改器改为简体中文、独立 480×360 画面、抗锯齿字体。新增独立开源 Noto Sans SC 字体（SIL OFL 1.1，许可及版权声明随字体附带），不改变游戏自身的字体配置。读不到新字体时回退原有字体。
- 速度选择：0.5x、0.75x、1.0x、1.25x、1.5x、1.75x、2.0x、2.25x、2.5x、2.75x、3.0x。游戏虚拟时钟、被插桩的 Thread.sleep 和模拟器限帧同步调整；每次新启动默认 1.0x，并由游戏内菜单统一控制（不叠加 RetroArch 快进）。真实倍率取决于游戏循环、计时方式、性能；独立 Timer、原生等待、音频等不保证同步。
- 搜索记录：每次成功的首次或再次搜索自动保存可定位的候选；游戏 JAR 内容 SHA-256 隔离不同版本，同一 JAR 改名/移动不丢记录。首次呼出修改器自动尝试定位；手动选择“读取上次搜索记录”可重试。
- 从 MIDlet 根/已加载游戏静态字段追踪对象字段及固定索引数组，不保存 JVM 临时地址，不自动修改数值。不稳定的屏幕对象、容器元素等仅支持本次会话。读取时校验类名、字段名/类型、数组类型/长度，再显示当前值。写入前核对现场原值和当前目标对象；仍需用户确认其含义。游戏进度、动态对象和数组索引语义变化可能导致失效或指向不同用途，务必核对。新搜索零结果或仅临时字段时保留原有效记录。
- 记录目录：`Apps/J2ME-Value-Editor/cheat-tables/<JAR的SHA256>.j2ct`。这是可读的 UTF-8 候选路径表，不是 Cheat Engine 的 CT 格式，更不是即时存档；不存 JVM 快照。
- 保留 v0.4.1 游戏名称、图标、`Roms/JAVA` 路径、A 确认/B 右软键、颜色和退出游戏修复。

## 完整安装 / 覆盖升级

从 [v0.5.1 Release](https://github.com/HumPhryone/BRICK-PRO-J2ME/releases/tag/v0.5.1) 下载完整安装包。无论新装还是升级，均在退出游戏后备份 TF 卡上的存档和自定义配置，将完整包直接解压到 TF 卡根目录，合并 Apps、Emus、Roms 并允许同名程序文件覆盖。游戏 JAR 仍放 `Roms/JAVA`。安全弹出后重启并刷新游戏列表。依赖原厂系统自带 RetroArch；包内包含 ARM64 Java 8、核心和字体，不需要预装 0.4.1 或 JukaHub。不要把源码包解压到 TF 卡。详见 [安装说明](tf-overlay/Apps/J2ME-Value-Editor/INSTALL.zh-CN.md)。

启动 JAVA 游戏，L2+R2 打开修改器。若读取记录为 0，请进入对应角色/战斗场景再读取。旧版没有生成记录，第一次升级需要重新搜索。

## 构建

Python 3.8+，建议 JDK 17+（目标 Java 8）。在本目录运行：

```sh
python build.py --jdk /path/to/jdk-17 --release-zip /path/to/BRICK-PRO-J2ME-v0.4.1.zip
# 或使用 Java 8 + Eclipse ECJ 3.26（此次实测编译方式）
python build.py --ecj /path/to/ecj.jar --java /path/to/java --release-zip /path/to/BRICK-PRO-J2ME-v0.4.1.zip
```

构建脚本从 `reference/v0.4.1-release.jar`（SHA256 43473da8d19d60bed047e49a2f86cf990c391e87f66a44dfa5fa910cbb6327a3）重新编译六个直接修改的 Java 源文件，保留原版所有其余 Java class、资源和字节码补丁。生成 `build/freej2me_plus-lr.jar` 和 `build/BRICK-PRO-J2ME-v0.5.1-FULL.zip`。从 [v0.4.1 Release](https://github.com/HumPhryone/BRICK-PRO-J2ME/releases/tag/v0.4.1) 下载原完整包作为构建输入，脚本验证其 SHA-256 后复用 ARM64 核心、JRE 和原始字体。所有后续版本仅发布完整安装包与完整源码包，详见 [发布规范](RELEASING.md)。

## 测试范围

- Windows Java 8 / ECJ 3.26：全部 11 档菜单选择、虚拟时钟与休眠比例、暂停和恢复、默认倍速复位；
- 使用原创测试 MIDlet，分别启动多个 JVM：静态字段、嵌套对象字段、整数数组元素的实际重新定位，不自动写入旧值，确认写入与失效对象拒绝写入，不同 JAR 哈希隔离，尚未初始化时可重试；
- 回归 v0.4.1 的颜色、按键映射、MIDlet 退出、游戏列表退出。已经渲染检查中文界面，并测试真实 Java 帧协议及 L2+R2/B 切换时 240×320 → 480×360 → 240×320 的头部尺寸和像素数。
- 未在 BRICK PRO 实机验证原生分辨率切换、ARM Linux Java8 字体渲染或真实游戏倍率/字段语义，不能保证所有游戏的实际倍速和恢复情况。

上游 FreeJ2ME-Plus GPL-3.0-or-later。历史 ARM64 核心未重编译。保留原项目许可证与历史补丁，Noto Sans SC 单独适用 SIL OFL 1.1。


