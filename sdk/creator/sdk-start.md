# ROM Motion 0.3.0 开发包

Windows x64 和 macOS 开发机可以使用同一份 Android AAR。目标设备为带外接 USB 摄像头的 Orange Pi 5B，Android 12、RK3588S、arm64-v8a。Windows 电脑用于开发和编译，摄像头和推理运行在板端。仅供获授权人员内部使用。

## 核对发行包

从项目负责人或 [GitHub Releases](https://github.com/yiding7/rom-live-demo/releases) 获取 `sdk-0.3.0.zip`，完整解压到新目录。进入 `ROM-Motion-SDK-0.3.0`，核对 `VERSION.txt` 中的 SDK 版本和 AAR 的 SHA-256。使用[上半身小窗](sdk/README.md#实时头像和离场)时需同步更新 AAR 和锁定文件，当前 SHA-256 前缀为 `39911951`。0.3.0 新增 [PlayerRecovery](sdk/README.md#短时遮挡与回合恢复)。

## 校验并接入

1. 在 macOS 终端运行 `bash sdk/verify-game.sh`，或在 Windows PowerShell 运行 `.\sdk\verify-game.cmd`。校验通过后再复制 AAR。
2. Windows 可选编译测试使用 JDK 21 和 Android SDK Platform 36.1。运行 `.\sdk\verify-game.cmd example`，看到 `PASS PlayerInput.java` 表示示例能引用公开接口。脚本优先使用 JAVA_HOME 和 ANDROID_HOME，也会查找 Android Studio 默认 JBR 和本地 SDK。无需连接设备。
3. 将 `build/rom-motion-0.3.0.aar` 复制到 Android 项目的 `app/libs/`，在应用模块的 build.gradle.kts 中加入以下依赖，最低 API 29。确认清单包含 CAMERA，并在运行时请求相机权限，不要把 java 目录里的接口再编译一次。

```kotlin
dependencies {
    implementation(files("libs/rom-motion-0.3.0.aar"))
}
```

[接入说明](sdk/README.md)包含完整 Activity、生命周期、头像、坐标和事件。独立适配示例见 [PlayerInput.java](sdk/example/PlayerInput.java)。希望从创意直接制作 APK 时，可另用 creator-kit-0.3.0.zip，里面已带相同 AAR。
