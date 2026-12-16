# ROM Motion 0.2.0 开发包

Windows x64 和 macOS 开发机可以使用同一份 Android AAR。目标设备为带外接 USB 摄像头的 Orange Pi 5B，Android 12、RK3588S、arm64-v8a。Windows 电脑用于开发和编译，摄像头和推理运行在板端。仅供获授权人员内部使用。

## Windows 快速接入

1. 解压整个文件夹，在此目录打开 PowerShell。运行 `.\sdk\verify-game.cmd` 校验 AAR。校验本身只用 Windows PowerShell。
2. 可选编译测试使用 JDK 21 和 Android SDK Platform 36.1。运行 `.\sdk\verify-game.cmd example`，看到 `PASS PlayerInput.java` 表示示例能引用公开接口。脚本优先使用 JAVA_HOME 和 ANDROID_HOME，也会查找 Android Studio 默认 JBR 和本地 SDK。无需连接设备。
3. 将 `build/rom-motion-0.2.0.aar` 复制到 Android 项目的 `app/libs/`，在应用模块的 build.gradle.kts 中加入以下依赖，最低 API 29。确认清单包含 CAMERA，并在运行时请求相机权限，不要把 java 目录里的接口再编译一次。

```kotlin
dependencies {
    implementation(files("libs/rom-motion-0.2.0.aar"))
}
```

在 Mac 解压后运行 `bash sdk/verify-game.sh` 校验同一份 AAR。[接入说明](sdk/README.md)包含完整 Activity、生命周期、头像、坐标和事件。独立适配示例见 [PlayerInput.java](sdk/example/PlayerInput.java)。希望从创意直接制作 APK 时，可另用 creator-kit.zip，里面已带相同 AAR。
