---
name: xeo-motion
description: 在 ROM Live 仓库用 XEO 游戏外壳和 ROM Motion 0.3.0 把自然语言创意做成 Android 体感游戏，修改玩法、注册大厅封面或排查游戏接入。适用于没有开发经验的创作者。使用已有 SDK，模型训练与系统刷机不在此工作流内。
---

# XEO 体感游戏工作室

用创作者的语言沟通。先用一句话说出玩家要做什么、如何得分和什么时候结束。能从创意推断的细节直接给可试玩默认值。只在会改变玩法时追问，例如同时合作还是轮流比赛。把技术选择和命令留给自己执行。

## 从想法到游戏

1. 在项目根目录检查 `git status -sb`、`AGENTS.md`、`sdk/game-guide.md` 和 `sdk/README.md`。需要移植时读 `sdk/compatibility.md`。如果只收到这个 skill 而没有工程，请定位或请用户提供 ROM Live 仓库和已验证的 AAR。skill 不包含 RKNN 模型或密钥。
2. 用英文确定游戏名，明确每局总人数、同时玩的人数、类型、主要动作、误触复位、胜负、失去玩家后怎么继续。只需一个动作即可开玩的创意优先做完整短局。不要把骨骼点、坐标或概率当成默认游戏界面。
3. 检查 `games/catalog.json`，区分修改旧游戏和创建新游戏。新游戏先准备一张原创横版 JPEG 封面，主体留在中央，不能覆盖已有封面。只有创建新游戏才运行下面的命令。例子中的名字、分类与图片路径需按本次项目替换。

```sh
python3 -B sdk/skills/xeo-motion/scripts/create_game.py echo-beat --name "Echo Beat" --cover build/echo-beat.jpg --category Sports --category Action
```

脚本会创建 `games/echo-beat/java/EchoBeatGame.java`、复制封面并注册目录。生成的 30 秒下蹲游戏用于跑通流程。按创作者的玩法重做计分、场景、反馈、说明、人数和结算，不能把模板原样当作其他游戏交付。多轮换人参考 `games/hoop-rush/java/Hoops.java`，3D 参考 `games/x-dash/java/Dash.java`。新增游戏默认不链接 Bullet。

## 输入约定

- `shared/sport/Sport.java` 管理相机、倒计时、READY、暂停和回合。只使用 `dev.romlive.motion` 公开接口。通过 `Motion.Frame` 读取位置，通过 `Motion.Event` 处理一次性动作。让每次得分都能通过音效或场景变化被看见。
- 模板用右腕到肩高保持一秒确认参与。按玩家自身左右，用单调时间，候选人变化、离开 READY、缺点或帧间隔过长时取消保持。不要把 SDK 内部站立基线当成主动加入。镜像只在坐标映射做一次。完整一局尽量只需体感，保留 Back 退出。
- 当前版本只有一名主玩家。多人轮流必须重置跟踪再确认，不能把后一个人的动作或头像记到前一个人名下。可以做不区分身份的同屏协作，参考 Prism Party 独立的运动区域方案。需要头像和离场提醒时，在 configure() 中设置 playerBadge=true，保留图标选项。Frame.portrait 只对应当前 READY 主玩家。不能承诺同时独立骨架或识别人脸身份。不要把现场影像发给外部服务。
- **短时遮挡。** `Sport` 使用 SDK 0.3.0 的 `PlayerRecovery`。重写 `onTracking` 和 `onFrame` 时先调用父类，只有 `inputActive()` 为真才处理连续输入。HOLD 暂停计时和计分，只清空未完成的加入进度和待处理动作。同一 ID 在 800 ms 前恢复时保留已加入状态。在 `onRecovery(Motion.Frame baseline, boolean confirmed)` 中重建手部轨迹，不在该帧得分。`confirmed` 为真表示已完成重新确认，无需再次举手。新局另行清空加入状态。
- 改项目时保留用户其他文件、系统桌面和固定 SDK。游戏缺少必要能力时，说明具体缺口和能运行的范围，单独规划 SDK 升级。

## 验收和交付

从项目根目录运行 `./sdk/verify-game.sh`、`./tests/run.sh`、`./shared/build.sh echo-beat` 和 `./shared/build.sh launcher`，替换示例 ID。验证误触、重复计分、跟踪丢失、换人、结束、再来和 Back。只在用户授权时安装到指定 USB 板或打断前台，命令见 `docs/xeo.md`。桌面默认项保持原样。无设备时仍要做能做的构建和模拟测试。

交付时给出游戏入口、怎么玩、APK 位置、实际测试和仍需真人验证的动作。向非开发者解释明显限制，避免要求他们自行改代码。
