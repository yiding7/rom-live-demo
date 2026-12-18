# ROM Live 仓库工作指南

本指南适用于整个仓库。默认用中文与用户沟通，代码中的公开类型及事件名保留英文。

## 开始工作

1. 先看 [README 版本表](README.md#版本与完成情况) 和 `git status --short --branch`，确认当前基线和已有改动。用户要求先提交再开发时，先核对并完成指定提交，再开始新工作。
2. 按任务查阅 [实机环境](docs/environment.md)、[实时骨骼](docs/pose-v05.md)、[玩家跟踪](docs/pose-v06.md) 或 [SDK 接入与验证](sdk/README.md)。[实施计划](docs/pose-plan.md) 中有候选动作和验收目标，实际进度以版本表和对应测试记录为准。
3. 当前板端联调组合为 Launcher 0.3.0、Debug 0.9.1 和 SDK 0.3.0。用户希望游戏通过固定版本 SDK 接入。游戏任务优先使用公开接口，避免为单个关卡改动模型、跟踪和动作阈值。若确实缺少能力，指出缺口并将 SDK 改动和游戏改动分开验证。

## 代码边界

| 任务 | 入口与约定 |
| --- | --- |
| XEO 游戏演示 | 见 [XEO 指南](docs/xeo.md)。Launcher 在 `launcher/`，游戏在 `games/`，通用启动、输入、渲染与物理在 `shared/`。保留板端原桌面，默认关闭 Desktop 别名 |
| 游戏接入 | 从 [PlayerInput.java](sdk/example/PlayerInput.java) 开始。公开入口是 `dev.romlive.motion.MotionCamera` 和 `Motion`。通过回调消费状态、帧和事件，游戏自行负责场景、计分和音效 |
| 调试界面 | `app/java/MainActivity.java`、`PoseOverlay.java`、`PoseActivity.java`。保留「玩家跟踪」与「采集设置」的分工，界面筛选和日志显示放在调试层 |
| 调试端面部识别 | 见 [v0.7 说明](docs/face-v07.md)。SDK 0.2.0 已包含面部信号和可选手部区域。游戏使用公开接口，Debug 通过同一 AAR 绘制和验证 |
| SDK 与动作 | `sdk/java/CameraInput.java` 负责无预览采集，`MotionProcessor.java` 负责动作判定。新事件同步检查 `Motion.Action`、调试页筛选顺序和名称、回调与测试 |
| 采集与跟踪 | `app/java/Capture.java`、`LivePose.java`、`PlayerTracker.java`、`PoseMap.java`、`PoseEngine.java` 等也由 `sdk/build.sh` 打进 AAR。改动前检查对两条采集路径的影响 |
| 原生推理 | `app/cpp/pose_yuv.h`、`pose_jni.cpp`、`pose_decode.h`。改包名或原生方法时同步检查 JNI 导出名、`sdk/proguard.txt` 和打包脚本 |

## 运行约定

- 目标为 Orange Pi 5B / RK3588S、Android 12、arm64-v8a，USB 摄像头直接接板。开发机负责编译和 USB ADB。默认 1280×720 采集、1920×1080 横屏显示。通过 Camera2 选择外接相机，设备节点号可能变化。
- 预览抵消 HAL 上报的 90°。当前安装方向在预览和模型输入各补偿一次 180°。SDK 坐标以转正、未镜像的有效画面左上角为原点，去掉补边后按宽高归一化。镜像仅影响显示，左右按玩家自身定义。圆形触碰目标半径按画面高度归一化。
- Camera2 回调及时关闭 Image，异步推理只用自有缓冲，忙时只保留最新待处理帧。动作持续时间用单调时钟，避免混算相机 UNKNOWN 时基。主线程管理 SDK 生命周期，暂停释放相机，避免游戏与调试台同时占用。
- 只让 READY 主玩家触发动作。遮挡、缺点和切换玩家时避免跨空帧连线或重复计分。不可用的头向和关节坐标用 NaN 表示。区分检测人数、主玩家身份与关节有效率。
- 现场画面留在板端内存。默认只记录数值和事件，图像回归使用内置样图或合成数据。检查界面布局时可按 README 以暂停模式启动，确认相机释放后再截图。

## 构建与验证

从仓库根目录执行。使用 Android Studio JBR、Android SDK、NDK 和 CMake，具体版本见 [README](README.md#构建和安装)。本仓库用 Bash 脚本构建。按改动范围选择验证方式，纯文档工作检查链接、表格和 `git diff --check` 即可。

```sh
./tests/run.sh          # 主机 C++ 和 Java 回归
./sdk/build.sh          # 只生成 SDK AAR
./build.sh              # 复用已有 AAR，缺失时构建。共享源码改动需先运行上一行
./shared/build.sh       # XEO 24 个常规 APK。运动游戏校验 sdk/rom-motion-0.3.0.sha256
./shared/build.sh all --tracked  # 八个本地头像版，原签名 APK 保持不变
./shared/build.sh all --board    # 9 款独立板端版
adb devices -l
./check-board.sh        # 只读检查，连接多台设备时传入目标 USB 序列号
```

需要上板时，以下命令假定只有一台 USB 设备。多台时将 `-d` 换为 `-s 序列号`。设备 offline 时先按 [USB 排查说明](docs/environment.md#usb-连接排查) 处理。板端不可用时继续可执行的主机验证，明确标注未验证部分。

```sh
adb -d install -r build/rom-live-debug.apk
adb -d shell am start -W -n dev.romlive.debug/.MainActivity
adb -d logcat -d -s RomLive RomPlayer RomEvent RomPose
```

需要仪器测试时，先确认主应用已获相机权限。用 `./tests/device/build.sh` 和 `adb -d install --no-incremental -t build/pose-check.apk` 准备同签名测试包，再按 [SDK 验证](sdk/README.md#验证) 运行。测试会中断前台采集。核对 `summary=PASS`，结束后移除本次安装的临时包 `dev.romlive.debug.posecheck`，恢复测试前的主应用状态。

- `RomLive` 看帧率与耗时，`RomPlayer` 看跟踪状态，`RomEvent` 看动作，`RomPose` 看静态自检。连续采集记录可用 `python3 tests/live_report.py build/live.log` 汇总。不要将含无人帧的推理 FPS 当作有效骨骼 FPS，或把绘制前 P95 当作端到端延迟。
- 合成关节、样图、板端实拍和真人反馈分别记录。控件测试也会打印合成事件。真人动作验收需记录正反例、漏判、误触和重复触发。

## 交付

- **每次更新都要在 [README.md 的「版本与完成情况」](README.md#版本与完成情况) 表格中登记。** 写明日期、实际使用的 Launcher、Debug、SDK 及涉及模块的版本、更新内容、已验证和待验证范围。未改版本号时沿用现有号码并标明同版本更新。保留历史记录，提交前核对本次变更与表格一致。

- 版本变更同步检查 `app/AndroidManifest.xml`、两个 Activity 的版本文字、构建脚本中的 AAR 文件名、README 版本表及 SDK 接入文档。Launcher、Debug 和 SDK 分别编号。查询或对齐版本时，在 README 中列出实际使用的组合，保留历史验证范围。仅在明确要求改号时调整对应模块的版本。
- 首次构建由 `prepare-pose.sh` 和 `prepare-face.sh` 校验依赖哈希。保留本地调试签名，避免提交 `build/`、`.local/`、密钥、模型缓存和现场日志。对外分发前核实 [模型与运行库授权](docs/pose-v04.md)。
- 收尾核对工作区和提交范围，说明实际运行的测试、未验证项及产物位置。按用户要求提交，未获指示时不推送远端。
