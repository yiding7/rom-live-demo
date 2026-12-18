# XEO Eye 0.1.0 · 小圆屏开发与更新

适用微雪 [ESP32-C3-LCD-0.71](https://docs.waveshare.net/ESP32-C3-LCD-0.71/) 和 Orange Pi 5B / Android 12。当前设备握手为 `XEO-EYE 1 0.1.0 LIVE CUBE`，当前板端联调组合为 Launcher 0.3.0、Debug 0.9.1、ROM Motion SDK 0.3.0。

## 日常使用

**[八种状态、串口指令和 Mac 转发命令](../README.md#xeo-eye-小屏指令)**。开机播放欢迎后默认待机，轮播默认关闭。机壳内无须操作 BOOT。

- 小屏和 Orange Pi 分别接到 Mac 时，执行 `.local/xeo-eye-venv/bin/python -B firmware/xeo-eye/bridge.py` 并保持运行。转发程序读取新产生的 `XeoCube` 消息，断开 ADB 后停止传送。原签名游戏没有接入消息，转发程序根据前台应用判断是否进入游戏，不能报告单局结束。
- 小屏直插 Orange Pi 时，使用空闲的 USB Host 口，保留摄像头连接。从 v0.3.0-RC3 起只在 XEO 大厅申请小屏 USB 访问权限。若系统询问，请核对应用为 XEO、设备为 Espressif USB JTAG/serial debug unit。重启或重新插入后可能需要再次授权。拒绝、未连接或服务不可用时，游戏仍可继续。游戏进行中重新接入且需要授权时，请返回大厅处理。
- 大厅保持浏览。首次打开游戏显示约 2.6 秒的感谢，随后是共同游玩的眼睛。Hoop Rush 保留出手、进球、连中和未中反馈。正常进入结算显示奖杯约 2.75 秒，普通返回、失去主玩家或相机错误不触发。单局庆祝无需破纪录。未接入配网、收款或真实纪录服务。
- 脱机演示须主动运行 `python firmware/xeo-eye/eye.py showcase`。每轮 19.625 秒，按欢迎、待机、等待配网、配网中、浏览、感谢、游戏、庆祝的顺序播放。用 `python firmware/xeo-eye/eye.py send 'STATE IDLE'` 退出，或恢复正常转发。演示模式不写入 Flash。演示之外，失去有效指令约 3 秒后回到待机。
- 手动控制或维护前先停止转发、关闭串口监视器。手动控制结束后重新启动转发。

更新时先覆盖安装 Launcher，再安装同签名的游戏。原签名游戏、不同签名的创作包和独立实现的 Half Duel 不使用此服务。单独升级大厅不会改变旧游戏的 USB 申请行为。相机权限仍由每款游戏分别管理。

### 从 Orange Pi 验证直连

在系统桌面或 XEO 大厅运行 `bash tests/console/eye.sh`，多板时在命令最后追加 USB 调试序列号。板端必须只枚举一个 `303a:1001`。如有 USB 权限提示，在板端确认。脚本只检查大厅进程本轮的 XeoEye 日志，收到两条设备时间不同且模式为 13 的 PONG 才通过。仅看到 XeoCube 的 BROWSE 表明应用生成了状态，不能证明小屏收到了指令。

2026-12-16 RC4 复查时，Orange Pi 的 USB 总线只列出根控制器。大厅通过日志报告 BROWSE 和 IDLE，未收到设备握手。ADB 中断恢复后再次检查，仍只有根控制器，未能验证板端直连。本次重新构建固件，未刷写设备。

## Mac 准备

在仓库根目录操作。首次使用需要 Apple Silicon Mac、Python 3、网络和约数 GB 的工具链空间。已实测 Python 3.14.4。脚本将工具和依赖安装到 Git 忽略的 `.local/`，无需全局 Arduino IDE。

```bash
./firmware/xeo-eye/build.sh prepare
source .local/xeo-eye-venv/bin/activate
python -m serial.tools.list_ports -v
```

识别 `303A:1001` 的 USB JTAG/Serial，现场为 `/dev/cu.usbmodem2101`。端口会随插拔变化。若同时连接多块乐鑫设备，在下述每个 Python 命令末尾加 `--port /dev/cu.usbmodem实际编号`。关闭串口监视器，避免抢占。

### 首次备份

本次实机的原始备份已完成。对**新板**，在第一次写入前执行以下命令。

```bash
python firmware/xeo-eye/eye.py backup
```

工具读取全部 4,194,304 字节，在程序恢复运行前与芯片校验，生成 `.bin`、`.bin.sha256` 和 `.bin.device`。三份一起私下保存，备份可能包含网络配置等数据。缺少校验或设备标记时不要写入。已经刷过的设备再次备份只会保存当前状态。

### 更新 XEO Eye

小屏移接 Mac，先退出串口工具。下面的备份路径对应 2026-12-16 这块板，其他设备使用各自首次备份的路径。写入前会核实设备序列号、备份大小和摘要、构建镜像摘要。

```bash
source .local/xeo-eye-venv/bin/activate
BACKUP=.local/xeo-eye-backup/original-20261216-155858.bin
./firmware/xeo-eye/build.sh
python firmware/xeo-eye/eye.py flash --backup "$BACKUP"
python firmware/xeo-eye/eye.py check-cube
python firmware/xeo-eye/eye.py demo
```

确认 `Verification successful`、`XEO-EYE 1 0.1.0 LIVE CUBE`、`PASS: eight Rom Cube states` 和 `PASS: 5 unique events`。固件产物为 `build/xeo-eye/xeo-eye-merged.bin`、同名 SHA-256 文件和 `VERSION.txt`。目标 Huge APP 分区没有 OTA。完整镜像从 `0x0` 覆盖至应用末尾，包含分区间的填充，会覆盖 NVS。不要将单独的应用 BIN 写到零地址。刷写中保持供电。

### 恢复和排障

- 若要回到本次更新前的 CUBE 版，使用 `python firmware/xeo-eye/eye.py restore --backup .local/xeo-eye-backup/original-20261216-163506.bin`。
- 若要回到早期紫色单眼，使用 `python firmware/xeo-eye/eye.py restore --backup .local/xeo-eye-backup/original-20261216-161430.bin`。仅适用于本次板卡。此备份与下方原厂备份分开保留。

- 需要回到原来的内容，在上面的环境中执行 `python firmware/xeo-eye/eye.py restore --backup "$BACKUP"`。这会用当前板的原始 4 MB 备份覆盖全片并校验，随后复位。恢复后原程序没有 XEO 串口协议。
- 正常更新会自动复位。端口消失或无法同步时，先停转发、重新插拔 USB 数据线并复查端口。仅在自动复位失败且拆机可操作时，按住 BOOT，按一下 RESET，先松 RESET 再松 BOOT，重新枚举串口后再刷。烧录后若仍停留在下载模式，松开 BOOT 单按 RESET。检查数据线、供电和串口占用。
- 原备份不可用时，可通过 Chrome / Edge 打开[微雪出厂演示烧录页](https://docs.waveshare.net/ESP32-C3-LCD-0.71/Firmware-Flashing/)。**网页烧录会擦除整个 Flash**，无法恢复之前的用户数据。备份与镜像地址说明见[乐鑫读写命令](https://docs.espressif.com/projects/esptool/en/latest/esp32c3/esptool/basic-commands.html)和[校验命令](https://docs.espressif.com/projects/esptool/en/latest/esp32c3/esptool/advanced-commands.html)。

## 开发和测试

- 硬件为 160 MHz 单核 ESP32-C3、400 KB SRAM、4 MB Flash、160×160 IPS 圆屏。GC9D01 使用 SPI，MOSI 7、SCLK 6、CS 5、DC 4、RST 8。使用 50 KiB RGB565 单帧缓冲和定点抗锯齿绘制。固件未启用 Wi-Fi、BLE 或深睡。
- [微雪示例](https://github.com/waveshareteam/ESP32-C3-LCD-0.71/tree/2fe02fa63a3a9709b8da858d5d77ff2a733129ae)配套 TFT_eSPI 2.5.43。Arduino CLI 1.3.1、ESP32 Core 2.0.17，使用虚拟环境里的 esptool 5.7.0 代替 Core 自带的 Intel 工具。旧参数名会触发弃用提示。开发板 ESP32C3 Dev Module，USB CDC On Boot 开启，QIO 80 MHz，Huge APP 3 MB。[官方开发说明](https://docs.waveshare.net/ESP32-C3-LCD-0.71/Arduino/)
- [固件](../firmware/xeo-eye/xeo-eye.ino)和主机回归共用[协议和时间线](../firmware/xeo-eye/Eye.h)及[图形绘制](../firmware/xeo-eye/Painter.h)。运行主机回归后执行 `build/tests/eye build/xeo-eye/cube.raw`，输出 589 帧 RGB565LE，160×160、30 FPS。分数字形由 [Mac 脚本](../firmware/tools/ScoreFont.swift)生成，固件只内置数字、逗号和“新纪录”三个字。
- [Hoop Rush](../games/hoop-rush/java/Hoops.java)复用游戏已确认的回合、主玩家和物理判分。[共享状态机](../shared/java/EyeState.java)区分游戏页面和实际对局。[游戏端](../shared/java/EyeUsb.java)只在前台绑定 [Launcher 的 EyeService](../launcher/java/EyeService.java)。服务要求签名权限 `com.xeo.launcher.permission.EYE`，只接受限定的场景、视线和事件，游戏不能触发授权或直接传送串口命令。服务在独立线程中枚举唯一匹配的 USB 设备，只占用 CDC 数据接口。权限允许后握手，失败不阻断游戏。只传状态、位置和事件，现场画面与骨骼留在板端。[Android USB Host](https://developer.android.com/develop/connectivity/usb/host) · [乐鑫 USB Serial/JTAG](https://docs.espressif.com/projects/esp-idf/en/stable/esp32c3/api-guides/usb-serial-jtag-console.html)

```bash
./firmware/xeo-eye/build.sh samples
./sdk/verify-game.sh
./tests/run.sh
./shared/build.sh hoop-rush
./shared/build.sh launcher

# 小屏接 Mac，已激活虚拟环境
python firmware/xeo-eye/eye.py send 'STATE READY' 'LOOK -65' --seconds 5
python firmware/xeo-eye/eye.py send 'STATE READY' 'EVENT STREAK 1'
python firmware/xeo-eye/eye.py stress

# 一台 Orange Pi 接 Mac，更新游戏后把小屏接到 Orange Pi
adb -d install -r build/xeo-hoop-rush.apk
adb -d shell am start -W -n com.xeo.games.hooprush/com.xeo.Hoops
adb -d logcat -s XeoEye XeoSport
```

## 2026-12-16 LIVE CUBE 同版本更新

- 固件合并镜像 397,056 字节，SHA-256 前缀 `2592cf26`。刷写前备份并校验 4 MiB，刷写后回读通过。主机回归及带地址和未定义行为检查的 589 帧绘制通过。Mac 串口验证八种状态、感谢和庆祝自动回切、五种旧事件去重、20 次重连、200 次跟随和超时恢复。跟随往返 P95 为 18.9 ms，只计串口，稳定采样 30 FPS。
- 上板核对大厅、Prism Party、Strike Club、Hoop Rush、X Dash 及 Everything Drums、Radio Fit、Float Friends、Juggle Pop! 四个本地头像版。原签名 APK 未修改。Mac 双 USB 转发收到四款自研游戏、Everything Drums 和 Juggle Pop! 的游戏中消息。Juggle Pop! 普通返回未出现奖杯。Hoop Rush 三人合成对局 66 次出手。小屏回报感谢 9、游戏 4、结算 14、游戏 4，最后回大厅浏览 13。
- 仍待确认实物观感、Orange Pi 直连授权与拔插、Radio Fit 和 Float Friends 的游戏中状态、其余玩法的单局结算、真人跟随与摄像头并发长测。

## 2026-12-16 Rom Cube 同版本更新

- 已备份上一版 4 MB Flash，写入 395,072 字节合并镜像并通过回读校验。SHA-256 前缀 `192cd6fb`，设备握手 `XEO-EYE 1 0.1.0 CUBE`，最后启动轮播。
- Mac 主机回归及带地址和未定义行为检查的 589 帧绘制通过。实机串口八种状态、五种游戏事件与去重通过。重连 20 次、跟随 200 次、失联恢复通过。各状态采样均报告 30 FPS，跟随往返 P95 为 19.0 ms，仅表示串口往返。
- 尚未目视复核实物颜色、安装方向或手动按键。Orange Pi 直连、真实业务接入和相机并发待测。

## 2026-12-16 首版验证记录

- Mac 上已备份并校验原始 4 MB，编译微雪文字、仿真眼示例并写入文字示例，完成自研固件写入、原备份恢复、重新刷入与校验。原备份 SHA-256 前缀 `03bc5796`，本次合并镜像 `78457fbb`，375,696 字节。固件运行后返回版本和状态。屏幕安装方向、实物颜色及开机首帧时间尚未目视确认。
- 实机串口 5 个不同事件及重复得分去重通过。20 次关闭再打开串口、200 次跟随命令、失联与重新握手通过。固件报告 30 FPS，跟随指令至 PONG 的往返 P95 约 34 ms。此项只计 Mac 串口往返。
- 主机协议、绘制、状态机和仓库回归通过。SDK 0.2.0 校验前缀 `2dfba916`，Hoop Rush 0.2.0 安装包与板端一致。未连接小屏的 Orange Pi 三人 66 次合成出手、并列结算通过，未采集真人。
- 待直连 Orange Pi 验证授权、拒绝、拔插 20 次和跨游戏恢复，真人遮挡、换人和进球反馈，摄像头并发运行 60 分钟无断连或冻结。目标为通电 2 秒内出现眼睛、游戏事件到可见反馈 P95 不超过 150 ms。只用合成事件和屏幕测量延迟，不记录现场相机画面。
