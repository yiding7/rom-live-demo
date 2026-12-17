# ROM Motion 0.3.0 设备适配

已实测基线是 Orange Pi 5B、RK3588S、arm64-v8a、Android 12 API 32、USB Host 口上的 DCXIN Camera（1bcf:2d50）。这套设备使用 1280×720。2026-12-17 更换安装方向后关闭了原有的 180° 倒装补偿，见[实机对比](../docs/xeo.md#相机安装方向)。详情见[设备记录](../docs/environment.md)。最低 API 29 是安装下限，其他组合尚需验证。

## 哪些改动有影响

| 改动 | 风险与原因 | 先做什么，何时需要改动 |
| --- | --- | --- |
| 摄像头改插其他 USB 口 | 通常影响较小。Host 和调试口用途不同，供电、总线共享、带宽和枚举顺序可能变化 | 选择支持 Host 的端口，先停止相机，再插拔并重新打开。检查速率、可用帧率、掉帧和重连。不要硬编码 video40 或 Camera ID 0。多相机时当前实现只取第一个 EXTERNAL，若需指定设备应增加可配置选机 |
| 更换摄像头 | 视角、畸变、曝光、帧率、安装方向和可用输出格式都可能不同 | 先确认系统 Camera2 能枚举 EXTERNAL，支持 1280×720 的 YUV_420_888。用 Debug 验证头脚入镜、正立、镜像、左右和动作时延，重新建立站立基线。正装时使用 inverted=false。若仅支持其他尺寸或需要旋转 90°，需先适配采集和坐标变换 |
| 升级或降级 Android / 更换 ROM | 可能更换 Camera HAL、外接相机服务、权限策略、内核、驱动和内存页大小 | 核实 API、相机权限和外接提供程序，检查实际页大小及所有随包 .so 的 ELF 对齐，重测冷启动、前后台和重复开关相机。API 低于 29 不能直接装当前包。16 KB 页设备应验证每个预编译库，单做 APK zipalign 不足以保证兼容 |
| 更换主板或 SoC | 影响最大。相同 SoC 的板子也可能采用不同系统镜像和驱动 | 先核对 arm64、RKNPU 内核驱动和 AAR 内的 RKNN Runtime，再跑 300 帧固定样图。其他 RK 芯片核查目标平台和模型兼容性，必要时重新转换模型并更新运行库。非 RK 平台需要替换推理后端，当前没有自动 CPU 回退。游戏还需 OpenGL ES 3 |

### 当前实现中需要留意的地方

- [CameraInput](java/CameraInput.java)固定请求 720p。[Capture](../app/java/Capture.java)每次打开时枚举外接设备并校验格式。Debug 能选择的其他分辨率没有自动变成 SDK 的降级选项。相机被拔掉后需处理错误，释放并在重新枚举后重启。
- [MotionCamera](java/MotionCamera.java) 的布尔参数仅控制倒装。换镜头后要核验实际输出。仅旋转 UI 会造成预览和骨骼不一致。Prism Party 另有[独立的 Camera2 和镜像处理](../games/prism-party/java/Mirror.java)，也要测试。
- [AAR 构建](build.sh)固定为 arm64-v8a，随包携带模型和运行库。系统自带的运行库版本只作设备线索。换芯片优先保持公开事件、坐标和有效性规则不变，另发适配版 AAR 并在游戏侧更新校验。

## 一次只换一个变量

1. 保留能工作的 ROM、相机和已验收 AAR。从项目根运行 `./check-board.sh USB序列号`，记录系统、ABI、温度、相机 VID/PID 与 USB 协商速率。用 `adb -s USB序列号 shell getconf PAGE_SIZE` 另查内存页大小。
2. 先用 Debug 跑 300 帧固定样图，验证 NPU 返回和关键点。再开相机确认 720p 正立、头脚入镜、左右手对应、快速挥手不跨帧误触。仅静态样图通过不能保证采集可用。
3. 按 [SDK 验证](README.md#验证) 跑两次无预览启停，再验证 10 分钟连续采集、前后台、拔插恢复和一次完整游戏。分开记录预览 FPS、有效骨架帧率、延迟、温度和误触。遇到卡死先停压测，记录时间、当前应用、USB 状态、系统重启原因及可用的崩溃摘要。
4. 同一组真人做相同动作复测。硬件差异优先在采集、方向和推理适配层解决。只有确认信号存在稳定偏差后再调整动作阈值并重跑回归。

外接相机的系统依赖见 [Android USB 相机与 HAL](https://source.android.com/docs/core/camera/external-usb-cameras)及 [Camera2 对 EXTERNAL 的定义](https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics#LENS_FACING_EXTERNAL)。原生库验证见 [Android 16 KB 页大小](https://developer.android.com/guide/practices/page-sizes)。模型目标平台见 [Rockchip RKNN-Toolkit2](https://github.com/airockchip/rknn-toolkit2)。
