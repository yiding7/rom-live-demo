# ROM Motion Android SDK 0.8.0

**版本对齐**　从本版起，Launcher、Debug 和 SDK 共同读取仓库根目录的 [VERSION](../VERSION)。SDK 0.8.0 与 0.2.0 的 AAR 逐字节一致，[SHA-256](rom-motion-0.8.0.sha256) 未变。新工程使用 0.8.0 文件名，已接入 0.2.0 的游戏无需调整接口或重新校准。

**从一句话开始做游戏**　请看[游戏设计、metadata 和 UI 尺寸](game-guide.md)，或在本仓库使用 [$xeo-motion](skills/xeo-motion/SKILL.md)。更换系统、主板、摄像头或 USB 口前请看[兼容性与复测步骤](compatibility.md)。

XEO 三款运动游戏共用 `build/rom-motion-0.8.0.aar`。使用 `./sdk/verify-game.sh` 核对本机联调文件哈希。SDK 源码修改后单独构建、验证和更新锁定文件。人脸模型和 TensorFlow Lite 已打包进 AAR，外部集成时避免重复打包。原 create 重载维持旧版五种动作及腕点触碰。

```java
Motion.Options options = new Motion.Options(false, true, true); // face, handArea, sports
MotionCamera camera = MotionCamera.create(context, true, options, listener);
```

- 面部开启时 `onFace` 返回当前主玩家开合度、三轴角度、人脸分数和 assisted 标志。相机分析线程从 YUV 拷贝当前玩家的面部区域，不需要预览。调用 `calibrateFace()` 闭嘴校零。无效值用 NaN 表示，最后的读数超过 250 ms 或离开 READY 就应清空。张嘴和闭嘴事件通过 `onAction` 发送。
- handArea 打开时，`setTargets` 使用 Debug 0.7.1 的手部区域和扫过轨迹。轨迹间隔 100 ms 断开。运动动作按需开启。JUMP 要求脚踝与髋同步上升并落地复位。BOWL_RELEASE 捕捉腕从髋附近向上挥出，SHOT_RELEASE 捕捉肩部附近持球、抬腕出手。只估计画面内运动，无法从单目角度还原真实球速与深度。
- 出手事件的 x、y 为未镜像画面内归一化腕点，direction 在 −1 到 1 之间，正值朝玩家右侧，strength 为 0～1。Frame.lateral 为相对站立基准的横向肩宽数，正值向玩家右侧。drop 为下蹲幅度，单位为躯干长度。
- 2026-12-15 验证了模拟动作、无预览两次启停（102、101 帧）、YUV 样图裁剪、300 帧回放、面部及控件回归。以下介绍当前接入方法和旧版重载的默认行为。真人运动精度尚待验收。

## 运行环境

内部验证版，目标 Orange Pi 5B、RK3588S、Android API 29+、arm64-v8a、外接 Camera2 摄像头。默认采集 1280×720，单主玩家。支持没有相机预览的游戏画面。SDK 自带 Java 代码、JNI、RKNN Runtime、模型和许可文件。[Android AAR 格式](https://developer.android.com/studio/projects/android-library)允许这些组件随应用交付。模型和运行库沿用 [v0.4 来源](../docs/pose-v04.md)，分发前仍需核实授权。

## 游戏如何接入

1. 在仓库根目录运行 `./sdk/build.sh`，将 `build/rom-motion-0.8.0.aar` 复制到游戏模块的 `libs/`，在该模块的 Gradle Kotlin DSL 中使用 `implementation(files("libs/rom-motion-0.8.0.aar"))`。游戏仓库只保留选定版本的依赖和校验值。不要同时打包其他版本的同名 RKNN 库或同名模型资源。
2. 参考[独立接入示例](example/PlayerInput.java)。前台 Activity 负责获取 CAMERA 运行时权限。主线程创建 `MotionCamera.create(context, true, listener)`，第二个参数对应本机 180° 倒装。授权后在前台启动 `start()`，暂停时 `stop()`，销毁时 `close()`。同一时刻只允许一个相机拥有者。调试应用和游戏切换前先暂停采集。
3. 订阅 `onTracking` 处理 SEARCH、CANDIDATE、CALIBRATING、READY 和 HOLD。只有 READY 可以驱动游戏输入，其他状态清空当前输入并暂停计分。`resetPlayer()` 可重新选人。ID 仅在当前实例中标识一次锁定，不能跨实例识别真人。
4. `onAction` 发出一次性事件。接收者只处理关卡逻辑、音效、动画和计分。不要匹配中文日志、颜色或检测框排名。需要连续控制时读 `onFrame`。所有回调在主线程上，耗时任务需移出回调。相机或推理失败时通过 `onError` 通知，排除原因后可重新启动。

游戏只需引用 `dev.romlive.motion` 下的 [MotionCamera](java/MotionCamera.java) 和 [Motion](java/Motion.java)。其余类为实现细节。调试台为展示原始预览、采集指标和调参，额外访问包内接口。两条路径共用同一份采集、模型、跟踪与动作处理代码。调试 APK 的构建脚本先产出 AAR，再从中读取 classes.jar、资产和原生库。SDK 修改后，另行发布新版本并运行回归，游戏主动升级版本后再验收。内部联调版本暂未承诺跨版本二进制兼容。

## 输入和动作

- `Frame` 为单个主玩家的平滑关节快照。[COCO 17 点顺序](https://docs.ultralytics.com/datasets/pose/coco/)中腕点为 9、10。调用 `x(i)`、`y(i)`、`score(i)`，无效点返回 NaN 坐标及零分数。时间 `timeNs` 取应用接收到 YUV 帧的单调时钟，与显示器真实出光时间不同。
- 原点在转正、未镜像的有效画面左上角，横纵坐标分别除以画面宽高。镜像时横坐标取 1−x。手侧和移动方向始终采用玩家自身左右。游戏需自行将画面映射到实际布局，等比适配时注意留边。
- `setTargets(...)` 设置圆形目标，参数依次为唯一 ID、中心 x、中心 y、半径占图像高度的比例。调试台默认 A 和 B 在 (0.68, 0.38) 和 (0.32, 0.38)，半径 0.075。更换目标会清除手腕轨迹。目标集合变化时再更新，避免每帧重复调用导致触碰无法触发。SDK 默认没有触碰目标。
- `Event` 携带 `action`、`playerId`、`hand`、`targetId`、`timeNs` 和 `confidence`。分数取相关关节分数的最小值，无法代表动作识别准确率。没有手侧时为 NONE，非触碰事件目标为空。

| 事件 | 触发规则 | 复位 |
| --- | --- | --- |
| HAND_RAISE | 腕高于同侧肩至少 0.25 个躯干长度，持续 250 ms | 放到肩线或以下，左右手独立 |
| HAND_TOUCH | 有效腕点两帧间隔小于 100 ms，轨迹线段进入已配置目标圆 | 先到 1.3 倍半径外，丢点后不跨空白连线 |
| SQUAT | 髋高下降至少 0.25 个躯干长度，双膝角均比基线平均值减小至少 25°，持续 120 ms | 髋高下降小于 0.12 个躯干长度 |
| MOVE_LEFT / MOVE_RIGHT | 髋横移至少 0.6 个肩宽，肩中心同向偏移至少 0.4 个肩宽，持续 100 ms | 髋和肩中心分别回到中线 0.25 和 0.35 个肩宽内 |

以上为第一轮阈值。只在主玩家 READY 时发出事件。短时中断清除轨迹和未完成计时，已触发动作需回到复位姿态。长期丢失或手动重置清除全部状态。正面拍摄下蹲时受二维膝角投影影响，需要现场调参。

## 头向与嘴部

`headTurn` 是鼻尖相对双眼中点在眼线上的偏移，按半眼距归一化并限幅到 [−1,1]，正值代表玩家自身左侧。调试台以 ±0.25 为参考分界。`eyeTiltDegrees` 是未镜像画面中眼线的倾斜角，顺时针为正。双眼无效、次序异常或模型眼距不足 8 像素时两者为 NaN，鼻点缺失时头向也为 NaN。两者仅供粗略控制试验，不能推断视线或精确三维头姿。

0.8.0 通过可选的人脸关键点模型补足 17 点骨骼缺少的唇部信息。`Options` 的第一项启用后，在 `onFace` 读取 `mouthOpenness`、`headYaw`、`headPitch`、`headRoll`。开闭判定使用双阈值和持续时间，首次确认状态、失去人脸均不发送闭嘴事件。见[面部信号说明](../docs/face-v07.md)。

## 验证

`./tests/run.sh` 运行主机合成动作测试。板端先按根目录说明安装调试 APK 和同签名测试包，再执行以下命令。运行测试会切换前台应用并暂时接管摄像头。

```sh
adb -d shell am instrument -w dev.romlive.debug.posecheck/demo.consumer.SdkCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.PoseCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.ControlsCheck
```

`SdkCheck` 只使用公开 SDK，验证无预览相机生命周期。`PoseCheck` 验证样图、NPU、跟踪和绘制。`ControlsCheck` 验证控件与相机，并在暂停采集时注入合成关节检查事件输出。以上测试无法替代真人动作正反例和游戏集成验收。

### 2026-12-15 板端记录（0.1.0 历史基线）

在 Orange Pi 5B、Android 12、USB Camera 0 上，最终包通过两次无预览启停，分别读取 100、101 个推理结果。样图回放 300 次，233 帧达到 READY。控件测试在暂停摄像头时注入合成关节，屏幕和 RomEvent 均收到五类事件，关闭打印后未记录测试右手举起。独立示例已只用 Android 平台库和 AAR 内的 classes.jar 编译，尚未用外部游戏项目做完整构建。

| 本次构建 | SHA-256 |
| --- | --- |
| rom-motion-0.1.0.aar | `18c2489e0202c104cecf52fb53964e546a32bd5069b77e56d51f17a4aa5d23fa` |
| rom-live-debug.apk 0.6.1 | `0360044360e517acd1456df00e4c77917307b0ea228f00920f3c6a0e87ab35e7` |

构建产物位于本机 build 目录。重新打包可能改变校验值，接入游戏时保留验收过的 AAR 副本。
