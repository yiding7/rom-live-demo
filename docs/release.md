# XEO v0.3.0-RC3 · 2026-12-18

适用 Orange Pi 5B、Android 12、arm64-v8a、当前正立 USB 摄像头。本地构建的 APK 使用调试签名，17 款创作者原包保留原始签名。

## 本次更新

- **XEO Eye 统一授权**。Launcher 管理小屏 USB 连接，22 款同签名游戏通过大厅服务发送状态。Half Duel 保持独立实现。若 Android 在重启或重新插入后询问 USB 访问权限，请在大厅确认。游戏仍需各自的相机权限。
- **Radio Fit LIVE 0.6.0**。Easy 前屈动作遇到短暂遮挡时保留校准和节拍。同一玩家在中断不足 800 毫秒时恢复，恢复首帧不计分。达到 800 毫秒或更换玩家后需确认。
- **板端验证**。在已有大厅 USB 授权的 Orange Pi 上，23 款游戏均能启动并返回，未出现新的权限弹窗。22 款游戏有小屏开场回包。Radio Fit 前屈使用合成关节验证。真人整曲、双人长局、重启后首次授权和热插拔待验。

## 安装

建议下载 `XEO-v0.3.0-RC3.zip` 和同名 `.sha256` 文件。使用已配置 ADB 的 Mac，在下载目录执行以下命令。使用分包时，请将所有分包和散件放在同一目录，展开 games.zip、board.zip、extras.zip，保留原 ZIP，再执行安装脚本。

```sh
shasum -a 256 -c XEO-v0.3.0-RC3.zip.sha256
unzip XEO-v0.3.0-RC3.zip
cd v0.3.0-RC3
bash install.sh --check
```

**升级时请同时安装 Launcher 和首选游戏**。应用版本号与上一候选相同，只更新大厅会留下旧游戏独立申请小屏权限的行为。先退出游戏，再连接板子。

- 运行 `bash install.sh --check` 可离线检查全部 SHA-256，无须连接设备。
- 运行 `bash install.sh` 安装大厅和 23 款首选游戏。连接多台设备时运行 `bash install.sh 序列号`。安装顺序见 `board-install.txt`。
- 脚本保留应用数据和默认桌面。不会卸载原作、授予额外权限、安装 Debug 或刷写小屏。第一次开相机时按屏幕指引授权。若设备提示签名不匹配，请先核对旧包来源和数据备份。

## 交付内容

| 文件或目录 | 版本与说明 |
| --- | --- |
| xeo-launcher-0.3.0.apk | 收录 23 款游戏，并统一管理 XEO Eye 的 USB 访问 |
| games/ | 23 款常规 APK，含 6 款直接构建的 0.3.0 游戏和 17 款原签名作品。另含 8 款 LIVE，其中 Radio Fit 0.6.0、Juggle Pop! 0.9.0，其余 0.3.0 |
| board/ | 9 款板端版。Super Me Ink 0.3.1 加入体感菜单、排名和分层返回，另 8 款为 0.3.0 |
| extras/ | ROM Live Debug 0.9.1，修正相机安装方向默认值，仅用于内部诊断 |
| creator-kit-0.3.0.zip | Windows x64 和 Mac 创作包，含新版小屏通信、校准取景和站位提示 |
| sdk-0.3.0.zip | ROM Motion SDK 0.3.0，AAR 摘要前缀 `39911951`，校准预览最高 1280×720，模型输入不变 |
| xeo-eye-0.1.0-merged.bin | XEO Eye 0.1.0 LIVE CUBE，与 RC5 相同。已用该固件的设备无需重刷 |
| xeo-source-v0.3.0-RC3.zip | 本次仓库源码快照。恢复构建时按源码 README 补回原签名 APK、固定 SDK 和本地构建依赖 |

`games.zip`、`board.zip`、`extras.zip` 与同名目录内容相同，供分开取用。完整包已展开这些目录，无需重复安装。游戏原版与适配版为独立包名，默认仅安装首选版本。署名、授权说明、开发与验证方法详见源码中的 README 和 docs/xeo.md。请在确认模型、素材和第三方作品的分发权限后再对外提供。
