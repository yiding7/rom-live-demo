# ROM Motion 0.3.0 · 内部试用

随包的 build/rom-motion-0.3.0.aar 由 sdk/rom-motion-0.3.0.sha256 校验。Windows x64 可在根目录执行 `.\tools\xeo.cmd check`，Mac 用 `bash tools/xeo.sh check`。面向 RK3588S、arm64-v8a、Camera2 外接 USB 摄像头，默认 1280×720、倒装 180°。示例使用 shared/sport/Sport.java，它负责权限后的采集、追踪状态、倒计时和结果页面，生命周期由 shared/game/Game.java 管理。离场暂停，返回重新确认。找人时显示镜像取景，锁定并校准后默认显示主玩家上半身，按 Menu 或点 View 切换头图和图标。仍不支持多路独立骨架或身份识别。

- **短时遮挡。** `Sport` 使用 SDK 0.3.0 的 `PlayerRecovery`。重写 `onTracking` 和 `onFrame` 时先调用父类，只有 `inputActive()` 为真才处理连续输入。HOLD 暂停计时和计分，只清空未完成的加入进度和待处理动作。同一 ID 在 800 ms 前恢复时保留已加入状态。在 `onRecovery(Motion.Frame baseline, boolean confirmed)` 中重建手部轨迹，不在该帧得分。`confirmed` 为真表示已完成重新确认，无需再次举手。新局另行清空加入状态。
- 图标模式关闭取景和头像。找人预览通过独立的 Motion.FramingPreview 回调显示，可能包含旁人，仅限本机临时显示，禁止保存或上传。公开接口签名见 api/Motion.java、api/MotionCamera.java 和 api/PlayerRecovery.java。不要重复编译它们。example/PlayerInput.java 展示单独接入，继承 Sport 后不要再打开第二个相机。
- 当前外壳启用 handArea、sports，关闭 face。Frame.lateral 是相对站立位置的横移量，以肩宽为单位，向玩家右边为正。drop 是相对躯干长度的下蹲幅度。关节坐标是转正后的未镜像坐标，左上为原点。无效点返回 NaN，须先检查分数和有效性。
- `Motion.PlayerView.UPPER_BODY` 对应 READY 帧的 `upperBody`（192×144），`HEAD` 对应 `portrait`（64×64），`OFF` 关闭图像。两种小图均未镜像，带归一化中心 x、y，用 `copyArgb(int[] dst)` 读取。无有效小图时为 null。锁定超时触发一次 `onPlayerLost(int playerId)`。接入回合与隐私约定见 game-guide.md。
- 动作包括 HAND_RAISE、HAND_TOUCH、SQUAT、MOVE_LEFT、MOVE_RIGHT、JUMP、BOWL_RELEASE、SHOT_RELEASE。HAND_TOUCH 需配置圆形目标。可选面部能力提供 MOUTH_OPEN、MOUTH_CLOSE、mouthOpenness 和三轴头姿。SDK 的保持与复位阈值不能等同于游戏主动加入动作。
- 本包使用预编译 AAR，无需重新训练模型或安装 NDK、CMake。未包含 Bullet、完整示例库、调试台、系统桌面源码或平台签名。运行时需目标板和已授权相机，普通 Android 手机未验证。
- 仅供获授权人员内部测试。AAR 含模型和原生运行库，字体许可在 shared/brand 内。对外分发前由平台负责人核实模型、运行库及品牌素材的许可。
