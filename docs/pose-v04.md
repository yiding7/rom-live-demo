# v0.4 · RKNN 静态图自检

2026-12-14，Orange Pi 5B，Android 12 API 32，arm64-v8a。普通应用 dev.romlive.debug 0.4.0（versionCode 4）安装验证通过。测试入口在相机页右上角「骨骼自检」。自检期间释放相机，使用 APK 内置的 640×640 样图，支持隐藏骨架、复测和返回相机。

## 板端数据

| 测试 | 预热 | 计时样本 | 检出人数 | 有效点 | P50 | P95 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| APK 冷启动 | 30 | 300 / 300 通过 | 3 | 41 / 51 | 28.65 ms | 28.94 ms |
| 返回相机后再进入 | 30 | 300 / 300 通过 | 3 | 41 / 51 | 28.70 ms | 29.19 ms |

- 以 SystemClock.elapsedRealtimeNanos 计量一次 Java 调用到 JNI 返回，包含 RGB 输入提交、RKNN 执行、取回 FP32 输出、框解码、去重及关键点组装。不含加载模型、JPEG 解码、RGB 准备、输出校验、相机采集和绘制。P50 / P95 为排序后第 150 / 285 个值。该结果仅代表固定样图的推理链路。
- 两次测试完成后应用 PSS 分别为 65,860 KiB、71,618 KiB，仅为快照。首轮用系统节点按秒观察到 NPU Core0 稳定区间约 69–72%，另两核为 0%。该值是全系统瞬时负载。未做长时间温升或泄漏测试。
- 返回相机后 720p 预览约 60 FPS，轻量 YUV 采样约 120 FPS，预览方向为 180° 加镜像。再次进入自检页后 CameraService 无活动客户端。
- 本次安装的 APK SHA-256 为 `17612b8e038b9decc0623854192ec1099470cf78125c5246557f854039d497e5`，已与板端 base.apk 核对。重新打包时签名和时间戳可能不同。

## 模型与实现

1. [prepare-pose.sh](../prepare-pose.sh) 按 Git blob 和 SHA-256 固定二进制依赖，缓存于忽略目录。APK 携带 [Rockchip RKNN SDK v2.5.0](https://github.com/airockchip/rknn-toolkit2/tree/v2.5.0) 的 Android arm64 运行库。运行时查询到 API 2.5.0、驱动 0.8.8。系统预装 1.5.0 保持原样，未使用 root 或修改 ROM。
2. [混合精度权重来源](https://github.com/1781978327/rknn_yolov8_pose_Multithreading/blob/HEAD/model/yolov8_pose.rknn) 为社区预转换 YOLOv8 Pose 模型，文件 SHA-256 为 `99bcaeea4fb7a8b9a25d289d7a994ab990c3769912e631e130180904a7d11f13`。模型元数据标明 RK3588、转换版本 2.3.2。未独立确认上游具体模型尺寸变体，未从源 ONNX 重做 FP 对照。此处仅用作内部验证。模型仓库的许可不能代替对原始权重和商用分发授权的核验。另见 [Ultralytics 授权说明](https://www.ultralytics.com/license) 和 [RKNN SDK 许可](https://github.com/airockchip/rknn-toolkit2/blob/v2.5.0/LICENSE)。
3. 同一张 [Rockchip bus.jpg](https://github.com/airockchip/rknn_model_zoo/blob/main/examples/yolov8_pose/model/bus.jpg) 的命令行对比中，[RKNNAI W8A8 模型](https://huggingface.co/RKNNAI/RK3588-CNN-yolov8n-pose) 检出 3 人，但最后的 INT8 输出中 51 个关节分数全部为零。该测试文件 SHA-256 为 `a7bb1d1cfbc8e1f88ff28522d2f7986d24ffdd6b09dd52248c72660d964f7e4c`。未打入 APK。不将此现象外推到所有 INT8 模型。
4. [PoseEngine.java](../app/java/PoseEngine.java) 提供 RGB uint8 NHWC 直接缓冲，模型处理归一化。[JNI](../app/cpp/pose_jni.cpp) 核对张量数、形状及类型。3 个检测头为 INT8，形状为 1×65×H×W，网格 80、40、20。关节输出为 1×17×3×8400 FP16。运行库统一转 float 后由 [C++ 解码](../app/cpp/pose_decode.h) 做 16 桶距离分布期望、人体分数筛选 0.25、IoU 0.45 去重，通过相同候选索引提取 17 组 (x, y, score)。
5. 固定样图的回归规则为 3 人、位置处于 3 个预期区域、结果有限、分数在 0–1 内、两个主要人物分别至少 12 个有效点且鼻高于左踝、总有效点至少 30。仅绘制图内且分数 ≥0.5 的点及有效连线。右侧人物被裁切，低分点未画出。P1、P2、P3 为本次按分数排序的编号，不能当作跨帧玩家 ID。

## 复测

在仓库根目录执行。自检命令面向唯一 USB 设备，先关闭先前调试实例以保证冷启动。约 10 秒后查看 RomPose 中的 PASS 或 FAIL。

```sh
./build.sh
adb -d install -r build/rom-live-debug.apk
adb -d shell am force-stop dev.romlive.debug
adb -d shell am start -W -n dev.romlive.debug/.MainActivity --ez pose true
adb -d logcat -s RomPose
```

本机解码器单测无需连接板子。

```sh
mkdir -p build
clang++ -std=c++17 -Wall -Wextra -Werror tests/pose_decode_test.cpp -o build/pose-decode-test
build/pose-decode-test
```

## 下一步

[实时接入计划](pose-plan.md) 以 720p 最新帧为输入，先验证倒装 180°、未镜像推理和镜像渲染。以 30 FPS 为目标，33.3 ms 减去本次推理 P95 后仅余约 4 ms，需单独测试 YUV 转 RGB、缩放补边、队列和绘制。当前静态测试不能证明实时动作精度、稳定 30 FPS 或端到端延迟。
