# XEO v0.3.0-RC2 · 2026-12-18

适用 Orange Pi 5B、Android 12、arm64-v8a、当前正立 USB 摄像头。此版本供内部联调，已使用本地调试签名。真人校准、双人长局、扬声器听感和小屏联动仍待复测。

## 安装

解压完整 ZIP，在含有本文件和 `install.sh` 的目录打开终端。使用已配置 ADB 的 Mac，先退出正在运行的游戏，再连接板子。

- 运行 `bash install.sh --check` 可离线检查全部 SHA-256，无须连接设备。
- 运行 `bash install.sh` 安装大厅和 23 款首选游戏。连接多台设备时运行 `bash install.sh 序列号`。安装顺序见 `board-install.txt`。
- 脚本保留应用数据和默认桌面。不会卸载原作、授予额外权限、安装 Debug 或刷写小屏。第一次开相机时按屏幕指引授权。若设备提示签名不匹配，请先核对旧包来源和数据备份。

## 交付内容

| 文件或目录 | 版本与说明 |
| --- | --- |
| xeo-launcher-0.3.0.apk | 收录 23 款游戏，优先启动当前方向的适配版，保留原创配乐和独立开关 |
| games/ | 23 款常规 APK，含 6 款直接构建的 0.3.0 游戏和 17 款原签名作品。另含 8 款 LIVE，其中 Radio Fit 0.6.0、Juggle Pop! 0.9.0，其余 0.3.0 |
| board/ | 9 款板端版。Super Me Ink 0.3.1 加入体感菜单、排名和分层返回，另 8 款为 0.3.0 |
| extras/ | ROM Live Debug 0.9.1，修正相机安装方向默认值，仅用于内部诊断 |
| creator-kit-0.3.0.zip | Windows x64 和 Mac 创作包，含新版外壳、校准取景和站位提示 |
| sdk-0.3.0.zip | ROM Motion SDK 0.3.0，AAR 摘要前缀 `39911951`，校准预览最高 1280×720，模型输入不变 |
| xeo-eye-0.1.0-merged.bin | XEO Eye 0.1.0 LIVE CUBE，与 RC5 相同。已用该固件的设备无需重刷 |
| xeo-source-v0.3.0-RC2.zip | 本次仓库源码快照。恢复构建时按源码 README 补回原签名 APK、固定 SDK 和本地构建依赖 |

`games.zip`、`board.zip`、`extras.zip` 与同名目录内容相同，供分开取用。完整包已展开这些目录，无需重复安装。游戏原版与适配版为独立包名，默认仅安装首选版本。署名、授权说明、开发与验证方法详见源码中的 README 和 docs/xeo.md。请在确认模型、素材和第三方作品的分发权限后再对外提供。
