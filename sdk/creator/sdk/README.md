# ROM Motion 0.3.0 · 内部试用

随包的 build/rom-motion-0.3.0.aar 由 sdk/rom-motion-0.3.0.sha256 校验。Windows x64 可在根目录执行 `.\tools\xeo.cmd check`，Mac 用 `bash tools/xeo.sh check`。面向 RK3588S、arm64-v8a、Camera2 外接 USB 摄像头，默认 1280×720、倒装 180°。示例使用 shared/sport/Sport.java，它负责权限后的采集、追踪状态、倒计时和结果页面，生命周期由 shared/game/Game.java 管理。离场暂停，返回重新确认。找人时显示镜像取景，锁定并校准后默认显示主玩家上半身，按 Menu 或点 View 切换头图和图标。仍不支持多路独立骨架或身份识别。

- **短时遮挡。** `Sport` 使用 SDK 0.3.0 的 `PlayerRecovery`。重写 `onTracking` 和 `onFrame` 时先调用父类，只有 `inputActive()` 为真才处理连续输入。HOLD 暂停计时和计分，只清空未完成的加入进度和待处理动作。同一 ID 在 800 ms 前恢复时保留已加入状态。在 `onRecovery(Motion.Frame baseline, boolean confirmed)` 中重建手部轨迹，不在该帧得分。`confirmed` 为真表示已完成重新确认，无需再次举手。新局另行清空加入状态。
- 图标模式关闭头像，寻找玩家、校准和重新加入时仍显示实时取景。找人预览通过独立的 Motion.FramingPreview 回调显示，可能包含旁人，仅限本机临时显示，禁止保存或上传。公开接口签名见 api/Motion.java、api/MotionCamera.java 和 api/PlayerRecovery.java。不要重复编译它们。example/PlayerInput.java 展示单独接入，继承 Sport 后不要再打开第二个相机。
- 当前外壳启用 handArea、sports，关闭 face。Frame.lateral 是相对站立位置的横移量，以肩宽为单位，向玩家右边为正。drop 是相对躯干长度的下蹲幅度。关节坐标是转正后的未镜像坐标，左上为原点。无效点返回 NaN，须先检查分数和有效性。
- `Motion.PlayerView.UPPER_BODY` 对应 READY 帧的 `upperBody`（192×144），`HEAD` 对应 `portrait`（64×64），`OFF` 关闭图像。两种小图均未镜像，带归一化中心 x、y，用 `copyArgb(int[] dst)` 读取兼容尺寸。无有效小图时为 null。锁定超时触发一次 `onPlayerLost(int playerId)`。接入回合与隐私约定见 game-guide.md。
- 高清小窗使用 `pixelWidth` 和 `pixelHeight` 读取实际宽高，按两者乘积分配可复用的 `int[]`，调用 `copyDetailArgb(dst)`。720p 采集时头图为 128×128，上半身为 384×288。旧版 `copyArgb` 仍分别输出 64×64 和 192×144。显示尺寸可沿用原布局。
- 动作包括 HAND_RAISE、HAND_TOUCH、SQUAT、MOVE_LEFT、MOVE_RIGHT、JUMP、BOWL_RELEASE、SHOT_RELEASE。HAND_TOUCH 需配置圆形目标。可选面部能力提供 MOUTH_OPEN、MOUTH_CLOSE、mouthOpenness 和三轴头姿。SDK 的保持与复位阈值不能等同于游戏主动加入动作。
- 本包使用预编译 AAR，无需重新训练模型或安装 NDK、CMake。未包含 Bullet、完整示例库、调试台、系统桌面源码或平台签名。运行时需目标板和已授权相机，普通 Android 手机未验证。
- 仅供获授权人员内部测试。AAR 含模型和原生运行库，字体许可在 shared/brand 内。对外分发前由平台负责人核实模型、运行库及品牌素材的许可。

## 实时画面怎么取景和摆放

**先让玩家看清自己，再确认动作。** 找人和校准时用镜像预览保留完整视野，让玩家检查头脚是否入画。进入 `READY` 后，大多数需要举手确认、挥拍或投篮的游戏建议切到跟随主玩家的上半身小窗。把当前席位编号（如 P2）放在窗边，让玩家对照自己的脸、肩和手臂，确认轮到谁、举手是否到位。席位由游戏绑定，`playerId` 只标记当前跟踪，SDK 不做人脸身份识别。

**按玩法裁剪。** 游戏可在 SDK 返回的图像内选择显示范围，再等比缩放到目标窗口。确认动作时保留脸、双肩和动作涉及的手肘、手腕。试玩时举手过头、向两侧伸手，检查手腕是否出框。只需辨认当前玩家时可用头图。下表给出 16∶9 横屏的建议起点，尺寸只算画面，不含边框与编号。

| 场景 | SDK 输出（像素） | 1440×810 逻辑画布 | 1920×1080 屏幕（像素） |
| --- | --- | --- | --- |
| 找人、校准，完成后收起 | `FramingPreview` 最高 1280×720 | 384×216 | 512×288 |
| 确认动作、局内跟随 | `UPPER_BODY` 最高 384×288 | 216×162 | 288×216 |
| 只需核对席位 | `HEAD` 最高 128×128 | 72×72 | 96×96 |

**给玩法留出空间。** 优先把小窗和编号放在侧栏或空角。1080p 下，上半身画面建议不超过 320×240，其他分辨率等比缩放。检查角色移动、球路、目标刷新、按钮和触碰热区的完整范围。若有重叠，先移位，再缩小或收起。

**同一场景只显示一份实时画面。** 例如玩家已经在镜像画面里伸手碰气泡，直接在主画面标出席位和命中反馈即可，避免再叠加同一玩家的上半身小窗或实时头像。
