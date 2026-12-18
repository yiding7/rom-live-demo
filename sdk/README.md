# ROM Motion Android SDK 0.3.0 · Developer Documentation

ROM Motion 将板端 USB 摄像头的画面转换成**一位主玩家的 17 个二维关节、连续控制量和 10 种动作事件**。Android 应用通过 `dev.romlive.motion` 包下的 [MotionCamera](java/MotionCamera.java) 管理采集，通过 [Motion.Listener](java/Motion.java) 接收结果。应用自行绘制场景、处理回合、计时、音效和计分，无需运行 Debug、Launcher 或显示相机预览。

[快速接入](#快速接入) · [生命周期与回调](#生命周期与回调) · [玩家跟踪](#玩家跟踪) · [骨骼与连续输入](#骨骼与连续输入) · [坐标与触碰](#坐标与触碰) · [动作事件](#动作事件) · [面部信号](#面部信号) · [游戏接入建议](#游戏接入建议) · [验证](#验证)

| 需要实现的交互 | 推荐接口 | 使用条件 |
| --- | --- | --- |
| 进入、暂停、换人 | `onTracking`、`resetPlayer()` | 仅在 `READY` 时使用输入。主动加入另做持续姿势确认 |
| 寻找玩家、短暂遮挡和重新加入 | `Motion.FramingPreview`、`PlayerRecovery` | [回合恢复](#短时遮挡与回合恢复)按需接入，取景画面不能参与计分 |
| 上半身、头图和离场提醒 | `Frame.upperBody`、`Frame.portrait`、`onPlayerLost` | [实时小窗](#实时头像和离场)按需开启，超时回调独立可用 |
| 飞船跟随、按身体位置换道 | `onFrame` 的 `lateral`、`drop` 或各关节坐标 | 每次有效推理更新，适合连续量和回中判断 |
| 举手、触碰、下蹲、左移、右移 | `onAction` | 默认启用。触碰需先注册目标，`handArea` 可扩展至估算的手部范围 |
| 跳跃、保龄挥臂、投篮出手 | `onAction` | 开启 `sports`。出手附带腕点、方向和力度 |
| 张嘴、闭嘴、嘴部开合度、三轴头姿 | `onAction`、`onFace` | 开启 `face`。只需粗略转头或眼线倾斜时可直接用 `Frame` |

**能力边界**　检测画面中可有多人，公开接口每次只跟踪一人。没有逐人独立骨架、身份识别、原始分辨率图像、手指关节、三维骨骼或真实球速。踢腿、出拳和舞蹈评分没有内置事件。若要自定义动作，可在游戏层组合关节轨迹、持续时间和复位条件。

## 快速接入

### 运行与打包条件

- 已验证组合为 Orange Pi 5B / RK3588S、Android 12、arm64-v8a、USB Host 口外接 Camera2 摄像头。最低 API 29。骨骼推理依赖兼容的 RKNN Runtime 和 NPU 驱动，当前没有通用 CPU 回退。
- 每次打开时选择首个 `EXTERNAL` 摄像头，固定请求 1280×720 的 `YUV_420_888`。不依赖固定 Camera ID 或设备节点。换板、系统、摄像头或 USB 口时按[兼容性说明](compatibility.md)复测。
- 接入已有 AAR 无需重新编译原生库。包内含 Java 类、JNI、RKNN 和 TensorFlow Lite 运行库、骨骼及面部模型、许可文件与 [ProGuard 规则](proguard.txt)。避免再次打包同名模型、类或原生库。当前为内部验证版，对外分发前请核实[骨骼模型与运行库](../docs/pose-v04.md)和[面部依赖](../docs/face-v07.md)的授权。

### Mac 与 Windows 共用发行包

从项目负责人或 [GitHub Releases](https://github.com/yiding7/rom-live-demo/releases) 获取发行包。macOS 和 Windows x64 共用以下文件。已有 Android 工程用 `sdk-0.3.0.zip`，希望直接制作游戏用 `creator-kit-0.3.0.zip`，创作包已包含 SDK。两个包都使用同一份 Android AAR。本次 0.3.0 构建的 AAR 哈希前缀为 `39911951`。此前的 `4374ca14` 支持回合恢复，取景为 320×180。旧版 `5a7dd5e4` 已支持找人预览，使用回合恢复需升级。旧包 `2dfba916` 已有上半身小窗，尚无找人预览。使用 `98285aab` 的项目可继续读取头图。接入上半身小窗时，Mac 和 Windows 都需同步更新 AAR 与校验文件。完整校验值见[锁定文件](rom-motion-0.3.0.sha256)。

更新已有 Creator Kit 时，先在新目录解压，保留旧工程、自己的游戏代码、封面、目录条目和本地签名。两个发行包的文件名和解压目录均带版本号。根目录的 `VERSION.txt` 记录 SDK 版本和 AAR 的 SHA-256，创作包还会列出 Creator Kit 版本。

### macOS 开发机

解压 `sdk-0.3.0.zip`，进入 `ROM-Motion-SDK-0.3.0`，运行 `bash sdk/verify-game.sh`。确认输出 `build/rom-motion-0.3.0.aar: OK` 后再将 AAR 复制到应用工程。

### Windows 开发机

解压 `sdk-0.3.0.zip` 后，在 ROM-Motion-SDK-0.3.0 目录运行 `.\sdk\verify-game.cmd` 校验 AAR。另可运行 `.\sdk\verify-game.cmd example`，使用 JDK 21 和 Android SDK Platform 36.1 编译 PlayerInput。示例会读取 JAVA_HOME 和 ANDROID_HOME，也可使用 Android Studio 默认安装目录。Mac 与 Windows 开发机共用同一份预编译 AAR，游戏仍在 Android 板端运行。使用 `creator-kit-0.3.0.zip` 自助制作游戏时已附带 AAR。

### 添加依赖

将已验证的 `rom-motion-0.3.0.aar` 放入 Android 应用模块的 `libs/`。以下为该模块 `build.gradle.kts` 的相关配置。已采用更高 Java 版本的项目可保留现有设置。

```kotlin
android {
    defaultConfig {
        minSdk = 29
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(files("libs/rom-motion-0.3.0.aar"))
}
```

[AAR 清单](AndroidManifest.xml)已声明 `android.permission.CAMERA`。检查应用合并后的清单，手工打包时自行加入该权限。宿主负责运行时授权。下例在应用的 `<application>` 中注册 `<activity android:name="demo.consumer.MotionActivity" android:screenOrientation="landscape" android:exported="false" />`，从应用内部启动即可。

### 最小可运行示例

将下面的代码保存为 `demo/consumer/MotionActivity.java`。授权后全身站在中央，等画面显示 READY，再做一次下蹲。站起后才能再次得分。这个示例用文字显示跟踪状态，便于检查接入。

```java
package demo.consumer;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import dev.romlive.motion.Motion;
import dev.romlive.motion.MotionCamera;

public final class MotionActivity extends Activity implements Motion.Listener {
    private MotionCamera camera;
    private TextView status;
    private boolean resumed;
    private int player, squats;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        status = new TextView(this);
        status.setTextSize(36);
        status.setText("Stand in the center");
        setContentView(status);
        camera = MotionCamera.create(this, false,
                new Motion.Options(false, true, false), this);
        camera.setTargets(new Motion.Target("A", .68f, .38f, .075f));
        if (!allowed()) requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }

    private boolean allowed() {
        return checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (allowed()) camera.start();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code != 1) return;
        if (!allowed()) status.setText("Allow camera access in Settings");
        else if (resumed) camera.start();
    }

    @Override public void onTracking(Motion.State state, int id, String reason) {
        player = state == Motion.State.READY ? id : 0;
        status.setText(state.name());
    }

    @Override public void onAction(Motion.Event e) {
        if (player == 0 || e.playerId != player) return;
        if (e.action == Motion.Action.SQUAT) status.setText("Squats " + (++squats));
        if (e.action == Motion.Action.HAND_TOUCH) status.setText("Hit " + e.targetId);
    }

    @Override public void onError(String reason) {
        player = 0;
        status.setText(reason);
    }

    @Override protected void onPause() {
        resumed = false;
        player = 0;
        camera.stop();
        super.onPause();
    }

    @Override protected void onDestroy() {
        camera.close();
        super.onDestroy();
    }
}
```

这里只注册了 A 的碰撞区域。SDK 不绘制目标，实际游戏需按[坐标与触碰](#坐标与触碰)把它画出来。已有游戏循环也可以参考[独立输入适配器 PlayerInput.java](example/PlayerInput.java)。

## 生命周期与回调

### 创建与选项

在 Android **主线程**创建实例、调用所有方法并处理回调。同一时刻只让一个应用持有相机。切换到游戏前先暂停调试台的采集。

- `MotionCamera.create(Context context, boolean inverted, Motion.Listener listener)` 使用 `new Motion.Options(false, false, false)`，保留 0.1 的五种基础动作和腕点触碰。
- `MotionCamera.create(Context context, boolean inverted, Motion.Options options, Motion.Listener listener)` 在创建时选择功能。当前板端使用 `inverted=false`。若原始画面上下颠倒，用 `true` 补偿 180°。此参数不控制镜像。
- `new Motion.Options(boolean face, boolean handArea, boolean sports)` 的三个同名字段均为只读。依次开启面部推理、手部区域触碰、运动事件。三者独立。运动游戏常用 `new Motion.Options(false, true, true)`，同时需要面部信号用 `new Motion.Options(true, true, true)`。更换选项时关闭旧实例再新建。

- 2026-12-16 的 0.2.0 构建增加第四个参数 `portrait`。例如 `new Motion.Options(false, true, true, true)` 同时启用手部区域、运动事件和头像。原有三参数构造方法默认关闭图像。第四个参数也可传入 `Motion.PlayerView.UPPER_BODY`、`HEAD` 或 `OFF`，每帧至多生成一张小图。

| MotionCamera 方法 | 行为与调用时机 |
| --- | --- |
| `void start()` | 有权限且在前台时打开相机，异步等待跟踪。运行中重复调用无效 |
| `void stop()` | 暂停采集，清除跟踪、动作历史和面部校零，保留目标配置。可再次启动 |
| `void close()` | 永久释放相机及推理资源，可重复关闭。关闭后再 `start()` 抛出 `IllegalStateException` |
| `void resetPlayer()` | 不关闭相机，清除当前玩家、基线和动作状态，忽略重置前已收到的旧结果，重新选人 |
| `void setTargets(Motion.Target... targets)` | 替换全部触碰目标并清除轨迹。无参数时清空目标 |
| `boolean calibrateFace()` | 在正面闭嘴状态设置嘴部与三个角度的零点，成功返回 `true` |
| `long processedFrames()` | 最近一次实际启动后消费的新鲜骨骼推理结果数，包含无人帧。停止后保留到下次启动 |

### Motion.Listener

以下方法均返回 `void`。只有 `onAction` 必须实现，纯连续控制也可给它空实现。其余方法有默认空实现。相机和推理在后台工作，主线程回调中只更新轻量状态。渲染在另一线程时用线程安全的快照或队列传递数据。

| 回调 | 何时收到 | 宿主应做什么 |
| --- | --- | --- |
| `onTracking(Motion.State state, int playerId, String reason)` | 跟踪状态变化时，初始 SEARCH 不保证收到回调 | 先更新玩家和可用性。`reason` 仅供诊断，逻辑使用枚举 |
| `onPlayerLost(int playerId)` | 已分配 ID 的锁定超时释放时一次，在 SEARCH 通知前 | 清空头像，暂停计分，提示该回合玩家返回。主动重置和停止不触发 |
| `onFrame(Motion.Frame frame)` | READY 主玩家有新鲜结果时 | 更新连续控制量。每个渲染帧未必都有新结果 |
| `onFace(Motion.Face face)` | 开启面部后，异步处理主玩家的脸部区域 | 按玩家、时间和字段有效性使用，可能无有效读数 |
| `onAction(Motion.Event event)` | 动作达到条件时发出一次 | 按事件、关卡阶段和玩家过滤，避免同一动作重复结算 |
| `onError(String reason)` | 采集或骨骼推理报错时，采集已停止 | 暂停游戏，排查权限、设备占用或驱动后再 `start()` |

同一次骨骼更新中先通知状态变化，再发 `onFrame`，随后可能有零到多个身体动作。面部有独立采样时间，嘴部事件可能先于对应的 `onFace`。不要依赖两个回调一一配对。所有 `timeNs` 以 `SystemClock.elapsedRealtimeNanos()` 为时基，单位纳秒。身体使用应用收到 YUV 图像的时间，面部使用采样时间。计时用相同时间轴，避免与墙钟、相机硬件时间或屏幕出光时间混算。

## 玩家跟踪

[跟踪器](../app/java/PlayerTracker.java)综合画面位置、有效关节、人体大小和前后帧匹配结果选择主玩家。让玩家站在画面中央、自然站直，确保头和双脚入镜。先建立站立参考，再让玩家主动确认加入游戏。

| Motion.State | 当前实现 | 游戏建议 |
| --- | --- | --- |
| `SEARCH` | 没有可靠锁定。首次寻找髋中心在画面中间一半、躯干至少占画面高度 10% 的完整候选人 | 清空旧玩家输入，提示站到中央 |
| `CANDIDATE` | 至少 10 个有效点，包含头部任一点、双肩、双髋、双踝。候选连续稳定约 500 ms 后分配 ID | 显示候选提示，暂不计分 |
| `CALIBRATING` | 双膝可见且角度均大于 145°，自然站稳至少 1 秒、至少 8 个样本。用中位数建立中心、肩宽、躯干长、髋高和膝角基线 | 先站直，移动过大或站姿中断会重计 |
| `READY` | 可以消费主玩家的帧和事件。允许手腕等局部关节暂时缺失 | 单独检查所需关节。确认参与意图后再开局 |
| `HOLD` | 匹配丢失、多人难区分，或约 150 ms 无新鲜结果时暂停。距上次可靠匹配不足 800 ms 时可能恢复原 ID，已有基线可直接恢复 READY | 暂停倒计时和计分，清空连续控制、保持进度、旧面部读数及未完成的动作 |

距上次可靠匹配达到 800 ms 会释放跟踪并回到 SEARCH。候选人还未分配 ID 时丢失可直接回到 SEARCH。状态可能跳转，别假设每次都会依次经过全部五种状态。**以状态决定是否可用**，释放时回调可能仍携带上一个 ID。`playerId` 只标识当前实例的一次锁定，不能跨重启识别人。轮流玩时将回合号和当前 ID 绑定，换人调用 `resetPlayer()` 并重新确认。

### 短时遮挡与回合恢复

0.3.0 新增可选的 [PlayerRecovery](java/PlayerRecovery.java)。每个回合用一个实例，在主线程按原顺序转交回调。原有监听器和相机重载仍可用。只替换 AAR 不会改变已有游戏自己的加入规则。完整示例见 [PlayerInput](example/PlayerInput.java)。

| 场景 | 游戏处理 |
| --- | --- |
| 初次 READY | 从第一帧开始收到 `ACTIVE`。需要举手加入的游戏自行检查首次加入，不把站立校准算作加入。 |
| HOLD | 立即暂停模拟、计时和得分，保留本局分数与已加入状态。清除待处理动作和未完成的加入进度。 |
| 原 ID 在 800 ms 前恢复 | `RESUMED` 只出现一帧。重新记录手腕等位置，时间增量置零。下一帧再挥拍、接球或计分。即使没有 HOLD 回调，间隔达到 150 ms 也会切断旧轨迹。 |
| 距上次可靠匹配达到 800 ms、换 ID 或保留本局暂停 | 停止输入并显示镜像取景。重新 READY 后，右腕 10 不低于右肩 6、两点分数均至少 0.5 持续 1 秒，或按 OK 调用 `confirm()`。确认帧为 `CONFIRMED`，与恢复帧一样只重建轨迹。 |
| 新局或轮流交接 | 调用 `reset()` 并配合相机的 `resetPlayer()`，清掉旧玩家的动作、图像和本局加入标记。 |

```java
final PlayerRecovery turn = new PlayerRecovery();
// onTracking(state, id, reason)
turn.onTracking(state, id);
// onPlayerLost(id)
turn.onPlayerLost(id);
// onFrame(frame)
PlayerRecovery.Step step = turn.onFrame(frame);
// onAction(event)
if (turn.allows(event)) handleAction(event);
```

把上面各行放到对应回调。渲染时用 `active()` 判断是否有可用玩家。仅在 `ACTIVE` 处理连续动作，遇到 `BLOCKED` 丢弃该帧。用 `needsConfirmation()` 显示返回提示，`progress()` 绘制举手进度。在相机停止前调用 `suspend()` 保留回合。跟踪 ID 只用于本次锁定，重新确认无法证明是原来的自然人。

### 实时头像和离场

找人预览独立于关节和动作。调用 `MotionCamera.create(context, inverted, options, listener, preview)` 可传入 `Motion.FramingPreview`，其他重载默认关闭。主线程在同帧动作处理完成后检查 `needed()`。仅在需要取景时返回 true，最多每秒 20 次通过 `onPreview(argb, width, height, timeNs)` 提供转正、去补边、未镜像的画面。720p 输入可返回 1280×720，未检测到人时也可显示。刚恢复预览时，已在推理中的帧可能仍为 320×180。其他采集尺寸使用宽 320 的兼容预览。始终按回调宽高分配和复用位图。此回调不能用于加入、计时或得分。

回调内用 `Bitmap.setPixels` 更新本地显示，返回后 SDK 清空复用数组。画面可能包含旁人，禁止保存和上传。游戏只做一次水平镜像，切换为头像、暂停、退出或断帧 250 毫秒时清空画面。XEO 图标模式只关闭头像。校准、加入和离场恢复时仍传预览回调。示例见 [FramingView](../shared/sport/FramingView.java)。

动作类游戏可按[取景和布局建议](#实时画面怎么取景和摆放)选择画面，在首页提供上半身、头图和图标三种选项。以下示例只在需要时创建一次目标数组。

```java
Motion.Options options = new Motion.Options(false, true, true, Motion.PlayerView.UPPER_BODY);
int[] pixels = new int[Motion.UpperBody.WIDTH * Motion.UpperBody.HEIGHT];
// onFrame(frame) 内先核对当前席位和 playerId，再复制 frame.upperBody
```

- 选择 `UPPER_BODY` 后，`frame.upperBody` 只在 READY 且裁剪可用时提供图像，原接口输出 192×144 的 ARGB 像素，`frame.portrait` 为空。用 `frame.upperBody.copyArgb(pixels)` 复制到复用数组。画面已转正且未镜像，显示时水平翻转一次。中心 `x`、`y` 按有效画面宽高归一化。
- 取景跟随双肩和髋部，手腕或肘部伸出时扩大，收手后平滑缩回。遮眼不会停止更新手臂画面。另一人的有效头部关键点进入窗口时该帧不返回图像。游戏应处理空值。初次锁定和校准仍需头脚入镜。
- 选择 `HEAD` 等同于旧版第四个参数传 `true`。选择 `OFF` 时两项图像字段均为空。切换模式时先释放上一会话，清空缓存并重新创建相机。主玩家跟踪、动作和离场事件独立于图像模式。

使用 [锁定文件](rom-motion-0.3.0.sha256) 对应的 AAR。2026-12-15 的 0.2.0 包未包含这组接口。SDK 只打开一次相机。需要画面时，在关闭 Image 前把同帧 720p 的有效 Y、U、V 平面复制到自有缓冲池，最多五份，共约 6.6 MiB。取景和头像都不需要时停止复制。模型的 640×640 输入和坐标约定保持不变。只有 READY 才可能收到头像。按当前锁定的原始检测和同帧双眼位置裁剪，双眼无效、越界或裁剪框中出现其他检测的头部关键点时，`frame.portrait` 为 `null`，可回退到图标。关闭功能也返回 `null`。

- `Motion.Portrait.SIZE` 为 64。以 `portrait.copyArgb(int[] dst)` 复制 4096 个按行排列的 ARGB 像素，可用 `bitmap.setPixels(dst, 0, 64, 0, 0, 64, 64)` 更新小图。720p 采集时从同一帧的原始像素裁剪。远距离人脸可用的像素仍受摄像头限制。
- 高清小窗使用 `pixelWidth` 和 `pixelHeight` 读取实际宽高，按两者乘积分配可复用的 `int[]`，调用 `copyDetailArgb(dst)`。720p 采集时头图为 128×128，上半身为 384×288。旧版 `copyArgb` 仍分别输出 64×64 和 192×144。显示尺寸可沿用原布局。
- `portrait.x`、`portrait.y` 是未镜像的裁剪中心，范围 0～1。所属帧的 `playerId` 和 `timeNs` 同时标识图像和骨骼。位置条可用双髋 11、12 的平均 x，镜像时取 `1 - x`，头像也仅水平翻转一次。
- 进入 HOLD 立即暂停输入与回合。XEO 游戏在同一锁定内遇到短暂缺图或头图模式下手臂遮脸时，只显示最近 600 ms 内的清晰头像。进入 HOLD 后最多延续 220 ms，换人、锁定释放、暂停或关闭时立即清空。显示缓冲不改变 SDK 回调或计分资格。锁定超时可能来自离场、遮挡、多人靠近或采集停顿，不能据此断言玩家已离开。收到 `onPlayerLost` 后等待重新校准和主动确认。不要将新 ID 自动归给原席位。
- 游戏应提供图标选项。头像仅在板端内存中使用，禁用、暂停、换人或结束时丢弃帧并清空图像，不写盘、不上传。[Sport](../shared/sport/Sport.java) 和 [PlayerRecovery](java/PlayerRecovery.java) 展示了选项、回合绑定和重新确认。

## 骨骼与连续输入

### Motion.Frame

`onFrame` 返回已平滑的主玩家快照。按 COCO 17 点顺序使用索引 0～16。左、右始终以**玩家自己的身体**为准，包括镜像显示时。

| 部位 | 左侧索引 | 右侧索引 | 典型用途 |
| --- | --- | --- | --- |
| 鼻尖 | 0（居中） | — | 配合双眼估算转头 |
| 眼 | 1 | 2 | 眼线倾斜、粗略头向 |
| 耳 | 3 | 4 | 辅助判断头部姿态 |
| 肩 | 5 | 6 | 举手基准、躯干稳定性 |
| 肘 | 7 | 8 | 前臂方向、出手姿势 |
| 腕 | 9 | 10 | 举手、扫过触点、控制光标 |
| 髋 | 11 | 12 | 左右移动、身体重心近似 |
| 膝 | 13 | 14 | 屈膝角、下蹲识别 |
| 踝 | 15 | 16 | 相对髋高、起跳与落地 |

| 字段或方法 | 类型 | 意义、单位与有效条件 |
| --- | --- | --- |
| `playerId` | `int` | 当前主玩家的锁定 ID |
| `timeNs` | `long` | 当前骨骼帧接收时间，单调纳秒 |
| `x(int joint)`、`y(int joint)` | `float` | 去掉模型补边后的归一化横纵坐标，有效点在 0～1 范围内，缺失为 `Float.NaN` |
| `score(int joint)` | `float` | 关节置信度 0～1。公开采集路径过滤低于 0.5 或画面外的点，缺失返回 0 |
| `lateral` | `float` | 髋中心相对站立中心的水平位移，单位为基线肩宽。玩家向右为正，向左为负，回中接近 0 |
| `drop` | `float` | 基线髋高减当前髋高，再除以基线躯干长度。髋高取双踝与双髋平均纵坐标之差。下蹲通常为正 |
| `headTurn` | `float` | 鼻尖相对双眼中点沿眼线的偏移，按半眼距归一化，限幅 −1～1。向玩家左侧为正，缺鼻点或眼线无效为 NaN |
| `eyeTiltDegrees` | `float` | 未镜像画面中眼线的倾斜角，单位为度，顺时针为正。双眼无效、次序异常或模型空间眼距小于 8 像素时为 NaN |

**如何读置信度**　`score(10) = 0.82` 描述模型对右腕定位的信号强弱，不能解释成“这次举手有 82% 的概率正确”。用到多个点时逐个检查 `score(i) >= 0.5f` 和坐标是否有限。无效时终止本次轨迹或保持计时，避免把 NaN 转成屏幕原点。可用关节数除以 17 得到这一帧的关节有效率，它和动作准确率、检测人数是不同指标。

`lateral` 与 `drop` 都是相对人体尺度的量，可能超出 −1～1。**两踝丢点时 `drop` 仍可能由上次坐标算出有限值**，控制角色高度前检查 11、12、15、16，判定屈膝时还要检查 13、14。只关心下蹲一次时优先用 `SQUAT`。粗略头向不需要开启人脸模型，`headTurn` 不提供角度或视线方向。

### 示例 · 右手齐肩保持一秒加入

`HAND_RAISE` 对高度和时长的要求与加入动作不同。这个示例仅用于首次加入。局内恢复交给 `PlayerRecovery`，避免重复要求举手。下面的类可直接作为 `Motion.Listener` 验证加入，或把相同逻辑合入已有监听器。每次进入 READY 后，右腕连续不低于右肩满一秒才调用一次 `joined.run()`。在主线程中传入开始倒计时的函数。若需要同一位玩家重新确认，可在新回合主动调用 `reset()`。

```java
package demo.consumer;

import dev.romlive.motion.Motion;

public final class JoinGate implements Motion.Listener {
    private final Runnable joined;
    private int player;
    private long since = -1, last = -1;
    private boolean confirmed;

    public JoinGate(Runnable joined) { this.joined = joined; }

    public void reset() {
        confirmed = false;
        since = last = -1;
    }

    @Override public void onTracking(Motion.State state, int id, String reason) {
        if (state != Motion.State.READY || player != id) reset();
        player = state == Motion.State.READY ? id : 0;
    }

    @Override public void onFrame(Motion.Frame f) {
        if (confirmed) return;
        if (player == 0 || f.playerId != player || f.score(6) < .5f ||
                f.score(10) < .5f || !(f.y(10) <= f.y(6))) {
            since = last = -1;
            return;
        }
        long t = f.timeNs;
        if (last < 0 || t <= last || t - last >= 150_000_000L) since = t;
        last = t;
        if (t - since >= 1_000_000_000L) {
            confirmed = true;
            joined.run();
        }
    }

    @Override public void onAction(Motion.Event event) {}
}
```

## 坐标与触碰

**坐标原点是转正、未镜像的有效图像左上角**，x 向画面右侧增大，y 向下增大。模型输入宽 640，720p 等比缩放后的有效高度为 360。SDK 已去掉上下补边并按有效宽高分别归一化。游戏无需再旋转或去补边。

设实际画面在绘制区域中的左上角为 `(left, top)`，缩放后的完整画面宽高为 `W, H`。等比适配时计入黑边，居中裁剪时偏移可以为负值。镜像只在显示与输入转换时做一次。

```text
screenX = left + (mirror ? 1 - x : x) * W
screenY = top + y * H
radiusPx = radius * H

u = (screenX - left) / W
targetX = mirror ? 1 - u : u
targetY = (screenY - top) / H
targetRadius = radiusPx / H
```

`new Motion.Target(String id, float x, float y, float radius)` 暴露以下只读字段。

| 字段 | 类型 | 约束 |
| --- | --- | --- |
| `id` | `String` | 非空且在本组中唯一，命中时通过 `Event.targetId` 返回 |
| `x`、`y` | `float` | 圆心在未镜像画面中的归一化坐标，均在 [0, 1] |
| `radius` | `float` | 圆半径，取值 (0, 1]，单位为**画面高度的比例** |

无效参数、重复 ID 或空目标元素会抛出 `IllegalArgumentException`。默认没有目标。只在目标集合变化时调用 `setTargets`，每帧设置会不断清空轨迹。

例如传入 `camera.setTargets(new Motion.Target("A", .68f, .38f, .075f), new Motion.Target("B", .32f, .38f, .075f))`。镜像铺满 1920×1080 时，A 显示在左侧约 (614, 410)，B 在右侧约 (1306, 410)，两者半径均为 81 px。玩家自己的右手仍是 `RIGHT` 和关节 10。

| `handArea` | 命中方式 | 注意事项 |
| --- | --- | --- |
| `false` | 同侧肩、腕有效时，检查相邻腕点连线和目标圆相交 | 适合精确腕点控制。手指已过圆边但腕未进入时可能不会触发 |
| `true` | 以腕为起点沿前臂向外延伸，取前臂长 55% 与躯干长 28% 中较小者，半径为躯干长 7.5%。检查当前手部范围和两端扫过的路径 | 肘无效时退化为腕周圆。适合挥手碰泡泡。手部范围由骨骼估算，无法区分手指 |

两种模式均为每只手和每个目标独立判定。先让腕点或手部边缘离圆心超过 1.3 倍目标半径，再进入或扫过。起始就在圆内不会触发。腕点缺失、相邻帧间隔达到 100 ms 或更换目标都会断开轨迹。移动目标若需每帧更新，建议游戏按 `onFrame` 自行跟踪相对运动。

## 动作事件

### Motion.Event

事件是满足判定条件时的一次通知。连续控制请读帧。同一帧可以触发多种动作，例如投篮也可能举手，两个手也可能同时扫过同一个目标。游戏应只订阅当前玩法需要的动作，并为同一件可收集物做一次性结算。

| 字段 | 类型 | 含义与缺省值 |
| --- | --- | --- |
| `action` | `Motion.Action` | 下表中的动作枚举 |
| `playerId`、`timeNs` | `int`、`long` | 触发者 ID 与触发样本的单调时间。持续动作给出达到条件的时间 |
| `hand` | `Motion.Hand` | 举手、触碰和两种出手为玩家自身的 `LEFT` 或 `RIGHT`。其余为 `NONE` |
| `targetId` | `String` | 仅 `HAND_TOUCH` 返回注册的目标 ID，其余为 `null` |
| `confidence` | `float` | 0～1，反映参与判定的输入质量，不能直接换算成动作准确率 |
| `x`、`y` | `float` | 仅两种出手有效，触发时对应腕点的未镜像归一化坐标。触碰位置不在事件中返回 |
| `direction` | `float` | 出手水平方向 −1～1，正值朝玩家右侧，综合腕相对肩的偏移及横向速度 |
| `strength` | `float` | 出手力度 0～1，由腕向上速度除以 5 后限幅。单位速度为每秒一个基线躯干长度 |

非出手事件的 `x`、`y`、`direction`、`strength` 均为 NaN。出手估计只描述二维画面内的动作，游戏自行映射瞄准、力度和弹道。

**置信度来源**　举手取同侧肩腕最低分，左右移动取双肩双髋最低分，下蹲再计入双膝双踝，跳跃取双髋双踝最低分，出手取同侧肩肘腕最低分。腕点触碰取前后两帧腕点最低分，手部模式还计入用于延伸的有效肘点。嘴部事件使用当前人脸存在分数。置信度不衡量姿势有多标准，也不代表手挥得多用力。

### 触发与复位

下列数值对应 0.3.0 实现，供调试和交互设计参考。公开 API 不提供修改这些阈值的开关。肩宽和躯干长度取自站立基线。

| Motion.Action | 触发条件 | 如何再次触发 |
| --- | --- | --- |
| `HAND_RAISE` 举手 | 腕高于同侧肩至少 0.25 个躯干长度，持续 250 ms | 放回肩线或以下，左右手独立 |
| `HAND_TOUCH` 挥手触碰 | 已注册目标，手从外部进入或扫过目标圆，相邻有效帧间隔小于 100 ms | 移出到 1.3 倍半径外再触碰，详见[坐标与触碰](#坐标与触碰) |
| `SQUAT` 下蹲 | `drop >= 0.25`，双膝角均比基线平均角至少小 25°，持续 120 ms | 起身至 `drop < 0.12`。正面拍摄时二维膝角受投影影响 |
| `MOVE_LEFT` 左移 | 玩家向左，`lateral <= -0.6`，肩中心同向偏移至少 0.4 个肩宽，持续 100 ms | 髋和肩中心距站立中线分别小于 0.25 和 0.35 个肩宽 |
| `MOVE_RIGHT` 右移 | 玩家向右，`lateral >= 0.6`，肩中心同向偏移至少 0.4 个肩宽，持续 100 ms | 与左移共用复位。直接从最左跨到最右可能不触发 |
| `MOUTH_OPEN` 张嘴 | 需 `face`。已确认闭嘴后，`mouthOpenness >= 0.45` 持续 100 ms | 先确认闭嘴 |
| `MOUTH_CLOSE` 闭嘴 | 需 `face`。已确认张嘴后，`mouthOpenness <= 0.20` 持续 120 ms | 先确认张嘴 |
| `JUMP` 跳跃 | 需 `sports`。站稳记录地面后，双踝各升高超过 0.075 个躯干长度且髋中心同步升高超过 0.085 | 双踝各自回到起跳高度附近，偏差小于 0.055 个躯干长度，再建立地面参考 |
| `BOWL_RELEASE` 保龄出手 | 需 `sports`。腕先低于肩超过 0.82 个躯干长度，850 ms 内挥至相对肩高 (−0.50, 0.30)，上升速度大于 0.72 | 重新做低位准备，再向上挥臂 |
| `SHOT_RELEASE` 投篮出手 | 需 `sports`。腕在相对肩高 (−0.38, 0.27)、高于肘且上升速度小于 1.3 时蓄势。1050 ms 内腕高于肩超过 0.34、仍高于肘，且上升速度大于 0.64 | 重新在肩附近做持球准备，再抬腕 |

两种出手的高度都以躯干长度为单位，腕高于肩为正。正常连续跟踪中，两只手与两种出手**共用大于 600 ms 的触发间隔**。一次出手清除两手蓄势。运动帧间隔达到 150 ms 时重置运动状态。进入 HOLD 也会清空运动历史、手部轨迹和未完成的保持计时，已触发的举手、下蹲和横移仍需回到复位姿态。具体实现见[基础动作](java/MotionProcessor.java)、[手部区域](../app/java/HandContact.java)和[运动事件](java/SportSignals.java)。

## 面部信号

开启 `face` 后，SDK 在 READY 时从后续 YUV 帧中裁取主玩家的面部区域并异步推理。两次请求至少间隔约 80 ms，忙时跳过。公开接口只返回 `Motion.Face` 数值和嘴部事件。低光照、距离远、遮挡和大角度侧脸都可能导致失效。

| Motion.Face 字段 | 类型 | 读法 |
| --- | --- | --- |
| `playerId`、`timeNs` | `int`、`long` | 采样所属主玩家和单调纳秒时间。与身体帧的时间可能不同 |
| `mouthOpenness` | `float` | 嘴部开合度 0～1。内唇间距按外眼角距离归一化、平滑，减去闭嘴参考值后除以 0.30 并截断。1 表示达到量程上限 |
| `headYaw` | `float` | 左右转头，玩家向左为正，向右为负，单位为度 |
| `headPitch` | `float` | 俯仰，抬头为正，低头为负，单位为度 |
| `headRoll` | `float` | 歪头，靠向玩家左肩为正，右肩为负，单位为度 |
| `score` | `float` | 人脸存在分数 0～1。面部模型通过至少 0.75 的分数及几何检查后才使用。无匹配样本为 0 |
| `assisted` | `boolean` | 为真时，仅 `headPitch` 是鼻尖和双耳辅助估计，其他轴和开合度无效。此时分数可为 0 |

- **有效性**　仅使用仍在 READY、玩家 ID 一致且距采样不超过 250 ms 的结果。每个数值分别用 `Float.isFinite` 检查。丢失人脸可能收到 NaN，也可能暂时没有回调，渲染循环需自行让旧值过期。缺失不能当成闭嘴或回正。
- **闭嘴校零**　让玩家正对镜头、自然闭嘴，确认有有效样本后调用 `camera.calibrateFace()`。已确认闭嘴且平滑后的唇距比不超过 0.09 时成功，当前唇距和三轴角度成为新参考。未开启面部、数据不足或仍在张嘴时返回 `false`。默认闭嘴参考为 0.015。离开 READY 或重新选人后需重新校零。
- **开合边界**　首次稳定状态只建立基线。开合度在 0.20 和 0.45 之间时不切换并中断候选计时。连续保持只产生一次事件。失去人脸不补发闭嘴，恢复时先静默确认状态。
- **抬头辅助**　面部失败时，用不超过 2 秒的有效参考和可靠鼻耳点估算 10°～70° 范围的抬头角。范围用于过滤，不能当成精度承诺。需要严格对齐嘴型和头姿时跳过辅助样本。详见[面部信号与验证](../docs/face-v07.md)。

## 游戏接入建议

1. **把进入和得分分开。** 站立只建立人体尺度，另用持续姿势确认意图。进入倒计时后清掉加入动作，避免举手加入同时触发一次奖励。非 READY 时停止推进计时和计分，回到游戏前再次确认玩家。
2. **按玩法选信号。** 连续换道用 `lateral` 配回中区和不同的进入、退出阈值。只关心一次侧移时用 `MOVE_LEFT` 或 `MOVE_RIGHT`。同一动作只选一种计分来源。对射门、出手等操作另设回合状态，球在空中时忽略新出手。
3. **照顾电视观看距离。** 局内尽量只用身体控制，保留 Back 退出。用大字和声画反馈表达命中，默认隐藏骨架及参数。触点直径建议从画面高度 15% 起，边缘净间隔至少 8%。先在实际站位验证儿童和成人能否触及。
4. **轮流玩法按席位绑定。** P1～P4 对应回合，换人重新锁定。头像只对应当前主玩家，不能用检测顺序猜身份。不要再开相机会话获取头像。现场画面留在板端，调试优先记录时间、状态、有效率和事件。
5. **分开管理平台与输入。** [XEO 游戏规范](game-guide.md)说明英文名称、封面、人数、分类、UI 尺寸和大厅接入。[运动游戏外壳](../shared/sport/Sport.java)提供回合实例。[xeo-motion Skill](skills/xeo-motion/SKILL.md)供需要 AI 辅助的仓库开发者使用。普通 Android 应用可以单独依赖 AAR。

### 实时画面怎么取景和摆放

**先让玩家看清自己，再确认动作。** 找人和校准时用镜像预览保留完整视野，让玩家检查头脚是否入画。进入 `READY` 后，大多数需要举手确认、挥拍或投篮的游戏建议切到跟随主玩家的上半身小窗。把当前席位编号（如 P2）放在窗边，让玩家对照自己的脸、肩和手臂，确认轮到谁、举手是否到位。席位由游戏绑定，`playerId` 只标记当前跟踪，SDK 不做人脸身份识别。

**按玩法裁剪。** 游戏可在 SDK 返回的图像内选择显示范围，再等比缩放到目标窗口。确认动作时保留脸、双肩和动作涉及的手肘、手腕。试玩时举手过头、向两侧伸手，检查手腕是否出框。只需辨认当前玩家时可用头图。下表给出 16∶9 横屏的建议起点，尺寸只算画面，不含边框与编号。

| 场景 | SDK 输出（像素） | 1440×810 逻辑画布 | 1920×1080 屏幕（像素） |
| --- | --- | --- | --- |
| 找人、校准，完成后收起 | `FramingPreview` 最高 1280×720 | 384×216 | 512×288 |
| 确认动作、局内跟随 | `UPPER_BODY` 最高 384×288 | 216×162 | 288×216 |
| 只需核对席位 | `HEAD` 最高 128×128 | 72×72 | 96×96 |

**给玩法留出空间。** 优先把小窗和编号放在侧栏或空角。1080p 下，上半身画面建议不超过 320×240，其他分辨率等比缩放。检查角色移动、球路、目标刷新、按钮和触碰热区的完整范围。若有重叠，先移位，再缩小或收起。

**同一场景只显示一份实时画面。** 例如玩家已经在镜像画面里伸手碰气泡，直接在主画面标出席位和命中反馈即可，避免再叠加同一玩家的上半身小窗或实时头像。

## 验证

### 构建与版本

当前联调组合为 ROM Motion SDK 0.3.0、ROM Live Debug 0.9.1、XEO Launcher 0.3.0，独立编号。Strike Club、Hoop Rush 和 X Dash 使用同一份 AAR。Debug 额外使用内部接口显示预览和诊断数据，游戏只依赖公开的 `MotionCamera`、`Motion`、`PlayerRecovery` 及其嵌套类型。内部验证版尚未承诺跨版本二进制兼容。

在 ROM Live 仓库根目录执行以下命令。已有验收包时直接校验。[构建脚本](build.sh)需要 Android SDK、NDK 和 CMake，详见[仓库构建说明](../README.md#构建和安装)。仅在维护 SDK 或缺少产物时重建，修改共享源码后需显式重建。

```sh
./sdk/verify-game.sh    # 校验 build/rom-motion-0.3.0.aar，缺少时会先构建
./tests/run.sh          # 主机合成动作、跟踪和几何等回归
```

当前 [SHA-256 锁定值](rom-motion-0.3.0.sha256) 为 `39911951c6e5bb3ea3d1bcd3d14a0d0561545917dccd81f9b160d1677d9f79d9`。重新打包可能改变校验值。保留已验收副本，SDK 变更单独运行 `./sdk/build.sh` 并回归，通过后再更新游戏依赖与校验值。

### 在 Debug 0.9.1 复查恢复

打开「恢复」，先用找人取景确认头脚入画，再切换上半身或头图。短时遮挡后查看自动恢复、首帧标记与拦截动作。超时后检查换锁编号，举右手 1 秒或按「确认返回」。自动恢复率只计算已经结束的中断，平均时间只计算自动恢复。日志标签为 `RomRecovery`。换锁只说明跟踪 ID 发生变化。

### 排查常见问题

| 现象 | 先检查 |
| --- | --- |
| `processedFrames()` 一直为零 | 前台权限、调试台是否占用相机、USB Host 和 720p YUV 支持，检查 `onError`。拔插后等系统重新枚举再启动 |
| 计数增长但没有 `onFrame` | 计数包含无人结果。检查状态，露出双膝和脚踝，靠近中央并让旁人分开。用 Debug 验证正立与镜像 |
| 人物移动方向反了 | 区分画面 x、玩家自身左右和 `lateral` 正负。检查是否把 x 镜像了两次 |
| 碰到没反应或计分多次 | 检查是否注册目标、半径是否按高度换算、是否每帧重设目标、帧间隔和手部选项。核对是否有两只手或多个事件同时命中 |
| 没有面部或运动事件 | 检查是否误用默认重载。人脸要先确认初始状态。面部推理异常可单独停止输出，检查 `RomFace` 日志，排除依赖问题后关闭并重建实例 |
| 想测帧率或延迟 | 分开统计推理结果数、READY 帧数、所需关节有效帧数和实际渲染帧数。接收时刻至回调时刻只覆盖部分管线 |

### 板端验证

先按[实机测试说明](../docs/pose-v05.md)安装已获相机权限的调试应用和同签名测试包。以下命令假定仅连接一台 USB 设备，会切换前台并暂时接管摄像头。

```sh
adb -d shell am instrument -w dev.romlive.debug.posecheck/demo.consumer.SdkCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.PoseCheck
adb -d shell am instrument -w dev.romlive.debug.posecheck/dev.romlive.debug.ControlsCheck
```

`SdkCheck` 使用公开接口验证无预览启停。`PoseCheck` 检查样图、NPU、跟踪和绘制。`ControlsCheck` 在暂停采集时注入合成关节验证控件和事件。核对 `summary=PASS`。真人另测动作正反例、遮挡、快速挥手、换人、前后台和连续多局，分别记录漏判、误触、重复计分和恢复时间。

**2026-12-16 · 0.3.0 主机回归**　覆盖 HOLD、无状态通知的断帧、149/150/799/800 ms 边界、换人、手势中断、手动确认与首帧事件过滤。新版尚未上板。

**2026-12-16 · 0.2.0 主机回归**　合成 RGB 与关节验证了颜色、方向、补边、检测排序变化、遮挡、超时通知和重返确认。板端测试包已编译，真人头像清晰度、同框重叠和性能待验。

**2026-12-15 · 0.2.0 记录**（旧 AAR 的 SHA-256 前缀为 `dcf9826c`）　两轮无预览启停分别处理 102、101 帧。合成动作、YUV 裁剪、300 帧回放、面部和控件回归通过。三款运动游戏通过模拟结算。此前连续启停与返回大厅测试第 17 轮发生板端冻结，原因待查，尚未完成 20 轮复测。真人运动识别精度和长期稳定性仍需验收，详见[版本记录](../README.md#版本与完成情况)。

### 2026-12-15 板端记录（0.1.0 历史基线）

在 Orange Pi 5B、Android 12、USB Camera 0 上，最终包通过两次无预览启停，分别读取 100、101 个推理结果。样图回放 300 次，233 帧达到 READY。控件测试在暂停摄像头时注入合成关节，屏幕和 RomEvent 均收到五类事件，关闭打印后未记录测试右手举起。独立示例已只用 Android 平台库和 AAR 内的 classes.jar 编译，尚未用外部游戏项目做完整构建。

| 历史构建 | SHA-256 |
| --- | --- |
| rom-motion-0.1.0.aar | `18c2489e0202c104cecf52fb53964e546a32bd5069b77e56d51f17a4aa5d23fa` |
| rom-live-debug.apk 0.6.1 | `0360044360e517acd1456df00e4c77917307b0ea228f00920f3c6a0e87ab35e7` |

构建产物位于本机 build 目录。重新打包可能改变校验值，接入游戏时保留验收过的 AAR 副本。
