# Debug 0.7 面部调试与手部触碰

2026-12-15，Orange Pi 5B，Android 12。0.7.0 的 versionCode 为 8，0.7.1 为 9。沿用 ROM Motion 0.1.0 的主玩家跟踪和五种身体动作。面部解析、两种嘴部事件和四个数值只在 Debug 运行。SDK 的 `headTurn` 与 `eyeTiltDegrees` 仍是原有的骨骼参考值。

## 使用

1. 先全身入镜，自然站立至绿色 P1 完成站立校准。切到「面部」，保持正常光照，露出双眼和嘴。面部识别默认开启，离开此页仍然运行。
2. 正面闭嘴保持片刻，等状态显示「闭嘴」，可点「设为零点」。操作会把当时的头姿和闭嘴间距作为参考。如需重设可再点一次。关闭面部识别、主玩家暂停跟踪或重新选人后恢复默认零点。
3. 闭嘴、张嘴、保持、再闭嘴。观察开合条和最近事件。在「玩家跟踪 → 筛选动作」可分别关闭张嘴或闭嘴的打印。总开关「打印动作事件」控制界面记录和 `RomEvent` 日志，不影响连续读数。查看新事件用 `adb -d logcat -T 1 -s RomEvent`。
4. 缓慢转头、抬头低头、左右歪头，然后回正。左右均以玩家自身为准，水平镜像不会改变正负号。无法确认人脸时读数显示「—」，避免把缺失误当成闭嘴或回正。

| 输出 | 解释 |
| --- | --- |
| `mouthOpenness` | 0～1。内唇间距沿脸部纵轴投影后除以两外眼角的三维间距，平滑后减去闭嘴基线（默认 0.015），再除以 0.30，超出范围截断。1 表示已达设定量程上限。 |
| `MOUTH_OPEN` | 上一稳定状态为闭嘴，开合度连续 ≥0.45 至少 100 ms，触发一次。 |
| `MOUTH_CLOSE` | 上一稳定状态为张嘴，开合度连续 ≤0.20 至少 120 ms，触发一次。 |
| `headYaw` | 向左转为正，向右转为负，单位为度。 |
| `headPitch` | 抬头为正，低头为负，单位为度。 |
| `headRoll` | 向左肩歪头为正，向右肩歪头为负，单位为度。 |

首次稳定时仅确定初始状态。阈值之间维持原状态，清空待触发计时。人脸丢失、两次有效样本间隔超过 250 ms、跟踪中断或玩家切换都会重新确认状态。事件只属于 `READY` 的主玩家。日志中的时间取自板端单调时钟的预览采样时刻。

## 抬头与触碰修正

0.7.0 真人反馈有两项。抬头较早出现「未确认人脸，请正对镜头」，说明当帧已通过双眼定位，人脸存在分数、中心位置、网格几何中的至少一项没有通过。触碰时手指已进入 A、B，手腕在圈外，原有规则没有命中。

**0.7.1 抬头**　保留原人脸分数和几何检查。首次未确认人脸时，将取景框边长放大 20%，中心下移原边长的 9%，在同一帧重试。双眼定位不可用时可用有效鼻尖与耳距选框。

若仍失败，[PitchAssist](../app/java/PitchAssist.java) 在鼻尖、双耳均可靠且接近正面时，用鼻尖相对双耳连线的垂直高度估算抬头角。以耳距的 0.7 倍作为近似旋转半径，并用近期面部读数修正偏差。辅助角度限 10°～70°，距离有效参考最多 2 秒，这个范围仅用于过滤。界面显示「俯仰辅助」与「≈」，其他轴和开合度清空，嘴部事件暂停。缺点、侧转明显或超时则停止辅助。真人需复测进入辅助的角度、角度跳变、回正和误触。

**0.7.1 触碰**　[HandContact](../app/java/HandContact.java) 沿肘到腕方向从腕点延长前臂投影长度的 55%，上限为站立躯干长度的 28%。以躯干长度的 7.5% 为半径画出浅绿色圆头线段。它代表估计的手部范围，不能区分握拳、伸指和折腕。肘点缺失时只保留腕部圆，腕点缺失时清空轨迹。

每只手、每个目标独立计数。区域与圆靶相交，或相邻帧间隔小于 100 ms 且腕端或指端扫过圆靶时，触发一次。整个区域离开目标 1.3 倍半径后重新允许命中。手腕随后进入同一圆靶不会重复计数。SDK 目标列表保持为空，由 Debug 自行发出触碰事件。真人复测时先伸指靠近，再让手腕进入，离开后快速划过，最后检查仅靠近、握拳和弯腕时是否误触。

**0.7.1 验证**　主机合成测试覆盖两种画幅下的手部方向、扫过、重复命中抑制、掉点、换人、俯仰参考和失效条件。板端 FaceCheck 在固定样图上模拟首次裁剪偏离人脸，换框重试成功。ControlsCheck 使用合成双臂，720p 对应的模型坐标中，腕点距圆心约 43 像素，圆靶半径 27 像素，左手触碰 A 和右手触碰 B 均收到事件。PoseCheck、控件和重连回归通过。上述测试未测量真人抬头范围和实际手指位置。

## 0.7.0 实现范围

- [FaceStream](../app/java/FaceStream.java) 读取未叠加 UI 的 TextureView，按相机朝向和倒装配置转正。每次采样间隔至少 80 ms，主线程复制预览，工作线程裁剪并运行模型。至多一帧在途，超过 150 ms 的结果和过期会话结果丢弃。面板耗时从复制前到结果回到 UI 线程。预览与骨骼来自不同输出，快速运动时可能不同步。仅使用内存缓冲。
- [FaceEngine](../app/java/FaceEngine.java) 用主玩家双眼定出正方形区域，边长为眼距的 5 倍。两眼骨骼分数均须 ≥0.5，640 宽模型坐标下眼距至少 6 像素。使用 [MediaPipe Face Landmark CPU 管线](https://github.com/google-ai-edge/mediapipe/blob/master/mediapipe/modules/face_landmark/face_landmark_cpu.pbtxt) 的输入输出约定，192×192 RGB 归一化到 0～1，输出 468 个三维点。人脸存在分数经 sigmoid 后低于 0.75、眼角中点偏离预期位置或几何异常时停止输出。分数描述裁剪区的人脸信号强弱，无法衡量角度误差。
- [FaceSignals](../app/java/FaceSignals.java) 用外眼角 33、263 和额头 10、下巴 152 构造正交坐标轴，估算三轴角度。内唇点为 13 和 14。时间平滑常数 60 ms。单目相对深度、面部比例、下巴运动、遮挡和分辨率都会影响估算。未做相机内参或真人角度标定。
- [prepare-face.sh](../prepare-face.sh) 固定校验 [模型](https://storage.googleapis.com/mediapipe-assets/face_landmark.tflite)、[TensorFlow Lite](https://repo.maven.apache.org/maven2/org/tensorflow/tensorflow-lite/2.14.0/) 和 [Java API](https://repo.maven.apache.org/maven2/org/tensorflow/tensorflow-lite-api/2.14.0/)。仅 Debug APK 打包模型、Java 类、arm64 运行库及其许可文件。对外分发前需单独核对模型和运行库授权。

## 板端与主机验证

```sh
./tests/run.sh
./build.sh
./tests/device/build.sh
adb -d install -r build/rom-live-debug.apk
adb -d install -t build/pose-check.apk
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.FaceCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.PoseCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.ControlsCheck
adb -d uninstall dev.romlive.debug.posecheck
adb -d shell am start -W -n dev.romlive.debug/.MainActivity
```

| 记录 | 结果与适用范围 |
| --- | --- |
| 主机合成 | 三轴正负方向、开合归一化、校零、双阈值、持续时间、保持不重复、掉点、超时、换人均通过。原有 C++ 和 Java 回归通过。 |
| FaceCheck | 固定 bus.jpg 的 3 个人框中有 2 个得到有效面部结果。空白帧被拒绝。固定裁剪重复 50/50 次，平均 7.3 ms，含裁剪和推理，未计实时预览读取与显示。暂停模式模拟 16:9 预览通过。 |
| 旋转一致性 | 90°、180°、270° 变换后，裁剪中心和右侧中点的几何偏差均小于 0.001 像素。首测旋转后 yaw 最大变化约 0.55°，超过初设 0.2°。独立检查几何后，模型回归采用三轴各差 ≤2°、唇距比差 ≤0.01，复测通过。这里比较同一张图的输出一致性，真人精度待测。 |
| PoseCheck / ControlsCheck | 骨骼样图回放 300 帧、四档分辨率、相机启停、镜像、重连、自检、面部开关和七种合成事件显示通过。720p 实拍对照中 YUV 到原始 TextureView 顺时针 90°、未镜像，相关系数 0.986。 |
| SDK | 使用原 0.1.0 AAR，构建前后 SHA-256 均为 `18c2489e0202c104cecf52fb53964e546a32bd5069b77e56d51f17a4aa5d23fa`。 |

**真人待验**　建议在实际全身站位做 10 次完整开合，每次张嘴保持 1 秒，再闭嘴保持 1 秒。记录两个事件分别收到几次，保持期间有无重复。以自然说话、微笑、遮嘴、转头和旁人入镜作对照，记录误触和不可用时长。分开检查三轴方向、回正偏差、张嘴时俯仰漂移和镜像一致性。全身远景、暗光和大角度侧脸可能造成读数缺失。
