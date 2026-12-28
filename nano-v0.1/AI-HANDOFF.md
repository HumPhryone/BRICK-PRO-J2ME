# BRICK-PRO-NANO-J2ME v0.1.1 — AI 开发交接

## 版本与边界

- 本项目是 TrimUI BRICK PRO 原厂系统的独立测试入口 `Emus/JAVA_NANO`，与原有 FreeJ2ME 入口 `Emus/JAVA` 分开。
- 上游 nano_j2me v0.6.4，commit ae0ee8f69cdcb9cdb1fb5ea8e9ebc9a55aea31af，MIT。使用 Zig 0.15.2 / aarch64-linux-gnu.2.17。
- 本版本 ARM64 编译、菜单导航 host smoke test、ZIP 完整性验证通过；没有真机全面测试。非 1x 暂时静音，旧 FreeJ2ME RMS 和搜索表不自动迁移。
- 请保持 ROM 路径 `Roms/JAVA`、独立保存目录 `Apps/BRICK-PRO-NANO-J2ME/games/<JAR SHA-256>/` 和旧版本隔离；不要将游戏 ROM 加入仓库。

## 要修改的文件

| 路径（仓库相对路径） | 功能 |
|---|---|
| `nano-v0.1/adapter/brick_menu.inc` | L2+R2 菜单、存读档、倍速、搜索/筛选/修改、历史记录 |
| `nano-v0.1/adapter/brick_font.h` | 中文 UI 字形 |
| `nano-v0.1/adapter/generate_font.py` | 通过 Noto Sans SC 生成字形（保留 OFL 许可证） |
| `nano-v0.1/adapter/patch_upstream.py` | 把适配代码接入 libretro 核心、时钟、VM 安全请求、存档隔离 |
| `nano-v0.1/adapter/test_menu.c` | 菜单按键与页面导航测试 |
| `nano-v0.1/tf-overlay/Emus/JAVA_NANO/launch.sh` | 原厂入口、ROM hash、独立配置与启动日志 |
| `nano-v0.1/build_package.py` | 完整安装包、仅覆盖核心与启动脚本的更新包 |
| `.github/workflows/nano-v01-build.yml` | ARM64 构建、测试与打包 |

Release 的 source.zip 同时附带已经应用补丁的 `upstream-patched/` 核心源码。可直接查看 `upstream-patched/src/port/libretro/nj_port_libretro.c`、`brick_menu.inc` 和虚拟机源码。它是方便阅读及修改的快照；正式修改应同步回适配文件与 patch，以保持 CI 构建可复现。

## 从仓库复现构建（Linux）

```sh
git clone --depth 1 --branch v0.6.4 https://github.com/lucinhu/nano_j2me.git upstream
git -C upstream rev-parse HEAD
python3 nano-v0.1/adapter/patch_upstream.py upstream
gcc -std=c99 -I upstream/src/port/libretro nano-v0.1/adapter/test_menu.c -o /tmp/br-menu-test
/tmp/br-menu-test
(cd upstream && NJ_ZIG_GLIBC=2.17 bash tools/build_libretro_cores.sh linux-aarch64 --jobs 4)
python3 nano-v0.1/build_package.py upstream
```

使用 Zig 0.15.2、CMake、Python 3 和 GCC；构建输出经 ELF64 AArch64 / GLIBC 2.17 校验。
完整源码包中的 `upstream-patched/` 已打过补丁，不要再次运行 patch_upstream.py。
