# XEO Eye 小屏 USB 检查速查

适用于 **Mac 通过 ADB 连接 Orange Pi，小屏直插 Orange Pi 的 USB Host 口**。在 Mac 终端从仓库根目录运行。小屏直接插在 Mac 时，请看[串口控制与转发](../README.md#xeo-eye-小屏指令)。

## 日常检查

```bash
cd ~/Projects/Sandbox/rom-live-demo
bash .local/xeo-eye-check/check.sh
```

这一步不会打开串口、重启小屏或写入 Flash。本机正常输出如下。

```text
device
/dev/ttyACM0 303a:1001 68:EE:8F:94:61:0C
PASS USB detected, read/write permissions OK, port free
```

`PASS` 表示设备身份匹配、板端调试进程有读写权限、端口空闲。要确认游戏指令能到达小屏，再做下方的 XEO 联动检查。

快速检查和 `--rom` 使用这台 Mac 的本地工具，按 Orange Pi 序列号 `4189bbe5e58a9867` 和上面的小屏序列号核对设备。工具在 Git 忽略的 `.local/` 下。换电脑或重新克隆后，可直接使用下方 ADB 命令。

## 手动排查

以下命令适用于一台 USB 调试板。多板时将 `-d` 换成 `-s 4189bbe5e58a9867`，以第一条命令列出的目标序列号为准。

```bash
# 确认 Orange Pi 状态为 device
adb devices -l

# 找到小屏串口。若编号变化，请替换后续命令中的 ttyACM0
adb -d shell 'ls -l /dev/ttyACM*'

# 依次读取厂商 ID、产品 ID 和小屏序列号
adb -d shell 'd=/sys/class/tty/ttyACM0/device/..; cat "$d/idVendor" "$d/idProduct" "$d/serial"'

# 检查开发板是否允许使用临时调试权限，以及该权限能否读写串口
adb -d shell su 0 id
adb -d shell 'su 0 test -r /dev/ttyACM0 && su 0 test -w /dev/ttyACM0 && echo access-ok'

# 查看占用串口的进程
adb -d shell 'su 0 lsof 2>/dev/null | grep /dev/ttyACM0'

# 持续查看联动日志，按 Ctrl+C 退出
adb -d logcat -s XeoEye XeoCube
```

若出现 `USB busy`，先回到 Android 系统桌面并关闭串口工具。若出现 `Unexpected USB device`，先核对接线、端口和序列号。Android 应用的 USB 授权与 `su 0` 调试权限分开管理。

## 验证 XEO 游戏联动

已装 XEO 固件时，在系统桌面或 XEO 大厅运行[直连测试](../tests/console/eye.sh)。脚本会在需要时打开大厅，若出现 USB 授权提示，请在板端允许访问。

```bash
bash tests/console/eye.sh 4189bbe5e58a9867
```

收到两条开机时间不同的浏览状态回包后，脚本输出 `PASS: XEO Eye reports BROWSE (13) over direct USB`。只有 `XeoCube BROWSE` 表示大厅已生成状态。原厂固件不会返回 XEO 的 `PONG`。

## 验证下载模式和 Flash 读取

**这一步会短暂重启小屏。** 先退出游戏和大厅，确认端口空闲，再运行下面的命令。无需按 BOOT，检查期间保持供电。

```bash
bash .local/xeo-eye-check/check.sh --rom
```

| 输出 | 含义 |
| --- | --- |
| `PASS ESP32-C3 ROM + Flash read` | 成功进入下载模式并读取 Flash 摘要。未执行擦除或写入 |
| `Factory image prefix matches` | 应用开头 331,520 字节与已知原厂备份一致 |
| `XEO Eye LIVE CUBE app matches` | 应用摘要与本机 XEO Eye 0.1.0 LIVE CUBE 镜像一致 |
| `Unknown image` | 摘要未匹配上述镜像，需另外确认固件版本 |

刷写前应单独备份当前小屏，按序列号区分设备。详见[固件更新、备份与恢复](../docs/xeo-eye.md#更新-xeo-eye)。
