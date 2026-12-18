# Orange Pi 5B 实机基线

记录日期 2026-12-14。USB 摄像头接板端 Host 口，开发机通过 USB 调试口连接板子。全部媒体处理运行在板端。板端日期已经联网校准，复查为 2026-12-14 CST。

在仓库根目录运行 `./check-board.sh` 可只读复查环境。默认使用唯一 USB 设备，连接多台时执行 `./check-board.sh 序列号`。不需要无线 ADB。脚本会读取设备属性、CameraService 和驱动信息，不打开摄像头。

## 板端

| 项目 | 现场读数 |
| --- | --- |
| 型号 | orangepi5b，产品设备 rk3588s_s，设备树 rockchip,rk3588s-orangepi-5，ro.soc.model 报 RK3588 |
| 系统 | Android 12，API 32，Linux 5.10.160，adbd 运行中，SELinux Permissive |
| CPU / ABI | 8 核在线，arm64-v8a、armeabi-v7a、armeabi |
| RAM / 数据分区 | MemTotal 8105176 kB，/data 当时可用约 53 GiB |
| GPU / 输出 | Mali-G610，OpenGL ES 3.2，1920×1080 @ 60 Hz，逻辑密度 240 dpi |
| NPU | 3 核，频率表 300–1000 MHz，RKNPU 驱动 v0.8.8，空闲时三核均 0% |
| 推理库 | /vendor/lib64/librknnrt.so，版本 1.5.0，构建 e6fe0c678。另有 32 位库和 /vendor/bin/rknn_server |

驱动与库的存在只能证明系统已部署相关组件。v0.4 已使用独立运行库通过普通 APK 的[静态样图推理](pose-v04.md)。v0.5 的[实时推理与 10 分钟温度记录](pose-v05.md)已完成，更长时间的温升仍需验证。诊断应用在本 ROM 可读取 /sys/kernel/debug/rknpu/load 和 /sys/class/thermal/thermal_zone0/temp。更换 ROM 后可能无法读取，应用会隐藏相应字段。

## DCXIN Camera

USB VID/PID 为 1bcf:2d50，连接速率 5000 Mb/s，内核驱动 uvcvideo。现场观察到 /dev/video41 与 /dev/video42 两个节点，CameraService 报一台 external/0 相机，Camera ID 为 0，HAL v3.4。节点序号可能随插拔改变。shell 直接用 v4l2-ctl 打开 video41 被拒绝，应用走 Camera2 已成功，无需修改设备节点权限。

| 尺寸 | USB 描述符 MJPEG 上限 | USB 未压缩上限 | Camera2 最小帧时长折算 |
| --- | ---: | ---: | ---: |
| 640×360 | 120 | 120 | 60 |
| 1280×720 | 120 | 120 | 60 |
| 1920×1080 | 120 | 60 | 30 |
| 1920×1200 | 120 | 60 | 30 |

单位为 FPS。数据分别来自板上 USB 描述符和 `dumpsys media.camera`。Camera2 的 AE 范围为 5–10、15–30、30–60。USB 格式能力不能直接推断应用实际收到的帧率或相机最终采用的传输格式。

## ROM Live Debug 0.1.0 实测

使用自动曝光、TextureView 预览和同尺寸 YUV_420_888 双路输出，每个尺寸等待约 6 秒后，从应用日志取末尾三个一秒采样窗。CameraService 报告两路输出尺寸均与所选档位一致。数值是短时范围。

| 输入 | 预览 FPS | JNI 分析 FPS | 采样重复 |
| --- | ---: | ---: | ---: |
| 640×360 | 59.8–60.2 | 119.6–120.5 | 0.0% |
| 1280×720 | 59.8–60.4 | 119.5–120.8 | 0.0% |
| 1920×1080 | 59.8–60.1 | 119.8–120.6 | 0.0% |
| 1920×1200 | 59.8–60.0 | 119.6–120.1 | 0.0% |

- HAL 上报的帧率与应用实际收到的 YUV 速率有差异。720p 试选 30–60 后也曾测得约 120 次分析/秒。应在推理端控制消费速度，优先处理新帧。
- 采样重复率为零只代表抽样指纹未发现连续相同帧。每秒 120 次轻量亮度处理不能推导出传感器有效动态帧率或骨骼推理速度。
- 1080p 关闭分析后，预览仍约 60 FPS。已验证分辨率切换、重新连接、暂停和恢复。暂停后系统无相机客户端。CameraService 可能保留上次流配置和帧计数，应结合 Client Package Name 和计数增量判断占用。
- 安装时系统相册 com.android.gallery3d 的包变更广播曾触发后台启动服务异常，调试应用正常启动和采集。测试未修改相册或系统设置。

## ROM Live Debug 0.2.0 方向复测

在同一块 Orange Pi 5B 上，屏幕旋转为 0°，`/vendor/etc/external_camera_config.xml` 中的 Orientation 为 90°，Camera2 SENSOR_ORIENTATION 也是 90°。旧版沿用 TextureView 已旋转的画面并水平镜像，现场观察到人物头朝左。新版按该板横屏安装方式在视图层抵消传感器方向，保持比例，镜像沿屏幕水平轴向左右翻转。未改动 ROM 或送给分析线程的 YUV 数据。

720p 下对照 YUV 和预览亮度采样，按先顺时针旋转、后左右镜像的顺序描述。

| 方向校正 | 水平镜像 | YUV 到预览 | 相关系数 |
| --- | --- | --- | ---: |
| 关 | 开 | 90°，左右翻转 | 0.992 |
| 关 | 关 | 90° | 0.992 |
| 开 | 关 | 0° | 0.991 |
| 开 | 开 | 0°，左右翻转 | 0.993 |

v0.2 默认设置为两项都开，短测预览约 60 FPS，YUV 采样约 120 FPS。此时预览与 YUV 同向，无法据此断定人物正立。

## ROM Live Debug 0.3.0 固定安装方向

在确定长期安装方向后，现场反馈 v0.2 开启 90° 校正时人物头朝下。因此 v0.3 默认抵消 HAL 的 90° 旋转，再针对安装方向旋转 180°，最后左右镜像。720p 下测得原始 YUV 到预览为 clockwise=180、mirrorX=true、相关系数 0.998。该测量验证相对变换，绝对朝向还需以现场人物或带上下标识的实物为准。未改 ROM、UVC 控件或原始 YUV。

后续接入模型时建议在预处理阶段将原始 YUV 旋转 180°，与缩放合并执行，输入正立、未镜像画面。输出关键点撤销缩放和补边后，在正立坐标系中仅按预览镜像开关决定是否应用 (1−x, y)，再映射到预览矩形。不要重复旋转。若直接从原始 YUV 归一化坐标出发，180° 变换为 (1−x, 1−y)，再左右镜像得到 (x, 1−y)。若更换 ROM、摄像头安装方向或渲染路径，应重新核对方向。

## 骨骼接入前复查

2026-12-14 通过 USB ADB 只读复查。外接相机 `android.sensor.info.timestampSource` 为 `UNKNOWN`。相机帧间隔可用同一会话的图像时间戳差计算。应用内处理耗时需另用同一单调时钟打点，详见[延迟测量方案](pose-plan.md)。

在已检查的 `/vendor/etc/public.libraries.txt`、`/system/etc/public.libraries*.txt` 中，RKNN 和 RGA 相关条目仅见 `librknnhal_bridge.rockchip.so nopreload`。磁盘上有 `/vendor/lib64/librknnrt.so`、`/vendor/lib64/librga.so` 和 `/system/lib64/librga.so`。v0.4 从 APK 自带的 2.5.0 运行库执行推理，未依赖直接加载上述系统库。

## ROM Live Debug 0.5.0 实时骨骼

默认 1280×720，预览与 YUV 双路输出。使用 APK 自带 RKNN Runtime 在板端完成实时识别。见[回归记录与复测命令](pose-v05.md)。曾出现相机仍在设备列表中但 HAL 等待 V4L2 视频帧超时，随后 Camera2 报错 4。排查时先对照 `RomLive`、`ExtCamDevSsn@3.4` 和内核 USB 日志的时间，再检查重连后是否恢复出帧。单凭该错误码不能定位线材、供电或驱动问题。

## 开发机

macOS 27.0 arm64，M5 Pro，24 GB。Android Studio 内置 JBR 21.0.10，SDK Platform 36.1、Build Tools 36.1.0 和 37.0.0。USB 调试使用 Homebrew ADB 37.0.1，SDK 中另有 Platform Tools 37.0.3。

本次从 Google Android 仓库下载以下归档，按同仓库清单的 SHA-1 校验后解压至标准 SDK 版本目录。编译时已实际调用 Clang 18.0.4 和 Ninja 1.12.1。

| 组件 | SDK 相对路径 | 归档 SHA-1 |
| --- | --- | --- |
| NDK r27d | ndk/27.3.13750724 | 2970926d705988f79baa9b04c51b4f7914dd8c56 |
| CMake 3.31.6 | cmake/3.31.6 | 78c3bf819d7bf6144783aeef06c5f9cbd3f8f5a9 |

## USB 连接排查

先运行 `adb devices -l`。曾出现 USB 能识别板子、ADB 停留在 offline 的情况，握手时主机未收到 CNXN 或 AUTH 回复，后来恢复，根因未确认。

1. 列表为空时检查板端调试口、数据线、供电和 USB 调试开关。
2. unauthorized 时在板端确认调试授权。offline 时先确认系统已完成启动，重连调试线并重开 USB 调试，必要时独立供电、暂时断开其他外设排查。
3. device 时运行 `./check-board.sh`，确认 sys.boot_completed 为 1、init.svc.adbd 为 running。
4. 无预览时检查相机权限和其他客户端占用，退出系统相机，尝试关闭分析、选 720p 后重连。使用 `adb -d logcat -s RomLive` 核对状态。

## 2026-12-18 摄像头与 OTG 模式

Orange Pi 5B 上的 DCXIN 摄像头接在双角色控制器 `fc000000.usb`。09:37:30 Android 添加相机 0。09:39:00 开发者选项记录 `usb_otg_mode_switch` 操作，同一时刻系统设置写入控制器的 `mode`，内核注销 USB 总线 7 和 8，CameraService 移除相机 0。检查时控制器为 `device`，相机服务和外接相机提供程序都在运行，客户端为空，USB 总线上已找不到 `1bcf:2d50`。本次故障由端口模式切换引起。

再遇到 Camera unavailable 时先核对 `dumpsys media.camera` 中的设备数、活动客户端和 ADD / REMOVE 记录，再看 `lsusb` 和内核日志。该板即使 Type-C 的 `data_role` 显示 host，实际控制器仍可能为 device。通过已连接的无线 ADB 执行以下只读检查。

```sh
adb shell cat /sys/kernel/debug/usb/fc000000.usb/mode
adb shell cat /sys/class/udc/fc000000.usb/state
adb shell lsusb
adb shell dumpsys media.camera
```

本次已确认 USB 设备端为 `not attached`，调试连接走网络。按板端 `/vendor/bin/typec_usb2.sh` 的启动配置将实际控制器切回 `host`，未改持久设置。10:30:24 摄像头重新以 5000 Mb/s 枚举。此口处于 Host 时无法同时作为电脑的 USB 调试设备。未验证重启后的状态。

Debug 0.9.1 以 1280×720 采集，稳定采样窗预览约 60 FPS，有人帧骨骼推理约 46 FPS。Super Me Ink 0.3.0 打开相机 0，约 2 秒内 YUV 帧计数从 121 增至 369。切回系统桌面后相机仍在线，活动客户端为空。只读取服务状态和数值，未导出画面。

## 2026-12-15 画面冻结与 USB 失联

1. 第 17 轮游戏切换时，现场画面冻结，开发机多个 ADB shell 命令停止响应。定向重连后出现 offline，随后总线上未检出目标设备。重插调试线后现场仍无 USB Debugging 提示。此时无法通过 ADB 下发重启。
2. 重新上电或重启后的第一次检查显示运行约 141 秒，sys.boot_completed 为 1，启动原因 reboot，/sys/fs/pstore 为空。随后确认原 USB 序列号在线，DCXIN 摄像头 5000 Mb/s，Camera2 external/0，RKNPU v0.8.8。此后短测未再次观察到冻结。
3. DropBox 中 17:22:38 的 SYSTEM_LAST_KMSG 有一次独立的 kernel panic。5.10.160 内核日志报空指针，线程 PackageInstalle，出错点 __fscrypt_inode_uses_inline_crypto，调用点 force_page_cache_ra。时间早于第 17 轮中断。17:56:31 的 Java 崩溃属于 com.android.gallery3d 后台服务。现有证据不足以把这两条记录归为本次冻结原因。
4. 复现时先记板端时间、前台、USB 枚举和供电情况。ADB 仍可用时收集故障前后的内核日志、应用退出原因及温度，优先保留系统数值和错误堆栈。若整板冻结且 USB 调试同步失效，考虑板端串口记录，再对比仅待机、仅采集、仅 3D 和同时运行的情况。避免直接反复安装或拔插。系统和硬件更换检查见 [SDK 适配](../sdk/compatibility.md)。

## 2026-12-16 安装期间重启

17:37 左右，安装带有 .idsig 的临时篮球测试包时，ADB 输出 Performing Incremental Install，随后设备断开。17:38:19 的 SYSTEM_LAST_KMSG 显示 5.10.160 内核在 PackageInstalle 线程出现异常，调用链包含 `__fscrypt_inode_uses_inline_crypto`、`force_page_cache_ra` 和 `page_cache_sync_ra`。启动原因记录为 `kernel_panic,null`。这次异常发生在安装过程中，尚未确认具体内核根因。

重启后 PackageManager 报告保龄球缺少可扫描的安装包。使用同签名 APK 和 `adb -d install --no-incremental --streaming -r` 覆盖恢复，用户数据目录编号及相机授权不变。后续仪器测试也使用非增量安装，未卸载主应用。板端验证优先按 [模拟回合脚本](../tests/console/run.sh) 的安装方式进行，安装中断时先核对 `pm path`、系统启动原因与异常日志。
