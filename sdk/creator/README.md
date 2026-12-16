# XEO Creator Kit 0.2.0

用中文描述玩法，让 AI 制作、测试并打包一款体感游戏。Windows x64 和 macOS 共用 **`creator-kit-0.2.0.zip`**，已包含 ROM Motion SDK 0.3.0、制作工具和 Star Scoop 示例。电脑负责制作，游戏运行在接有 USB 摄像头的 Orange Pi 5B（Android 12）。生成 APK 无需连接游戏机。

## 打开项目

1. 从项目负责人或 [GitHub Releases](https://github.com/yiding7/rom-live-demo/releases) 获取创作包，完整解压到可写的新目录。Windows 建议使用短路径，如 `C:\XEO`。已有 Android 工程只需接入动作能力时，可单独下载 `sdk-0.3.0.zip`。
2. 用 Codex 或团队允许的 AI 编程助手打开整个 `XEO-Creator-Kit-0.2.0` 文件夹。根目录应有 `AGENTS.md`、`games`、`tools` 和 `VERSION.txt`。这个文件记录创作包版本、SDK 版本和 AAR 的 SHA-256。
3. 允许助手在项目内修改文件和执行命令。可以先试试这段话。

> 帮我做一个接星星的体感游戏。玩家举手加入，左右移动控制篮子。每接到一颗星星得 1 分，60 秒后显示总分。请做好封面，测试计分，再给我经过校验的 APK 和单款游戏源码包。

首次使用可能需要联网准备工具。请本人阅读并决定是否同意 [Android SDK 许可](https://developer.android.com/studio/terms)。工具放在项目的 `.local/toolchain` 中。Windows 需要 PowerShell 和 curl.exe，无需 WSL。

## 验证示例（可选）

在创作包根目录执行。先检查环境，缺少工具时再运行准备命令。遇到 `ANDROID_LICENSE_REQUIRED` 时，仅在本人同意后给准备命令追加 `--android-license-agreed`。

| 操作 | Windows PowerShell | macOS 终端 |
| --- | --- | --- |
| 检查环境 | `.\tools\xeo.cmd check` | `bash tools/xeo.sh check` |
| 准备工具 | `.\tools\xeo.cmd prepare` | `bash tools/xeo.sh prepare` |
| 测试计分 | `.\tools\xeo.cmd test` | `bash tools/xeo.sh test` |
| 打包示例 | `.\tools\xeo.cmd deliver star-scoop` | `bash tools/xeo.sh deliver star-scoop` |

## 保存和更新作品

示例生成 `build/xeo-star-scoop.apk` 和 `build/star-scoop-source.zip`。前者用于安装，后者用于备份这一款游戏的源码。默认显示上半身小窗，进入游戏前仍需全身入镜。按 Menu 或点首页的 View，可切换 Upper body、Head 和 Icon。打包通过后仍需在板上验证动作和画面。

保留原工程和 `.local` 下的签名，后续覆盖安装需要同一把密钥。升级创作包时，先解压到新目录，再迁移游戏代码、封面、目录条目和本地签名。只向获授权的同事交付需要的文件，切勿分享整个工程或密钥。

[动作接口](sdk/README.md)和[游戏接入指南](sdk/game-guide.md)介绍如何在寻找玩家时显示镜像取景、就绪后切换上半身小窗，及如何接入短时遮挡恢复。Star Scoop 和新游戏模板会暂停计时和计分，原玩家在 800 毫秒前恢复无需重新举手。一次只跟踪一位主玩家，头像仅在板端内存中使用。创作包仅供获授权人员内部试用。
