# 用 XEO 做第一款体感游戏

## 创作者自助打包

没有完整仓库的内部创作者可以使用 [XEO Creator Kit](creator/README.md)。在 Windows x64 或 Mac 上解压 creator-kit-0.3.0.zip，用 Codex 打开整个 `XEO-Creator-Kit-0.3.0`，直接描述游戏创意。项目自带 [AI 工作说明](creator/AGENTS.md.in)和 [Skill](creator/SKILL.md.in)。AI 负责检查环境、按需准备工具、制作游戏并生成 APK。首次下载可能需要本人确认 [Android SDK 许可](https://developer.android.com/studio/terms)。流程不涉及实机操作。

维护者在本仓库运行 `python3 -B sdk/creator/package.py`，生成 `build/creator-kit-0.3.0.zip` 和单独的 `build/sdk-0.3.0.zip`。文件名与解压目录使用[发行版本](creator/versions.json)，不再生成无版本号的副本。脚本使用固定 AAR 和文件清单，排除签名、缓存与其他作品。运行 `bash tests/console/creator-kit.sh` 可在已配置的 Mac 上验证解压、示例和新游戏打包、许可提示、归档校验与解压。压缩包含 SDK 模型和运行库，仅限获授权人员内部使用。

### Windows x64

在解压后的 XEO-Creator-Kit-0.3.0 目录打开 PowerShell。环境检查优先复用 Python 3.9+、JDK 21、Android SDK Platform 36.1 和 Build Tools 37.0.0。缺少的工具通过 prepare 放到项目的 `.local/toolchain`。自动下载使用 curl.exe 和 Windows PowerShell，下载后校验归档。提示 ANDROID_LICENSE_REQUIRED 时，只有本人同意许可后才能在 prepare 后追加 `--android-license-agreed`。

```powershell
.\tools\xeo.cmd check
.\tools\xeo.cmd prepare
.\tools\xeo.cmd test
.\tools\xeo.cmd deliver star-scoop
```

输出为 `build/xeo-star-scoop.apk` 和 `build/star-scoop-source.zip`。维护者可用 `python tests/console/portable-kit.py` 在已配置的开发机验证两个压缩包、示例编译、创建游戏、签名校验和许可检查。Windows 走 cmd 入口，Mac 调用同一 Python 构建逻辑。完整仓库的原生 SDK、Debug 和 Launcher 构建仍使用原有 Mac 工具链。

## 使用完整仓库

在打开本仓库的 Codex 会话中输入下面这句话即可开始。没有显示技能名时，可以直接让 AI 打开 [SKILL.md](skills/xeo-motion/SKILL.md) 按里面的步骤做。其他能读文件、执行构建的 AI 工具也可用同一份说明。

> 用 $xeo-motion 做一款叫 Echo Beat 的体感游戏。玩家举右手齐肩保持一秒加入，30 秒内每完成一次下蹲再起身得 1 分。画面里有一颗跟着身体起伏的星球。只用身体玩，最后显示成绩和再来一局。请帮我做封面、接入大厅、生成 APK，并告诉我怎么试玩。

这个 skill 在 ROM Live 工程内使用，配套 ROM Motion 0.3.0。它能创建新游戏、校验目录、接入大厅并调用仓库构建工具。单独复制技能目录不会带走 SDK、模型、Android 工具链或签名。没有板子也可以生成 APK，真人体验需另验。

## 先说清楚游戏卡片

下面的示例展示轮流游玩的两人游戏。游戏类型可多选，名称和人数会出现在大厅。

```json
{
  "id": "echo-beat",
  "name": "Echo Beat",
  "package": "echobeat",
  "activity": "EchoBeatGame",
  "icon": "echo-beat.jpg",
  "players": 2,
  "simultaneousPlayers": 1,
  "categories": ["Sports", "Action"]
}
```

| 字段 | 当前工程约定 |
| --- | --- |
| name | 目前只支持英文名，1～24 个字符，首字符为字母或数字。允许英文空格、数字、句点、撇号、感叹号和连字符。游戏内可见文案使用英文 |
| icon | 大厅横版封面位于 `shared/covers/<id>.jpg`。JPEG，建议 1600×900 或 1600×1000，最低宽 1152 且高 720，宽高比约 1.60～1.78。避免把文字贴在边缘。Android 图标从原图中心截取 720×720 并缩放为 192×192，主要形象放在中心安全区 |
| players | 单局最多几位真人，当前目录接受 1～4。单局菜单和实际轮次需要与此一致 |
| simultaneousPlayers | 同一时刻能玩的最多人数，1 到 players 之间。4 人轮流保龄填 1，4 人共同碰泡泡填 4。这个数字不代表 SDK 可同时跟踪四个人 |
| categories | 从 Party、Sports、Action 中选一个或多个，不重复且不支持自定义。All Games 和 My Apps 是大厅入口 |
| id、package、activity | 工程标识、Android 包名末段、入口类名，由创建脚本生成。改展示名时保留已有包名和签名以延续更新和存档 |

[目录文件](../games/catalog.json)由 [catalog.py](../shared/catalog.py) 校验。构建时从同一份数据生成大厅分类、名称、游戏入口和 Android 应用元数据。新增卡片或调整分类后重建 Launcher 和对应游戏。已有卡片的同包游戏安装、卸载时大厅自动更新可玩状态。此处约定属于 XEO 应用层，ROM Motion 的 AAR 只负责体感输入。

## 让玩家看得懂、碰得到

以下尺寸是本次采用的电视端设计起点，按 1440×810 逻辑画布等比缩放。尚需按实际观看距离、儿童身高和摄像头视角做试玩校验。

| 场景 | 建议下限或范围 | 1920×1080 对应值 |
| --- | --- | --- |
| 核心提示、比分 | 字号 32～48，短句、高对比，复杂背景加深色衬底 | 约 43～64 px |
| 常规说明 | 字号至少 24，把次要信息移到菜单 | 32 px |
| 鼠标和触屏按钮 | 有效热区至少 60×60，边缘间隔至少 16，焦点状态同时变化颜色和轮廓 | 80×80 px，间隔约 22 px |
| 手部触碰目标 | 建议直径至少画面高的 15%，有效热区边缘间距至少画面高的 8%，避免扩展判定区重叠 | 直径约 162 px，净间距约 86 px |
| 找人预览、上半身小窗、头图 | 分别从 384×216、216×162、72×72 开始，不含边框和编号 | 分别为 512×288、288×216、96×96 px |

**实时画面布局。** 进入找人和校准环节立即显示实时取景。需要单独确认加入动作时，在游戏中重写 `boolean joining()`，等待加入时返回 true。图标偏好只影响游玩头像。站立校准完成后，主体仍被可靠跟踪时，按玩法检查所需的关节，避免因无关关节缺失而暂停。失去有效输入先阻断动作和计分，220 毫秒后提示站位，连续 2 秒后显示全屏返回引导。就绪后，需确认动作的游戏建议跟随主玩家显示上半身，按需裁剪并保留脸、肩和手臂，旁边标出 P1、P2 等当前席位。小窗放在侧栏或空角，避开角色、球路、目标和交互热区。若玩家已在实时画面里直接与游戏元素互动，沿用主画面反馈，省去重复的小窗。详见 [SDK 取景和尺寸建议](README.md#实时画面怎么取景和摆放)。

- **一局一种主要操作。** 菜单可用手柄、鼠标或触屏。回合中尽量不用玩家拿起手柄再放下，有独立首页的游戏在对局或结算页按 Back 回到游戏首页并释放相机，再按 Back 回到大厅。直接进入玩法的游戏按一次 Back 回大厅。换人确认放在回合之间。
- **用游戏本身反馈。** 用角色、光圈、声音和命中特效提示玩家。在确实需要画骨架的玩法之外，隐藏关节点、置信度和姿态角，调试信息留在 Debug。
- **主动加入。** SDK 会先建立站立基线。游戏再提示“举右手齐肩保持 1 秒”，用进度环显示剩余时间。静止站立、偶发一次事件都不足以确认玩家意图。`HAND_RAISE` 的持续门槛和肩高要求与此不同。示例按连续帧读取右肩 6、右腕 10，分数均至少 0.5，腕不低于肩线，累计 1 秒。换人、失去 READY、掉点、时间回退或间隔达到 150 ms 时重计。只允许同一玩家过关，重新加入后再继续。
- **触碰判定接近视觉。** 目标圆半径按画面高度归一化，推荐从 0.075 开始。手部区域判定可开启 `handArea`。镜像时 x 只转换一次，进出目标使用不同阈值，避免连续刷分。
- **短时遮挡。** `Sport` 使用 SDK 0.3.0 的 `PlayerRecovery`。重写 `onTracking` 和 `onFrame` 时先调用父类，只有 `inputActive()` 为真才处理连续输入。HOLD 暂停计时和计分，只清空未完成的加入进度和待处理动作。同一 ID 在 800 ms 前恢复时保留已加入状态。在 `onRecovery(Motion.Frame baseline, boolean confirmed)` 中重建手部轨迹，不在该帧得分。`confirmed` 为真表示已完成重新确认，无需再次举手。新局另行清空加入状态。
- **实时头像。** 继承 `Sport` 的游戏可在 `configure()` 内设置 `playerBadge=true`，默认显示主玩家上半身，首页按 Menu 或点 View，可切换头图或图标。自定义接入时，用 `new Motion.Options(false,true,true,Motion.PlayerView.UPPER_BODY)` 读取 `Frame.upperBody`（192×144），用 `HEAD` 读取 `Frame.portrait`（64×64）。只对镜像显示做一次水平翻转，按 `Frame.playerId`、`timeNs` 和回合配对。上半身模式在手臂遮脸时继续刷新。短暂缺图或头图模式抬手遮脸时，界面可保留最近的有效头像至采集后 600 ms。进入 HOLD 时立即暂停输入，最多保留 220 ms，换人、锁定释放、暂停或关闭时立即清空。勿写盘或上传。收到 `onPlayerLost` 后提示返回，重新校准并确认再继续。
- **单人跟踪。** SDK 同时只提供一名主玩家的关节、动作和可选头像。找人时可通过 `Motion.FramingPreview` 临时显示低分辨率镜像取景，画面可能包含旁人，只限本机显示。SDK 不提供身份识别或多路独立骨架。轮流玩用 P1～P4 标记回合，换人清空旧头像并执行 `resetPlayer()`。多人同屏可采用共享区域得分，避免另开相机会话。

## 交付前检查

请 AI 验证加入动作被打断时不会开局，完成一次动作只加一次分，离开画面时计时暂停，换人不会沿用前一位的动作，结果页面可以再来，Back 逐层返回。示例脚本生成的是单人练习版，玩法、局数和美术仍需按创意实现。可用 [隔离构建测试](../tests/console/skill.sh)验证脚本和 Launcher 接入。
