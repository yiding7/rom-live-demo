# ROM Live · 体感调试台

面向 Orange Pi 5B 的 Android 体感游戏原型。USB 摄像头直接接板，开发机只负责构建和 USB ADB。v0.6.1 在主玩家跟踪和站立校准上增加五种动作事件，提供 ROM Motion Android SDK 内部验证版。

- [SDK 接入、事件阈值、头向和嘴部能力](sdk/README.md)
- [v0.6 玩家跟踪、校准和回归记录](docs/pose-v06.md)
- [v0.5 实时骨骼、板端复测与性能数据](docs/pose-v05.md)
- [板端环境、摄像头能力和实测记录](docs/environment.md)
- [v0.4 自检复测、模型来源与性能数据](docs/pose-v04.md)
- [人物捕捉、骨骼识别和体感交互实施计划](docs/pose-plan.md)
- [Camera2 会话和 YUV 处理](app/java/Capture.java)
- [调试界面和指标](app/java/MainActivity.java)
- [原生亮度采样](app/cpp/probe.cpp)

## 在板上使用

从应用列表打开 **ROM Live Debug**。点右上角「骨骼自检」即可对固定样图进行 30 次预热和 300 次测试。支持隐藏骨架、重新自检和返回相机。自检页不使用摄像头。

首次使用相机时允许相机权限。默认选择第一台外接 Camera2 设备，720p、自动曝光。按已确定的安装方向，抵消相机旋转、倒装补偿、水平镜像和 YUV 分析默认开启，构图辅助线默认关闭。开关滑块在右、底色绿色表示已打开，在左、底色灰色表示已关闭。推荐以 1920×1080 横屏使用，鼠标点击或方向键加确认键均可控制。

在「玩家跟踪」页正对镜头站到画面中央，让头和双脚同时入镜。黄色代表候选人，绿色 P1 代表锁定的主玩家，蓝色为其他人。保持站立到面板显示「已锁定」。多人靠得太近时请先分开。相机选项在「采集设置」页。

| 操作 | 行为 |
| --- | --- |
| 骨骼平滑 | 默认开。平滑主玩家的显示坐标，关闭可对照原始点 |
| 仅显示主玩家 | 默认关。打开后隐藏候选人和旁人，仍分析全部人框 |
| 打印动作事件 | 默认开。校准后显示动作和触碰目标，事件写入最近三条记录和 Logcat。关掉后跟踪状态仍更新 |
| 筛选动作 | 勾选举手、挥手触碰、下蹲、左移及右移。取消触碰将隐藏 A、B 圆靶 |
| 重新选人并校准 | 清除当前身份、滤波和站立基线，无需重启相机 |
| 输入分辨率 | 360p、720p、1080p、1200p。切换时重建会话，需等待数秒 |
| 自动曝光目标 | 自动沿用预览模板。15–30 和 30–60 是向 HAL 请求的 AE 范围，无法保证输出限速。按板端声明，1080p 和 1200p 禁用 30–60 |
| 实时骨骼 | 默认开。显示每个人的检测框、分数、有效关节与连线。无人时显示「等待入镜」 |
| 关节分数 | 默认关。开启后在有效关节旁显示置信度百分比 |
| YUV 亮度分析 | 独立控制亮度采样。与实时骨骼同时关闭时只保留预览 |
| 抵消相机旋转 | 在预览层抵消本板 HAL 上报的 90°，保留横向比例 |
| 倒装补偿 | 预览和推理输入同步旋转 180°。启用实时骨骼时，改变该项会重建会话 |
| 水平镜像和构图辅助线 | 镜像同步改变预览和骨架显示，保留模型原始左右语义。辅助线仅用于构图 |
| 暂停采集、继续采集 | 释放或重新打开摄像头。应用进入后台也会释放 |
| 重连相机 | 重建会话。断开再插入、其他应用释放相机或修改权限后可用 |

相机画面只在板端本地处理，不落盘、不联网。应用每秒向 logcat 的 `RomLive` 标签写入统计数值。选项保留在当前 Activity 内，冷启动恢复默认值。

### 检查预览和分析方向

打开 YUV 亮度分析，关闭实时骨骼和辅助线，在画面中放一个偏离中心、上下左右不对称的静止物体。启动或切换方向选项后执行下列命令。

```sh
adb -d logcat -d -s RomLive | grep 'YUV->preview' | tail -5
```

[Alignment.java](app/java/Alignment.java) 在板端内存中将预览中央 70% 的 32×32 采样与近邻 Y 帧比较，选择相关性最高的旋转与镜像组合。只记录结果。先顺时针旋转 `clockwise`，再按 `mirrorX` 决定是否水平镜像。相关系数大于 0.75 且超过第二名 0.10 才标为 `reliable=true`。两路不同步、快速移动、纯色背景、对称画面都可能导致误判。该检查只测两路相对方向，无法判断摄像头物理朝向。

## 构建和安装

首次构建由 [prepare-pose.sh](prepare-pose.sh) 使用 curl 从 GitHub 获取固定版本的 Android 运行库、头文件、模型、示例图及许可文件，逐个校验 SHA-256 后缓存在 `.local/pose/`。后续构建直接复用。此版本用于本地开发验证，对外分发前需核实各组件授权，详见 [v0.4 记录](docs/pose-v04.md)。

本机已经安装 Android Studio JBR 21、SDK Platform 36.1、Build Tools 37.0.0、Platform Tools、NDK 27.3.13750724 和 CMake 3.31.6（含 Ninja）。其他机器可在 Android Studio SDK Manager 中勾选 Show Package Details 后选这些版本。脚本默认使用 macOS 的 `~/Library/Android/sdk` 和 Android Studio 内置 JBR，可通过 `ANDROID_HOME`、`JAVA_HOME` 覆盖。另需 Bash、zip 及 PATH 中的 adb。

```sh
./build.sh
adb devices -l
# 以下命令要求恰好连接一台 USB 调试设备。多台设备时将 -d 换为 -s 序列号。
adb -d install -r build/rom-live-debug.apk
adb -d shell am start -W -n dev.romlive.debug/.MainActivity
adb -d logcat -s RomLive
```

构建直接使用系统 SDK 的 aapt2、javac、D8、zipalign、apksigner 和 NDK CMake。没有 Gradle 或 Maven 依赖。包名 `dev.romlive.debug`，只打包 arm64-v8a，minSdk 29、targetSdk 36。签名密钥首次构建生成于 `.local/debug.keystore`，仅供调试，保留它才能覆盖本机签名的已有安装。APK、密钥和构建缓存不纳入版本控制。

需要不打开相机就检查界面时，先关闭已有调试实例，再以暂停模式启动。

```sh
adb -d shell am force-stop dev.romlive.debug
adb -d shell am start -W -n dev.romlive.debug/.MainActivity --ez paused true
```

## 指标口径

| 界面 | 计算方式 |
| --- | --- |
| 预览 FPS | 每秒 TextureView 更新次数，受显示刷新和 UI 线程影响 |
| 推理 FPS、推理 ms | 每秒完成的推理数，包含无人帧。耗时为最近一次推理及解码时间 |
| 检测人数、主玩家关节 | 所有人框数、主玩家有效点数 / 17。有效点需在画面内且置信度 ≥0.5。没有可靠匹配时显示横线 |
| 预处理、绘制前 P95 | 最近一帧从回调到 RGB 就绪的时间，以及本次会话从回调到首次进入叠加层绘制的第 95 百分位耗时 |
| 分析 FPS | 每秒成功完成 JNI 采样的 Image 数。ImageReader 使用 acquireLatestImage，消费者跟不上时会跳过旧帧 |
| 帧间隔 | 最近两张分析图像的时间戳差值（毫秒），不能用来推断动作到显示的总延迟 |
| 平均亮度 | 在亮度平面横纵每隔 8 个像素抽样，计算 Y 字节的平均值 |
| 采样重复 | 相邻已分析帧的 Y 采样 FNV-1a 指纹相同比例。未比较色度或整幅图像，噪声和哈希碰撞会影响结果 |
| 底栏 | 系统可用 RAM、板端 SoC 温度、NPU 三核全系统负载和屏幕刷新率。温度及负载节点无法读取时省略 |

## 动作与 SDK 验证

确认玩家已锁定。举手后放下再举，横移后回中再移，下蹲后起身再蹲。挥手触碰按手腕穿过目标圆计算，目标短暂变绿。下列命令只查看启动命令之后的新动作。仪器测试也会打印合成动作，请与人工记录分开。

```sh
adb -d logcat -T 1 -s RomEvent
```

仅构建 SDK 使用 `./sdk/build.sh`，输出 `build/rom-motion-0.1.0.aar`。调试 APK 由 `./build.sh` 构建，依赖同一份 AAR。测试包按 [v0.5 复测说明](docs/pose-v05.md) 安装，测试项见 [SDK 验证](sdk/README.md#验证)。后续游戏样例只需依赖选定版本和[公开接口](sdk/example/PlayerInput.java)。
