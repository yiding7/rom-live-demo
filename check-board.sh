#!/bin/bash
# USB only. No camera access, captures or board configuration changes.
set -euo pipefail
if [ "$#" -gt 1 ]; then echo "Usage: $0 [USB_SERIAL]" >&2; exit 2; fi
device=(-d)
if [ "$#" -eq 1 ]; then
  adb devices -l | awk -v serial="$1" '$1==serial && $2=="device" && / usb:/ {found=1} END {exit !found}' || {
    echo "Selected device is not online via USB" >&2; exit 1;
  }
  device=(-s "$1")
fi
adb "${device[@]}" get-state
adb "${device[@]}" shell '
date
for key in ro.product.model ro.product.device ro.soc.model ro.product.cpu.abilist ro.build.version.release ro.build.version.sdk sys.boot_completed init.svc.adbd sys.usb.state; do
  echo "$key=$(getprop "$key")"
done
uname -r
grep -E "MemTotal|MemAvailable" /proc/meminfo
df -h /data
wm size
dumpsys SurfaceFlinger | grep -E "GLES:|activeMode=" | head -3
for u in /sys/bus/usb/devices/*; do
  [ -r "$u/idVendor" ] || continue
  echo "$(cat "$u/idVendor"):$(cat "$u/idProduct") $(cat "$u/product" 2>/dev/null) $(cat "$u/speed") Mb/s"
done
for v in /sys/class/video4linux/video*; do
  [ "$(basename "$(readlink -f "$v/device/driver")")" = uvcvideo ] || continue
  echo "$v $(cat "$v/name")"
done
dumpsys media.camera | grep -E "Number of camera devices|HAL device device@|Client Package Name:|Dims:|Frames produced:" | head -18
cat /sys/kernel/debug/rknpu/version /sys/kernel/debug/rknpu/load 2>/dev/null || echo "NPU diagnostics unavailable"
strings /vendor/lib64/librknnrt.so 2>/dev/null | grep "librknnrt version:" | head -1
dumpsys package dev.romlive.debug | grep -E "versionName=|android.permission.CAMERA: granted" || echo "Debug APK missing"
'
