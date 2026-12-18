# XEO 体感游戏演示与 ROM Live 调试台

面向 Orange Pi 5B 的 Android 体感游戏原型。USB 摄像头直接接板，开发机负责编译和 USB ADB。小屏单独接入 Mac 时，参见 [XEO Eye 小屏指令](#xeo-eye-小屏指令)启动转发。[XEO 演示指南](docs/xeo.md)包含 24 个常规 APK 的安装和操作方法、SDK 版本、板端验证与待测项目。运行 `./shared/build.sh` 可构建全屏 Launcher、Prism Party、Strike Club、Hoop Rush、X Dash、Wind Whisper 和 Rom Blocks，并校验和复制 Everything Drums、Radio Fit、Float Friends、Half Duel、Juggle Pop!、Fruit Rush、Coast Rally、Pulse Punch、Angry Me、Bag Dodge、[Sky Gull](docs/xeo.md#sky-gull) 和[此前六款游戏](docs/xeo.md#fish-gates)的原签名包。运行 `./shared/build.sh all --tracked` 另生成[可并存的本地头像版](docs/xeo.md#本地头像版)，运行 `./shared/build.sh all --board` 生成 9 款独立板端版。

**XEO 0.3.0**　[Little X 与 X Dash](docs/x-dash.md) · [给游戏创作者的 SDK 指南](sdk/game-guide.md) · [AI 开发技能](sdk/skills/xeo-motion/SKILL.md) · [更换硬件和 Android 版本](sdk/compatibility.md)

## 版本与完成情况

2026-12-18 的 RC2 新增 [Rom Blocks](docs/xeo.md#rom-blocks) 0.3.0（© Quentin Liu）。随后接入 Max Gao 的 Fish Gates、[Sky Gull](docs/xeo.md#sky-gull) 和 Ken Liu 的 5 款作品。当前大厅可选 23 款游戏。

2026-12-18 的 [**v0.3.0-RC3**](docs/release.md) 合并小屏统一授权和 Radio Fit 前屈恢复修复。使用 **Launcher 0.3.0、Debug 0.9.1、ROM Motion SDK 0.3.0、Creator Kit 0.3.0**，小屏沿用 [**XEO Eye 0.1.0 LIVE CUBE**](#xeo-eye-小屏固件迭代)。首选的 23 款游戏中，Radio Fit LIVE 为 0.6.0、Juggle Pop! LIVE 为 0.9.0、Super Me 板端版为 0.3.1，其余 20 款为 0.3.0。17 款原签名游戏保留各自版本。从 RC2 升级时请同时覆盖安装大厅与首选游戏。各模块独立编号。下表按交付阶段列出当时搭配使用的版本，「—」表示该阶段尚无对应组件。

| **Launcher 版本** | **Debug 版本** | **SDK 版本** | **小屏固件版本** | **实现功能** | **完成情况** |
| :--- | :--- | :--- | :--- | :--- | :--- |
| — | [0.1.0](docs/environment.md#rom-live-debug-010-实测) | — | — | **相机采集。** 通过 Android Camera2 打开 USB 摄像头，同时输出预览和供分析的 YUV 图像。可切换 360p、720p、1080p、1200p，调整自动曝光目标，查看帧率、亮度和重复采样，支持暂停、恢复和重连。 | 四档均通过板端短测。预览约 60 FPS，亮度采样约 120 次/秒。此时尚未运行骨骼推理。 |
| — | [0.2.0](docs/environment.md#rom-live-debug-020-方向复测) | — | — | **横屏方向校正。** 抵消相机硬件抽象层（HAL）上报的 90° 旋转，保持画面比例。可独立切换水平镜像，对照预览与原始图像的方向。 | 四种旋转与镜像组合均已验证。解决人物横躺问题，固定安装时仍上下颠倒。 |
| — | [0.3.0](docs/environment.md#rom-live-debug-030-固定安装方向) | — | — | **倒装补偿。** 针对最终安装方向，预览先抵消 90° 旋转，再转 180°，最后水平镜像，让玩家像照镜子一样操作。保留原始相机数据。 | 720p 实测原始图像到预览的变换为旋转 180° 后水平镜像。0.5.0 真人复测确认正立。 |
| — | [0.4.0](docs/pose-v04.md) | — | — | **静态骨骼自检。** 在板端神经网络处理器（NPU）上用 RKNN 运行固定样图，检测人框、绘制每人 17 个关键点，检查关节分数和位置，统计推理与解码耗时。 | 冷启动和返回相机后各通过 300/300 次。固定图中检出 3 人，共 51 个关键点，其中 41 个有效。 |
| — | [0.5.0](docs/pose-v05.md) | — | — | **实时骨骼。** 将相机帧转正、缩放、补边后送入模型。预览叠加人框、关节点、连线和可选分数。忙时优先处理新帧，超过 150 ms 隐藏过期骨架。相机设备错误 4 最多自动重试两次。 | 720p 连续复测 10 分钟，预览 59.97 FPS，推理 46.56 次/秒，回调至绘制前 P95 为 47 ms。六项真人基础跟随检查通过，多人同框时观察到换色。 |
| — | [0.6.0](docs/pose-v06.md) | — | — | **锁定主玩家。** 全身稳定入镜约 0.5 秒后，主玩家固定为绿色 P1，旁人为蓝色。站立约 1 秒校准肩宽、躯干长度、髋高和膝角。平滑关节抖动，遮挡时暂停输出，失去可靠匹配 0.8 秒后重新选人。 | 合成跟踪、样图换序、颜色和控件回归通过。多人穿行、遮挡与重入时能否持续跟对同一人，仍待真人专项验收。 |
| — | 0.6.1 | [0.1.0](sdk/README.md) | — | **动作事件和游戏接入。** 支持举手、挥手触碰、下蹲、左移、右移。可逐项筛选，在界面和日志打印。提供左右转头趋势和眼线倾斜角。游戏可通过 Android 库（AAR）直接接收跟踪状态、关节和事件，无需显示相机预览。 | 五类合成动作、打印开关、两轮无预览启停、样图及控件回归通过。独立接入示例已编译。真人动作准确率、头向和完整游戏集成待验。 |
| — | [0.7.0](docs/face-v07.md) | 0.1.0（沿用） | — | **调试端面部识别。** 锁定主玩家后用 468 个面部关键点估算嘴部开合度和左右转头、抬头低头、歪头角度。支持正脸闭嘴校零。张嘴、闭嘴分别触发一次事件，可独立筛选。 | 已上板。合成开合与三轴角度、样图 50/50、模拟预览、实机方向及控件回归通过。真人开合误触、角度偏差和全身站位的有效距离待验。 |
| — | [0.7.1](docs/face-v07.md#抬头与触碰修正) | 0.1.0（沿用） | — | **抬头和手部触碰。** 面部推理失败时换范围重试，满足条件时短时用鼻尖和双耳估算抬头角。A、B 按手部估计范围和扫过轨迹判定，预览标出触碰区域。 | 已上板。主机合成轨迹和俯仰辅助、板端样图重试、双腕在圈外时 A/B 命中及控件回归通过。抬头可用范围和触碰手感待真人复测。 |
| [0.1.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | — | **首版游戏大厅与运动接入。** 全屏启动、X 动画、分类浏览、鼠标、触屏和手柄导航、应用管理及操作音效。首批游戏为 Prism Party、Strike Club、Hoop Rush 和 Sky Dash。SDK 新增嘴部事件、开合度、三轴头姿、手部范围触碰、跳跃、保龄出手和投篮出手。回调提供横向偏移、下蹲幅度、出手方向与力度。调试台可筛选十类事件。 | 合成动作、两轮无预览启停、面部样图、300 帧回放和控件回归通过。三款运动游戏完成板端模拟结算。相机启停与返回大厅连续通过 16 轮，第 17 轮板端冻结，原因待查。 |
| **[0.2.0](docs/xeo.md)** | **0.8.0** | **[0.2.0](sdk/README.md)** | — | **XEO 视觉和游戏创作。** 大厅改用紫色星轨背景，支持游戏名称、封面、总人数、同时游玩人数和多分类。Sky Dash 升级为 X Dash，新增 Little X 待机、转身和跟随视角。两款球类游戏更新材质与光照。提供 AI 游戏开发技能。 | 五个 APK 已上板。三款运动游戏合成输入结算通过，短时渲染采样约 52～60 FPS。新游戏及双分类大厅隔离构建通过。未重跑完整 20 轮。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#实时头像和离场) | — | **12 月 16 日同版本更新。** 大厅顶部横向导航、悬浮 Little X、可选主玩家头像与锁定超时通知，收录 Everything Drums。 | 主机回归、六个 APK 打包和 Little X 离屏渲染通过。本轮未连接板，实机启动、相机负载和真人重入待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#windows-开发机) | — | **2026-12-16 同版本更新。** 新增 Windows x64 开发入口，交付 [SDK 和 Creator Kit](sdk/game-guide.md#windows-x64) 两个压缩包。创作包共用跨平台编译和签名脚本。AGENTS.md 要求每次更新登记版本与内容。 | macOS 解压、SDK 示例编译、两款游戏签名打包、许可和损坏文件检查通过。Windows 原生命令与首次自动安装待实测。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | — | **2026-12-16 同版本上板。** Orange Pi 5B 更新 Launcher、Debug 和四款原有游戏，新增 Everything Drums。五款游戏均为 0.2.0，保留系统默认桌面 Launcher3。 | 七个 APK 的 SHA-256 与本地一致。五款游戏均从大厅打开首页并按 Back 返回。板端报告 0 台相机，实时头像、离场提醒、重入及演奏待接摄像头验证。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#windows-开发机) | — | **2026-12-16 同版本更新。** 收录 [Radio Fit 0.5.0](docs/xeo.md#radio-fit) 原签名 APK，在 All Games 和 Sports 提供单人入口。确认 Mac 与 Windows 共用同一份 SDK 和同一份 Creator Kit。 | 原包签名、对齐、封面、入口和演示包一致性校验通过。Radio Fit 未上板，联网行为与真人体验待验。 |
| 0.2.0 | 0.8.0 | [0.2.0](sdk/README.md#mac-与-windows-共用发行包) | — | **2026-12-16 同版本更新。** SDK 和 Creator Kit 的发行包改为 `sdk-0.2.0.zip` 和 `creator-kit-0.2.0.zip`。解压目录同步带版本，`VERSION.txt` 记录版本和 AAR 校验值。 | macOS 验证两个发行包的目录、版本和 AAR 一致性，SDK 示例编译与创作包隔离打包通过。Windows 原生命令待实测。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | — | **2026-12-16 同版本更新。** 新增[发布文件构建](#准备-github-release)，按实际版本输出 Launcher、五款 0.2.0 游戏、Radio Fit 0.5.0、SDK 和 [Creator Kit 0.2.0](sdk/creator/README.md)。同步两份 README 和飞书接入指南。 | 主机回归、macOS 双包隔离测试、七个 APK 的签名和对齐、九个文件的 SHA-256 校验通过。Windows 原生命令与本批实机运行未复测。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#实时头像和离场) | — | **2026-12-16 同版本更新。** 新增 Float Friends 0.2.0，登记三款作品的知识产权归属。Prism Party 复用镜像帧跟踪主玩家，为三款原签名作品另建本地头像版。七款游戏共用主玩家头像和位置条，Creator Kit 0.2.0 的 Star Scoop 示例同步启用头像。 | 主机合成回归、八个常规 APK、三个独立头像版、macOS SDK 和 Creator Kit 隔离验证通过。板端报告 0 台相机，启动、真人追踪和多人滤镜负载待验证。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#实时头像和离场) | — | **2026-12-16 同版本更新。** 收录 Half Duel 0.2.0 和 Juggle Pop! 0.7.0，登记权利人。游戏和 Creator Kit 0.2.0 改善短时遮挡下的头像显示。Hoop Rush 更新篮球、球网和出手碰撞音效。Strike Club 调整速度、摩擦和侧旋，增加滚动、入沟和撞瓶音效。 | 通过四种帧率的合成遮挡与换人回归。十个常规 APK、四款头像版和两个开发包均已校验。板端三款运动游戏模拟结算通过，两款新游戏已从大厅打开并返回。巡检时 USB 调试中断，真人遮挡、出手和听感待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#实时头像和离场) | — | **2026-12-16 同版本更新。** 三款自研运动游戏和四款本地头像版默认显示 192×144 上半身实时小窗，首页可选头图或图标。SDK 和 Creator Kit 0.2.0 同步加入 `PlayerView.UPPER_BODY`，AAR 校验值以 `2dfba916` 开头。 | 七款上板并核对安装包。合成遮眼、伸腕、同框排除、旧接口兼容和板端镜像、换人测试通过。Radio Fit 实机 25 秒记录 1,234 帧，无缺图或过期。真人投篮时的取景和清晰度待反馈。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 表情眼 | **2026-12-16 同版本更新。** Hoop Rush 0.2.0 可通过 USB 控制 [XEO Eye 0.1.0](docs/xeo-eye.md) 表情眼，新增 ESP32-C3 固件、Mac 更新与恢复工具。 | 原固件备份恢复、重新刷入、Mac 串口 20 次重连和 200 次跟随通过，固件报告 30 FPS。主机回归、游戏上板和无小屏三人 66 次模拟投篮通过。待验实物显示、板端直连、真人反馈和相机并发长测。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 CUBE | **2026-12-16 同版本更新。** [XEO Eye 0.1.0 CUBE](docs/xeo-eye.md) 按 Rom Cube 末页重绘八种状态，新增演示轮播、二维注视、进度与纪录数值，保留 Hoop Rush 0.2.0 协议。 | 上版备份、新固件刷写回读、主机回归、八状态及五种事件、20 次串口重连和 200 次跟随通过。各状态采样 30 FPS。待验实体观感、BOOT 按键和 Orange Pi 直连。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 CUBE | **2026-12-16 同版本更新。** 收录 [Fruit Rush 0.2.0](docs/xeo.md#fruit-rush) 原签名 APK，在 All Games 和 Action 提供单人入口，大厅标注 © Camilla Xue。 | 主机回归和 Launcher 构建通过。已核对原包 SHA-256、签名、16 KB 对齐、启动入口、人数、分类及封面。板端启动、返回和真人挥手待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** [XEO Eye 0.1.0 LIVE CUBE](#xeo-eye-小屏指令) 区分八种状态，大厅浏览、进游戏感谢、共同游玩、单局结束庆祝。接入四款自研游戏 0.2.0 和四款本地头像版（Everything Drums、Float Friends 0.2.0，Radio Fit 0.5.0，Juggle Pop! 0.7.0），支持 Mac 双 USB 转发。 | 旧版备份、免按键刷写回读、主机回归、实屏八状态、20 次重连和 200 次跟随通过。大厅和八款游戏已上板并核对安装时哈希。Mac 转发实测大厅、Juggle Pop! 进退和 Hoop Rush 三人 66 次合成出手结算。直连授权、其余玩法结算和真人观感待验。配网和支付缺业务事件。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md#实时头像和离场) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** SDK 和 Creator Kit 0.2.0 新增可选找人预览，AAR 校验值以 `5a7dd5e4` 开头。Strike Club、Hoop Rush、X Dash、Everything Drums、Float Friends、Fruit Rush 0.2.0、Radio Fit 0.5.0 和 [Juggle Pop! LIVE 0.8.0](docs/xeo.md#juggle-pop) 在校准前显示镜像画面。Juggle Pop! 保留 0.7.0 原包，LIVE 版在 USB 短暂遮挡时暂停并保留本局。 | 板端 15 个安装包与本地哈希一致。主机回归、Creator Kit 隔离构建、五款 LIVE 版校验、Juggle Pop! 两种模式板端合成遮挡、换人、一次确认和镜像测试通过。七款已授权游戏实机预览、返回和相机释放通过。Fruit Rush LIVE 待相机授权，真人追踪、遮挡及接球待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** 收录 [Coast Rally 0.2.0](docs/xeo.md#coast-rally) 原包及本地 LIVE 版，在 All Games 和 Sports 提供单人网球入口，署名 © Camilla Xue。Creator Kit 0.2.0 保留游戏 ID 和包名。 | 主机回归、Launcher 构建、六款 LIVE 版校验及 Juggle Pop! 遮挡回归通过。核对原包哈希、签名、16 KB 对齐、封面、人数和分类。Coast Rally 的实机启动、挥拍和遮挡恢复待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** SDK 0.2.0 提供上半身小窗、找人取景和镜像帧接入，补充可复用的头像与玩家会话状态。 | 主机合成裁剪、取景和跟踪测试通过。现场表现见后续游戏记录。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** Hoop Rush、Strike Club 0.2.0 更新物理反馈和运动音效。 | 主机物理回归通过，真人投篮与保龄球手感待验。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.2.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** Half Duel 0.2.0 仅保留新版原签名 APK（SHA-256 前缀 <code>c8ff9fc6</code>），© Hope Zhou。 | 签名、入口、版本、双人元数据、封面及哈希已核对。新版未上板。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.3.0](sdk/README.md#短时遮挡与回合恢复) | 0.1.0 LIVE CUBE | **2026-12-16 SDK 升级。** 新增公开的 PlayerRecovery，支持同一玩家在短暂遮挡后恢复、超时确认和首帧事件过滤，Creator Kit 0.2.0 同步锁定 AAR `4374ca14`。 | 主机回归、AAR 校验、Debug 构建、Mac 独立示例和创作包测试通过。新版未上板。 |
| [0.2.0](docs/xeo.md) | 0.8.0 | [0.3.0](sdk/README.md#短时遮挡与回合恢复) | 0.1.0 LIVE CUBE | **2026-12-16 同版本接入。** Sport、PlayerSession、Creator Kit 0.2.0 示例与模板共用恢复策略。Juggle Pop! 0.8.0、Coast Rally 和 Fruit Rush 0.2.0 的 LIVE 版保留已加入回合并切断旧轨迹。 | 主机合成测试、Juggle Pop! 两种玩法、两款原包的模拟回调、六款 LIVE 构建与引用检查、创作包独立构建及 14 个发布文件的校验通过。未连接板端，实际挥拍、切水果与接球待验。 |
| [0.2.0](docs/xeo.md) | [0.9.0](#跟踪恢复调试) | [0.3.0](sdk/README.md) | 0.1.0 LIVE CUBE | **2026-12-16 调试台升级。** 恢复页显示中断时长、自动恢复、超时、换锁、首帧和拦截统计，可切换找人取景、上半身和头图。 | 主机计数回归通过。Orange Pi 暂停模式合成验证了三个选项、头图和上半身裁剪、500 ms 恢复、超时和清零。未采集真人画面。 |
| [0.2.0](docs/xeo.md) | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** [Hoop Rush 与 Strike Club 0.2.0 改用 11 个实录片段](docs/xeo.md#实录来源和音频排查)。大厅、游戏外壳、Creator Kit 0.2.0 共用预加载、持续混音和限幅。 | 主机 160 次密集触发、循环淡出和跳转尾音通过。板端更新两款游戏和大厅，快速导航复测欠载 0 次。系统 A2DP 线程曾阻塞 755 ms，球场实机听感待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [v0.8.0-RC4](#准备-github-release)。** 沿用 RC3 的发布主版本，分目录输出常规 APK、SDK、Creator Kit 0.2.0、XEO Eye 0.1.0 固件、仓库源码与内部测试包。 | 16 个标准文件和 7 个内部测试文件校验通过。SDK 重建哈希一致。板端 66 次投篮、80 次保龄球通过，倒瓶补音由 10 次减至 1 次。非增量安装已恢复[重启](docs/environment.md#2026-12-16-安装期间重启)后不可用的保龄球。板端发出 BROWSE 和 IDLE，未枚举小屏，无直连握手证据。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [RC4 同版本整理](#准备-github-release)。** Launcher、XEO Eye 0.1.0 固件、SDK、Creator Kit 0.2.0 和源码 ZIP 保留在根目录，17 个游戏 APK 统一放入 `games/`，Debug 保留在 `extras/`。 | 根目录清单校验 23 个文件通过，除更新的源码 ZIP 外，22 个产物与整理前逐一比对一致。本次未改运行逻辑，未重测硬件。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 同版本更新。** 新增 [XEO Eye 0.1.0 USB 检查命令速查](firmware/README.md)，区分串口权限、游戏回包和下载模式。 | 已核对脚本、命令语法和文档链接。此前实机快速检查、下载模式和原厂应用摘要读取通过。本次仅更新文档，未重启或刷写小屏，XEO 直连回包待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [v0.2.0-RC5](#准备-github-release)。** 新增 [Pulse Punch 0.2.0](docs/xeo.md#pulse-punch) 原版和 LIVE 版，署名 © Aldis Kong。Creator Kit 0.2.0 保留游戏 ID 和包名。XEO Eye 固件沿用 0.1.0。同步生成 games.zip 和 extras.zip。 | 主机回归、原签名和封面比对、七款 LIVE 版引用检查、发布清单及 ZIP 内容校验通过。板端启动、真人击打和音画同步待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 同版本实机更新。** 经 Orange Pi USB 为尾号 `61:0C` 的小屏免按键刷入 [XEO Eye 0.1.0 LIVE CUBE](firmware/README.md)，镜像 SHA-256 前缀 `2592cf26`。 | 已校验该屏 4 MiB 原厂备份。刷写后 397,056 字节逐字节回读一致。板端串口握手及浏览、游戏、待机回包通过，均为 30 FPS。大厅已请求 Android USB 权限，授权和应用直连回包待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [v0.2.0-RC5](#准备-github-release) 同版本重建。** 收录 William Wang 的 [Angry Me 0.2.0](docs/xeo.md#angry-me) 源码和原签名 APK，新增 Action 和 Party 入口。Creator Kit 0.2.0 保留游戏 ID 和包名，XEO Eye 仍为 0.1.0。 | 原包验签、资源比对、源码独立构建和主机回归通过。板端已从大厅启动、切换按键模式、起飞、扇翼并返回。板端未识别到相机，体感和头像拍摄待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [X Dash 0.2.0](docs/x-dash.md) 同版本更新。** Little X 恢复弯顶和侧面能量核，无手脚，前进时轻微漂浮。大厅封面同步更新。前进速度从 6～12 提升至 7.5～15 米/秒。 | 主机回归、30/60/120 FPS 避障、OpenGL ES 3 离屏渲染和 APK 构建通过。此次单独输出 X Dash 和 Launcher，已上板的 RC5 保持不变。新造型的板端帧率和真人操作待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [v0.2.0-RC5](#准备-github-release) 同版本更新。** 收录新版 [X Dash 0.2.0](docs/x-dash.md) 和配套大厅封面，更新游戏与源码 ZIP，补齐小屏固件迭代记录。 | 两个 APK 的签名、16 KB 对齐、封面和 28 项发布清单校验通过。其余 19 个游戏 APK 和小屏固件未变。新版 X Dash 和大厅尚未上板。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 同版本文档更新。** [SDK](sdk/README.md#实时画面怎么取景和摆放)、[游戏指南](sdk/game-guide.md#让玩家看得懂碰得到)、Creator Kit 0.2.0 和飞书开发者文档补充实时画面的取景、席位编号、建议尺寸和避让规则。游戏已合成实时画面时省去重复小窗。 | 飞书修订版 114 已回读。尺寸比例、链接、SDK 与创作包试打包校验通过。未改 AAR 或 RC5，电视观看距离和真人动作可见性待试玩验证。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 [v0.2.0-RC5](#准备-github-release) 同版本上板。** Orange Pi 5B 覆盖更新 X Dash 0.2.0 和配套大厅，其余 19 个游戏包已是最新版。共 13 款游戏，另有 7 个 LIVE 版。Radio Fit 为 0.5.0，Juggle Pop! 原版为 0.7.0、LIVE 版为 0.8.0，其余均为 0.2.0。 | 20 个游戏包和大厅的 SHA-256、启动入口均与 RC5 一致。大厅与 X Dash 冷启动、Back 返回大厅通过，默认桌面仍为 Launcher3。板端识别到 0 台相机，真人体感待验。其余游戏未逐一启动，小屏未复测。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-16 同版本精简板端安装。** Orange Pi 5B 保留 [7 款 LIVE 版](docs/xeo.md#本地头像版)（Radio Fit 0.5.0、Juggle Pop! 0.8.0，其余 0.2.0）及 6 款单版本游戏 0.2.0。用 `pm uninstall -k` 卸载对应的 7 个原版，保留其数据和缓存。RC5 发布包未变。 | 已核对大厅与 13 款游戏的 SHA-256 和启动入口。实机逐张检查 All Games，13 张卡片均显示 **Play**，其中 7 张标注 **LIVE**，无重复或 **Coming Soon**。默认桌面仍为 Launcher3。未逐款试玩或验证原版数据恢复，板端未识别到相机，真人体感待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本上板。** 新增 [Bag Dodge 0.2.0](docs/xeo.md#bag-dodge) 原包及 LIVE 版（© Leo Yan）、[Wind Whisper 0.2.0《风语者·关山》](docs/xeo.md#wind-whisper) 体感与触屏三幕。新安装方向关闭倒装补偿，保留镜像。更新四款既有自研游戏、八款 LIVE 版及 Half Duel、Angry Me 板端版。沿用固定 AAR 和 Creator Kit 0.2.0。 | 主机回归、签名、八款 LIVE 引用及 macOS Creator Kit 隔离构建通过。大厅、Debug 与大厅首选的 15 个游戏 APK 已核对板端哈希。大厅显示两款新游戏，射箭触屏三箭命中进入风谷。Bag Dodge LIVE 实机预览和 Angry Me 板端版相机启停已确认。实机对比见[方向复测](docs/xeo.md#相机安装方向)。方向对比期间未进入 READY。Bag Dodge 取景后出现一次外接相机服务退出及错误 4，随后系统相机重连。真人操作、逐款预览和稳定性待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本署名更新。** [Wind Whisper 0.2.0](docs/xeo.md#wind-whisper) 的大厅卡片、游戏首页与作品清单署名 © Oscar Xu。 | 目录回归、Launcher 和游戏构建及 APK 署名检查通过。署名版未重新上板。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本上板。** 更新大厅和 Wind Whisper 0.2.0 的 Oscar Xu 署名版。[Half Duel 0.2.0 板端版](docs/xeo.md#half-duel) 三种同屏玩法分别保存两侧锁定与校准，短时遮挡自动恢复，超时只需离场方重新确认。保留创作者原包。 | 主机回归、固定 AAR、八款 LIVE 检查和板端三种玩法合成双人回归通过。大厅、Debug 和大厅首选的 15 款游戏均核对 SHA-256。新版 Half Duel 实机冷启动，相机连续连接 24 秒，Back 返回大厅后释放。真人双人长局与外接相机稳定性待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本更新。** 15 款游戏更新[校准取景与站位提示](docs/xeo.md#校准与站位提示)。图标模式也显示校准画面。有效输入中断先提示，持续 2 秒再全屏引导。Half Duel 两侧独立恢复窗口从 800 毫秒延长到 2 秒。同步 Creator Kit 0.2.0。Radio Fit 0.5.0、Juggle Pop! LIVE 0.8.0，其余板端游戏 0.2.0。 | 主机回归、固定 AAR、创作包和模板隔离构建、八款 LIVE 引用检查通过。大厅、Debug 和 15 款首选游戏的板端 SHA-256 已核对。15 款游戏逐款实测相机启停，13 款记录到取景绘制，射箭覆盖三种头像设置。Half Duel 三种玩法通过合成头腿出框、分侧提示和超时恢复测试。真人长局、距离提示准确性和逐款离场体验待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本更新。** 大厅和 15 款游戏降低共用提示音的音高与峰值，X 开场两圈旋转配合轻柔掠过声与收尾和弦。Launcher 新增[原创循环配乐《Violet Drift》](docs/xeo.md#大厅配乐与操作音)，音乐和操作音独立开关。Creator Kit 0.2.0，Radio Fit 0.5.0、Juggle Pop! LIVE 0.8.0，其余游戏 0.2.0。 | 主机回归、开场音时序与峰值、40 秒循环与淡入淡出、固定 AAR、模板与创作包隔离构建、八款 LIVE 校验通过。已核对 16 个 APK 的音频资源。ADB 未发现板子，本轮未上板，实机切换和扬声器听感待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本开场预览。** [大厅和游戏共用片头](docs/xeo.md#大厅配乐与操作音)旋转后停稳 1.25 秒，背景粒子继续漂移。Half Duel 0.2.0 板端版静态停留同样时长。调整板端测试等待时间，更新取景控件测试调用。 | 1080p 60 帧离线预览核对连续 75 帧标志静止。主机回归、固定 AAR、Launcher、Wind Whisper 0.2.0、Fruit Rush LIVE 0.2.0、Half Duel 板端版与测试包构建通过。其余游戏未重新构建，板端启动及声画同步待验。 |
| 0.2.0 | 0.9.0 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 同版本更新。** 为大厅首选的 15 款游戏增加[校准站位框](docs/xeo.md#校准与站位提示)，缩小单人取景窗，压暗周边并保留游戏场景。Prism Party 直接叠加引导，Half Duel 两侧独立显示。同步 Creator Kit 0.2.0。Radio Fit 0.5.0、Juggle Pop! LIVE 0.8.0，其余游戏 0.2.0。 | 主机回归、合成取景绘制、固定 AAR、创作包与模板隔离构建、八款 LIVE 引用检查通过。Launcher、15 款游戏及测试包已构建，逐包核对站位框与更新包摘要。未上板，实机布局、低光可读性和真人校准待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-17 [v0.3.0-RC1](docs/release.md)。** 收录新游戏、音效与配乐、片头、校准与双人恢复。Launcher、Creator Kit 和 13 款首选游戏升级到 0.3.0，Radio Fit LIVE 0.6.0、Juggle Pop! LIVE 0.9.0。Debug 更新相机方向默认值。保留 SDK AAR、小屏固件和十款原签名包。 | 主机回归、模板及创作包隔离构建通过。完整包包含 27 个 APK、分包、源码、固件、开发包、首选安装清单和 SHA-256。板端升级、音画同步、低光校准和真人双人长局待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** 接入 Quentin Liu 的 [Rom Blocks](docs/xeo.md#rom-blocks) 0.3.0，保留原封面和节拍玩法，在举手加入时显示实时取景，休息后按相机帧时间判断恢复。大厅增加第 16 款游戏。 | 主机回归、游戏与大厅构建通过。16 款首选游戏、Launcher、Debug 共 18 个 APK 的签名、对齐、版本和入口已核对。Orange Pi 5B 已安装全部 18 个 APK，逐包 SHA-256 一致。大厅署名、启动和 Back 返回通过，系统桌面保留 Launcher3。系统未检测到摄像头，实机校准、真人动作及听感待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** 新增 [Fish Gates](docs/xeo.md#fish-gates)（Max Gao）、XEO Super Me、XEO Beat、XEO Drift、XEO Freeze、XEO Mochi（Ken Liu）。保留六个 0.2.0 原签名包，新增 0.3.0 独立板端版。 | 主机回归、原包签名与资源、板端包链接和大厅 22 项目录检查通过。Orange Pi 5B 已安装六款游戏和新版大厅，7 个 APK 的 SHA-256 一致。实机后台读取大厅目录并加载六个入口类，署名和首选包正确。未逐款完成菜单往返，未检测到相机，真人动作、相机方向和听感待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本替换。** [Super Me](docs/xeo.md#ken-liu-的五款游戏)（Ken Liu）更新为 Ink 版。新原包 0.2.0 使用 `supermeink`，板端 0.3.0 保留 `superme.board` 包名，沿用原卡位和署名，更新封面及入口。 | 主机回归、签名、资源、SDK 链接和 22 张大厅封面检查通过。Orange Pi 5B 覆盖升级后游戏与大厅 SHA-256 一致，UID 与首次安装时间不变。实测卡片署名、冷启动、从大厅启动及片头期间 Back 返回。未检测到相机，真人动作、方向与听感待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** 新增 Max Gao 的 [Sky Gull](docs/xeo.md#sky-gull)，保留原签名 0.2.0 APK 和素材，从源码构建 0.3.0 板端版，举手加入时持续显示取景。 | 主机回归、资源与签名检查通过。Orange Pi 5B 已安装游戏和新版大厅，两个 APK 的 SHA-256 与本地一致。后台核对第 23 张卡片、署名、分类与入口类。未检测到摄像头，真人拍翼和取景待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本实机排查。** [开发者选项切换 OTG 模式](docs/environment.md#2026-12-18-摄像头与-otg-模式)后相机所在 USB 总线被注销。将控制器临时恢复为 Host，未改持久设置。 | DCXIN 以 5000 Mb/s 重新上线。Debug 720p 预览约 60 FPS，Super Me Ink 0.3.0 实测帧计数持续增长，返回桌面后无相机占用。重启后状态、长期稳定性和真人玩法待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** [高清取景](docs/xeo.md#校准与站位提示)沿用 720p 采集，SDK 和 Creator Kit 0.3.0 锁定 AAR `39911951`。校准预览和 Super Me Ink 板端版 0.3.0 镜像最高 1280×720，头像和上半身最高 128×128、384×288。骨骼输入及旧版小图接口不变。 | 主机回归、创作包、APK 链接与板端合成图通过。22 款大厅首选游戏已覆盖安装，板端 SHA-256 均与本地一致。Half Duel 沿用独立双人板端版。实机抽查 Angry Me、Wind Whisper、X Dash 和 Super Me。后者界面约 60 FPS，镜像约 15.5 FPS。Debug 只验证构建，远距离人脸观感及逐款真人回合待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** 按大厅顺序整理[23 款游戏及署名](docs/xeo.md#游戏列表与作者署名)。Wind Whisper 0.3.0 回合中出箭后按一次 Back 保存最高分并返回大厅，保留正常结算和配装编辑返回。 | 主机回归和大厅构建通过。板端触屏出箭复现旧版需按两次，覆盖安装后首次 Back 即返回，APK 摘要一致。实机记录确认 Strike Club 遥控器 Back、Hoop Rush 菜单 Esc 回到大厅。23 款均有退出到大厅的系统记录，未逐款验证所有回合状态。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本更新。** [分层返回](docs/xeo.md#大厅操作)覆盖 21 款有独立首页的游戏，包括 Radio Fit LIVE 0.6.0、Juggle Pop! LIVE 0.9.0 和其余 19 款 0.3.0。对局和结算先回游戏首页，再回大厅，取代上一条 Wind Whisper 的退出逻辑。Super Me Ink、Angry Me 保持直接返回。Creator Kit 0.3.0 同步。 | 21 个更新包已安装并与本地 SHA-256 一致。23 款均实测相机开启和 Back 路径，21 款在首页已释放相机。Wind Whisper 触屏出箭、返回和重开通过。主机回归、创作包隔离构建、Half Duel 三种玩法合成回归、X Dash 模拟结算返回通过。其余游戏的完整结算流程未逐款验证。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 [v0.3.0-RC2](docs/release.md)。** 更新 Ken Liu 的 [Super Me Ink](docs/xeo.md#ken-liu-的五款游戏)，原签名包仍为 0.2.0（SHA-256 前缀 `2cf4bb8a`），板端版升至 0.3.1。新增体感菜单与排名，Back 从对局和结算回到体感首页，再回大厅。其余组件同版本更新，含 Creator Kit 0.3.0、Radio Fit LIVE 0.6.0、Juggle Pop! LIVE 0.9.0 和 20 款 0.3.0。 | 主机回归、创作包隔离构建、Super Me 720p 合成画面和模拟对局返回通过。板端大厅、Debug 及 23 款游戏覆盖更新并核验 SHA-256，相机权限与 AppOps 均允许。23 款均从大厅启动、取得相机并按 Back 返回，退出后相机空闲。真人全程、双人长局和小屏重连待测。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本修复，RC2 归档之后。** [Radio Fit LIVE 0.6.0](docs/xeo.md#radio-fit) 低头前屈时，短暂遮挡或渲染等帧不再立即取消加入。保留节拍与校准，恢复首帧只重建计时。原包 0.5.0 和固定 SDK 不变。 | 主机回归和 APK 链接校验通过。板端 Easy 合成前屈复现旧版 HOLD 清空加入，修复后 799 ms 恢复、800 ms 超时、换人确认与手动暂停均通过。已覆盖安装并核对 SHA-256，实机取景和两级 Back 通过。真人深前屈及整曲待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本文档更新。** 整理 [RC4 至 v0.3.0-RC2 发行说明](docs/release-notes-rc4-to-v0.3.0-rc2.md)，单列 RC2 归档后的 Radio Fit LIVE 0.6.0 修复。 | 已核对历史游戏清单、作者署名及 RC5、RC1、RC2 的 SDK 和固件摘要。未改动发行包。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 同版本修复，RC2 归档之后。** [XEO Eye 直连](docs/xeo-eye.md#日常使用)由 Launcher 统一管理，22 款游戏通过同签名服务传送场景，不再各自申请小屏 USB 权限。Half Duel 独立实现未改。含 Radio Fit LIVE 0.6.0、Juggle Pop! LIVE 0.9.0、Super Me 0.3.1、其余接入游戏 0.3.0，Creator Kit 0.3.0 同步。 | 主机回归、创作包隔离构建及 APK 链接检查通过。板端已核对大厅与 22 个更新包的 SHA-256。23 款逐一启动、返回，无新增系统授权窗口。22 款有开场回包，Rom Blocks 相机与小屏并发通过。沿用当前大厅 USB 授权，重启后首次授权、物理热插拔与长局待验。 |
| 0.3.0 | 0.9.1 | 0.3.0 | 0.1.0 LIVE CUBE | **2026-12-18 [v0.3.0-RC3](docs/release.md)。** 同版本重建，将 XEO Eye 的 Launcher 统一授权和 Radio Fit LIVE 0.6.0 前屈恢复修复纳入完整包。Creator Kit 0.3.0 同步更新。Juggle Pop! LIVE 0.9.0、Super Me 板端版 0.3.1、其余 20 款首选游戏 0.3.0。 | 主机回归、创作包隔离构建和板端修复验证通过。23 款均已从大厅启动并返回，无新增权限弹窗，22 款有小屏开场回包。Radio Fit 使用合成前屈检查。真人整曲、双人长局、冷启动首次 USB 授权与热插拔待验。 |

### XEO Eye 小屏固件迭代

2026-12-16 的三版固件均使用 **0.1.0**。可按设备握手标识和合并镜像 SHA-256 前八位区分。RC5 随包提供 `xeo-eye-0.1.0-merged.bin`，对应 **LIVE CUBE**。

| 迭代 | 合并镜像（字节） | SHA-256 前缀 | 功能与验证 |
| --- | ---: | --- | --- |
| [表情眼](docs/xeo-eye.md#2026-12-16-首版验证记录) | 375,696 | `78457fbb` | 接入 Hoop Rush 跟随和得分反馈。已验证原厂备份恢复、重复事件去重和失联重连。 |
| [CUBE](docs/xeo-eye.md#2026-12-16-rom-cube-同版本更新) | 395,072 | `192cd6fb` | 重绘八种状态，加入轮播、二维注视和数值显示。实机串口通过八状态与五种事件测试。 |
| [LIVE CUBE](docs/xeo-eye.md#2026-12-16-live-cube-同版本更新) | 397,056 | `2592cf26` | 大厅浏览、进游戏感谢、共同游玩和结算庆祝随游戏切换。已验证 Mac 双 USB 转发及 Hoop Rush 合成对局。 |

**Orange Pi 直连进度**　LIVE CUBE 经板端 USB 免按键刷写，整份镜像回读一致。板端串口握手通过，浏览、游戏和待机均回报 30 FPS。修复版已验证由大厅统一访问 USB 和跨游戏直连回包。物理热插拔恢复待验证。详见[小屏指令](#xeo-eye-小屏指令)。

### 23 款游戏完成情况

| 游戏 | 玩法 | 已验证与待验证 |
| --- | --- | --- |
| Prism Party | 1～4 人共享镜像，12 种滤镜，默认手动切换，可开 15 秒轮播。包含碰泡泡、颜色触碰和舞蹈定格三个团队挑战 | 已验证相机接入和泡泡模式。逐项滤镜、轮播及多人误触待复测 |
| Strike Club | 1～4 人轮流进行十瓶保龄球，支持全中、补中、第十局奖励球及并列排名 | 满分 300、全补中 150 和四人 80 次模拟出手通过。真人挥臂与瞄准待验 |
| Hoop Rush | 1～3 人轮流投篮，每人 60 秒，最后 15 秒每球 3 分，支持压哨球、命中数、出手数和连中记录 | 三人 66 次模拟出手及并列结算通过。真人出手灵敏度待验 |
| [X Dash](docs/x-dash.md) | 单人三跑道，侧移换道、跳矮栏、蹲避高门、收集金币，三颗心和本机最高分 | 新版弯顶、转身和漂浮已离屏验证。提速后的真人跳蹲与避障时机待验 |
| [Everything Drums](docs/xeo.md#everything-drums) · © Yong Liu | 单人自由演奏，在 Party 分类选择游戏 | 已校验原签名、入口和封面，板端已从大厅启动并返回，真人演奏待验 |
| [Radio Fit](docs/xeo.md#radio-fit) · © Allen Wang | Sports 分类的单人游戏 | LIVE 0.6.0 已上板，Easy 合成前屈及短时遮挡恢复通过，真人整曲待验 |
| [Float Friends](docs/xeo.md#float-friends) · © Simon Wei | 单人拍气球，在 Party 分类选择游戏 | 原包签名、入口、单人元数据和封面已核对，头像版已从大厅启动并返回 |
| [Half Duel](docs/xeo.md#half-duel) · © Hope Zhou | 双人同屏对战，Party 和 Action 分类 | 0.3.0 板端版保留独立双人相机，两侧分别锁定、校准和恢复 |
| [Juggle Pop!](docs/xeo.md#juggle-pop) · © Allen Wang | 单人杂耍，Party 分类 | 0.7.0 原包与 0.9.0 LIVE 版可并存。此前 0.8.0 的两种模式均通过板端合成遮挡、恢复和换人测试。真人接球待验 |
| [Fruit Rush](docs/xeo.md#fruit-rush) · © Camilla Xue | Action 分类，单人限时 60 秒挥手切水果 | 0.2.0 原包及 LIVE 版已上板。LIVE 首页和返回通过，首次开局需允许相机，真人体验待验 |
| [Coast Rally](docs/xeo.md#coast-rally) · © Camilla Xue | Sports 分类，单人网球对战电脑，先得 7 分获胜 | 0.2.0 原包和 LIVE 版已校验，板端启动、相机和返回通过，真人对局待验 |
| [Pulse Punch](docs/xeo.md#pulse-punch) · © Aldis Kong | Sports 和 Action 分类，单人随音乐节拍用左右手击靶 | 0.2.0 原包和 LIVE 版已校验，板端启动、相机和返回通过，真人击靶待验 |
| [Angry Me](docs/xeo.md#angry-me) · © William Wang | Action 和 Party 分类，单人展臂起飞，向下扇翼控制高度，三次机会内击落紫毛怪 | 0.2.0 原包已上板，按键模式通过，真人动作待验 |
| [Bag Dodge](docs/xeo.md#bag-dodge) · © Leo Yan | Sports 单人躲沙包，举手加入，左右闪避 | 原包、LIVE 版和入口已核对，板端正装参数与取景绘制通过。真人闪避待验 |
| [Wind Whisper](docs/xeo.md#wind-whisper) · © Oscar Xu | 《风语者·关山》，拉弓射靶、风谷三波、守城首领战 | 合成通关和失败分支、实机触屏靶场通过。体感瞄准及平衡待验 |
| [Rom Blocks](docs/xeo.md#rom-blocks) · © Quentin Liu | 单人节拍落块，侧移、转向和快速落块，消行升级 | 主机合成输入已覆盖移动、单手旋转、遮挡、双手落块、休息恢复、计分和重开。实机已从大厅启动并返回，真人节奏与手势待验 |
| [Fish Gates](docs/xeo.md#fish-gates) · © Max Gao | 单人或两人轮流，左右移动选闸，下蹲开闸，站起关闸 | 0.3.0 板端版已安装并校验，真人动作待验 |
| [Super Me](docs/xeo.md#ken-liu-的五款游戏) · © Ken Liu | Ink 版，体感菜单、单人漫画风格挑战和本地排名 | 0.3.1 板端版，720p 镜像和分层返回通过，真人动作待验 |
| [XEO Beat](docs/xeo.md#ken-liu-的五款游戏) · © Ken Liu | 单人跟随左右提示踩拍击鼓 | 0.3.0 板端版已安装并校验，真人动作待验 |
| [XEO Drift](docs/xeo.md#ken-liu-的五款游戏) · © Ken Liu | 单人左右移动，穿过绿色赛道门 | 0.3.0 板端版已安装并校验，真人动作待验 |
| [XEO Freeze](docs/xeo.md#ken-liu-的五款游戏) · © Ken Liu | 单人模仿企鹅姿势并保持 1 秒 | 0.3.0 板端版已安装并校验，真人动作待验 |
| [XEO Mochi](docs/xeo.md#ken-liu-的五款游戏) · © Ken Liu | 单人双手分别控制两个碗接麻薯 | 0.3.0 板端版已安装并校验，真人动作待验 |
| [Sky Gull](docs/xeo.md#sky-gull) · © Max Gao | 单人拍翼飞行，每穿过一道障碍得 1 分 | 主机合成动作、计分、碰撞和重开通过，真人拍翼待验 |

[游戏列表与作者署名](docs/xeo.md#游戏列表与作者署名)按大厅顺序列出全部 23 款游戏。17 款创作者原包保持原样。Launcher 优先启动 9 款 `.board` 版及 8 款 `.tracked` 版。当前安装方向请使用[板端构建](docs/xeo.md#相机安装方向)。

**阶段结论**　三款运动游戏通过固定版本 AAR 的[公开接口](sdk/README.md)读取主玩家动作。Prism Party 复用同一路镜像画面跟踪主玩家，用运动区域做多人共同互动。

**提交定位**　0.1.0 至 0.3.0 依据实机记录整理。独立代码提交依次为 0.4.0 `0acda50`、0.5.0 `6855d14`、0.6.0 `d3b59a7`、0.6.1 与 SDK 0.1.0 `fc8617b`。Debug 0.7.1 见 `60dfd99`，Debug 0.8.0 与 SDK 0.2.0 见 `0b60821`，首版大厅联调见 `f64ee0d`，XEO 0.2.0 见 `538f30a`。

### SDK 的五种基础身体动作怎样触发

只有完成站立校准、处于 `READY` 的主玩家能触发动作。每次满足条件只发一次，复位后才可再次触发。左右按玩家自身判断。躯干长度取双肩中点到双髋中点的距离，髋高取双髋中点到双踝中点的垂直距离。以下为 [SDK 0.1.0 的判定规则](sdk/java/MotionProcessor.java)。

| 动作与事件名 | 触发条件 | 怎样再次触发 |
| --- | --- | --- |
| 举手 `HAND_RAISE` | 手腕高出同侧肩膀至少 0.25 个躯干长度，保持 250 ms。左右手独立判断。 | 该手腕放回肩线或以下，再举起。 |
| 挥手触碰 `HAND_TOUCH` | 手腕从外圈外挥入或划过 A、B 等目标圆。用间隔小于 100 ms 的两个连续有效腕点连线判断，丢点时断开轨迹。 | 手腕离开到距圆心超过 1.3 倍半径，再触碰。只在空中挥手不会命中。 |
| 下蹲 `SQUAT` | 相比站立时，髋高下降至少 0.25 个躯干长度，且双膝角各自比站立基线平均角减小至少 25°，保持 120 ms。 | 站起至髋高下降量小于 0.12 个躯干长度，再蹲。 |
| 左移 `MOVE_LEFT` | 相对校准中线，髋中心向自身左侧移至少 0.6 个肩宽，肩中心同向移至少 0.4 个肩宽，保持 100 ms。 | 回中后再移。髋和肩中心距中线分别小于 0.25 和 0.35 个肩宽。 |
| 右移 `MOVE_RIGHT` | 向自身右侧移动，髋中心至少偏移 0.6 个肩宽，肩中心同向至少偏移 0.4 个肩宽，保持 100 ms。 | 与左移共用回中条件。从左侧直接移向右侧也需要经过回中范围。 |

**Debug 0.7.1 的 A、B 触碰**　调试应用用浅绿色标出腕部向指端延伸的估计手部范围。区域碰到圆边即可触发 `HAND_TOUCH`，沿用原来的离开复位规则。触碰分数取前后两帧参与估计的腕、肘最低分。肘点不可用时缩回腕部。SDK 0.2.0 可通过 `handArea` 开启该能力，旧版重载保留腕点规则。

### SDK 0.2.0 的三种运动事件

- 跳跃 `JUMP` 要求双踝和髋同步抬升，落地后才能再次触发。
- 保龄出手 `BOWL_RELEASE` 检查手腕从髋附近快速向上挥过胸前的过程。
- 投篮出手 `SHOT_RELEASE` 检查胸肩附近持球停顿和随后的举腕出手。双手共用 600 ms 出手间隔。方向和力度来自二维关节的位移和速度，详见[运动判定实现](sdk/java/SportSignals.java)。

### Debug 和 SDK 的两种嘴部事件

在「面部」页等 P1 锁定，先闭嘴保持片刻，再张嘴、闭嘴。可点击「正视镜头并闭嘴 · 设为零点」校正个人偏差。`mouthOpenness` 为 0～1 的开合程度。由闭到开达到 0.45 并保持 100 ms 触发 `MOUTH_OPEN`，由开到闭降至 0.20 或以下并保持 120 ms 触发 `MOUTH_CLOSE`。首次确认状态和丢失后重新确认均不发事件。

`headYaw`、`headPitch`、`headRoll` 单位为度，正值依次表示玩家向自己左侧转头、抬头、向自己左侧歪头。「≈」表示短时用鼻尖与双耳辅助估算抬头角，此时嘴部事件暂停。无有效读数时显示「—」。详见[面部调试与测试记录](docs/face-v07.md)。

### 怎样读置信度

置信度是模型给某次检测打的分，或 SDK 根据相关点分数算出的参考值。分数越高，表示支持该检测的信号越强。界面将 0～1 的分数显示为百分比。**80% 的分数不能解释为动作有 80% 的概率正确。** 要知道实际识别效果，需要对照真人做了什么，统计误触、漏判和重复触发。

| 位置 | 含义 | 读数示例 |
| --- | --- | --- |
| [人框左上角](app/cpp/pose_decode.h) | 模型判断框内有人时给出的分数。低于 0.25 的候选会被过滤，再去除重复框。 | 92% 表示该人框得分高，仍可能有被遮挡的手腕或脚踝。 |
| [关节旁的百分比](app/java/PoseMap.java) | 模型对单个关键点位置给出的分数。坐标在有效画面内且分数 ≥0.50 才计为有效。 | 腕点 48% 时会隐藏，依赖这只手腕的新动作也不会触发。 |
| [事件的 confidence](sdk/java/MotionProcessor.java) | 举手取同侧肩和腕的最低分，触碰取相邻两帧腕点的最低分，横移取双肩和双髋的最低分，下蹲再计入双膝和双踝。 | 举手时肩点 92%、腕点 78%，事件分数为 0.78，日志显示 `score=78`。 |
| [人脸分数](app/java/FaceEngine.java) | 面部模型判断裁剪区内有人脸的分数，低于 0.75 时丢弃。 | 98% 不能说明角度准确，也不代表张嘴 98%。开合度单独显示。 |
| 主玩家关节数 | 当前有效点的数量。17 点包括鼻、双眼、双耳、双肩、双肘、双腕、双髋、双膝和双踝。 | `15/17` 表示 15 个点有效。能否举手取决于同侧肩和腕是否有效。 |

## 资料入口

- [Agent 工作指南](AGENTS.md)
- [SDK 接入、事件阈值、头向和嘴部能力](sdk/README.md)
- [v0.7 面部识别、坐标与验收](docs/face-v07.md)
- [v0.6 玩家跟踪、校准和回归记录](docs/pose-v06.md)
- [v0.5 实时骨骼、板端复测与性能数据](docs/pose-v05.md)
- [板端环境、摄像头能力和实测记录](docs/environment.md)
- [v0.4 自检复测、模型来源与性能数据](docs/pose-v04.md)
- [人物捕捉、骨骼识别和体感交互实施计划](docs/pose-plan.md)
- [Camera2 会话和 YUV 处理](app/java/Capture.java)
- [调试界面和指标](app/java/MainActivity.java)
- [原生亮度采样](app/cpp/probe.cpp)

## 在板上使用

从应用列表打开 **ROM Live Debug**。点右上角「骨骼自检」即可对固定样图进行 30 次预热和 300 次测试。支持隐藏骨架、重新自检和返回相机。自检页不使用摄像头。

首次使用相机时允许相机权限。默认选择第一台外接 Camera2 设备，720p、自动曝光。按已确定的安装方向，抵消相机旋转、水平镜像和 YUV 分析默认开启，倒装补偿和构图辅助线默认关闭。开关滑块在右、底色绿色表示已打开，在左、底色灰色表示已关闭。推荐以 1920×1080 横屏使用，鼠标点击或方向键加确认键均可控制。

在「玩家跟踪」页正对镜头站到画面中央，让头和双脚同时入镜。黄色代表候选人，绿色 P1 代表锁定的主玩家，蓝色为其他人。保持站立到面板显示「已锁定」。多人靠得太近时请先分开。相机选项在「采集设置」页。

| 操作 | 行为 |
| --- | --- |
| 骨骼平滑 | 默认开。平滑主玩家的显示坐标，关闭可对照原始点 |
| 仅显示主玩家 | 默认关。打开后隐藏候选人和旁人，仍分析全部人框 |
| 打印动作事件 | 默认开。校准后显示动作和触碰目标，事件写入最近三条记录和 Logcat。关掉后跟踪状态仍更新 |
| 筛选动作 | 勾选举手、挥手触碰、下蹲、左移、右移、张嘴、闭嘴、跳跃、保龄出手和投篮出手。取消触碰将隐藏 A、B 圆靶 |
| 面部识别 | 默认开。关闭后停止面部采样，清除面部零点，身体动作保留 |
| 重新选人并校准 | 清除当前身份、滤波和站立基线，无需重启相机 |
| 输入分辨率 | 360p、720p、1080p、1200p。切换时重建会话，需等待数秒 |
| 自动曝光目标 | 自动沿用预览模板。15–30 和 30–60 是向 HAL 请求的 AE 范围，无法保证输出限速。按板端声明，1080p 和 1200p 禁用 30–60 |
| 实时骨骼 | 默认开。显示每个人的检测框、分数、有效关节与连线。无人时显示「等待入镜」 |
| 关节分数 | 默认关。开启后在有效关节旁显示置信度百分比 |
| YUV 亮度分析 | 独立控制亮度采样。与实时骨骼同时关闭时只保留预览 |
| 抵消相机旋转 | 在预览层抵消本板 HAL 上报的 90°，保留横向比例 |
| 倒装补偿 | 预览和推理输入同步旋转 180°。启用实时骨骼时，改变该项会重建会话 |
| 水平镜像和构图辅助线 | 镜像同步改变预览和骨架显示，保留模型原始左右语义。辅助线仅用于构图 |
| 暂停采集、继续采集 | 释放或重新打开摄像头。应用进入后台也会释放 |
| 重连相机 | 重建会话。断开再插入、其他应用释放相机或修改权限后可用 |

相机画面只在板端本地处理，不落盘、不联网。应用每秒向 logcat 的 `RomLive` 标签写入统计数值。选项保留在当前 Activity 内，冷启动恢复默认值。

### 检查预览和分析方向

打开 YUV 亮度分析，关闭实时骨骼和辅助线，在画面中放一个偏离中心、上下左右不对称的静止物体。启动或切换方向选项后执行下列命令。

```sh
adb -d logcat -d -s RomLive | grep 'YUV->preview' | tail -5
```

[Alignment.java](app/java/Alignment.java) 在板端内存中将预览中央 70% 的 32×32 采样与近邻 Y 帧比较，选择相关性最高的旋转与镜像组合。只记录结果。先顺时针旋转 `clockwise`，再按 `mirrorX` 决定是否水平镜像。相关系数大于 0.75 且超过第二名 0.10 才标为 `reliable=true`。两路不同步、快速移动、纯色背景、对称画面都可能导致误判。该检查只测两路相对方向，无法判断摄像头物理朝向。

## 构建和安装

首次构建由 [prepare-pose.sh](prepare-pose.sh) 使用 curl 从 GitHub 获取固定版本的 Android 运行库、头文件、模型、示例图及许可文件，逐个校验 SHA-256 后缓存在 `.local/pose/`。[prepare-face.sh](prepare-face.sh) 另外从 Google 和 Maven Central 下载并校验面部模型和 TensorFlow Lite 2.14.0，缓存在 `.local/face/`。后续构建直接复用。此版本用于本地开发验证，对外分发前需核实各组件授权，详见 [v0.4 记录](docs/pose-v04.md)。

本机已经安装 Android Studio JBR 21、SDK Platform 36.1、Build Tools 37.0.0、Platform Tools、NDK 27.3.13750724 和 CMake 3.31.6（含 Ninja）。其他机器可在 Android Studio SDK Manager 中勾选 Show Package Details 后选这些版本。脚本默认使用 macOS 的 `~/Library/Android/sdk` 和 Android Studio 内置 JBR，可通过 `ANDROID_HOME`、`JAVA_HOME` 覆盖。另需 Bash、zip 及 PATH 中的 adb。

```sh
./build.sh
adb devices -l
# 以下命令要求恰好连接一台 USB 调试设备。多台设备时将 -d 换为 -s 序列号。
adb -d install -r build/rom-live-debug.apk
adb -d shell am start -W -n dev.romlive.debug/.MainActivity
adb -d logcat -s RomLive
```

构建直接使用系统 SDK 的 aapt2、javac、D8、zipalign、apksigner 和 NDK CMake。无需安装 Gradle 或 Maven。包名 `dev.romlive.debug`，只打包 arm64-v8a，minSdk 29、targetSdk 36。签名密钥首次构建生成于 `.local/debug.keystore`，仅供调试，保留它才能覆盖本机签名的已有安装。APK、密钥和构建缓存不纳入版本控制。

需要不打开相机就检查界面时，先关闭已有调试实例，再以暂停模式启动。

```sh
adb -d shell am force-stop dev.romlive.debug
adb -d shell am start -W -n dev.romlive.debug/.MainActivity --ez paused true
```

### 跟踪恢复调试

Debug 0.9.1 的「恢复」页使用 SDK 0.3.0 的 PlayerRecovery。选择「上半身」或「头图」时，在寻找、校准和等待确认期间先显示完整取景。选择「找人取景」可持续检查入画范围。小图来自同帧推理输入，镜像跟随采集设置。切页、暂停或图像过期后清空，不保存图像。

- 从上次有效骨架帧开始计时。同一锁定恢复时只在首帧建立位置，动作不计入有效输入。达到 800 ms 时记录超时，重新锁定后举右手 1 秒或按「确认返回」。换锁表示跟踪编号变化，不能断言真人身份变化。
- 自动恢复率为自动恢复次数除以已结束的中断次数，平均时长只统计自动恢复。未结束的 HOLD 不进入分母。主动重置和暂停不算超时。「清空统计」保留当前锁定。
- 「拦截」只计已启用的动作中实际被恢复规则拦截的回调，首帧标记独立显示。日志使用 `RomRecovery`，测试包的 `RecoveryCheck` 在暂停模式注入合成数据。启动参数 `--ez paused true --ez recovery true` 可直接检查布局。

### 准备 GitHub Release

发布系列按 Launcher 管理，标签格式为 `vX.Y.Z-RCN`。仅更新其他模块时保持主版本、递增 RC 序号。从 `v0.2.0-RC5` 起，标签主版本与 Launcher APK 的版本号对齐，历史版本见[版本与完成情况](#版本与完成情况)。Debug、SDK 和游戏也按各自版本命名。

在 macOS 上准备 Android 和 [XEO Eye 工具链](docs/xeo-eye.md#mac-准备)，先把需要归档的源码文件加入 Git。构建需要固定 SDK AAR，以及 Juggle Pop! LIVE 的固定源文件缓存或 GitHub 读取权限。

```sh
python3 -B shared/release.py --tag v0.3.0-RC3
(cd build && shasum -a 256 -c XEO-v0.3.0-RC3.zip.sha256)
bash build/v0.3.0-RC3/install.sh --check
```

脚本在新目录构建完成后整体移入目标路径，不覆盖已有候选，不创建 Git 标签或上传。根目录的 `SHA256SUMS` 按相对路径校验整个发布目录。

- 完整压缩包为 `build/XEO-v0.3.0-RC3.zip`。根目录保留 Launcher、小屏合并固件、SDK、Creator Kit、源码 ZIP 和[安装说明](docs/release.md)。
- `games/` 在 RC3 中收录 23 款常规游戏和 8 款 LIVE 版，打包为 `games.zip`。文件名含 `-tracked-` 的 LIVE 版使用独立包名，仅供内部测试。
- `board/` 包含 Super Me、Half Duel、Angry Me 等 9 款独立板端版，并提供 `board.zip`。完整解压后执行 `bash install.sh`，按 `board-install.txt` 安装大厅及 23 款首选游戏，跳过重复原版、Debug 和固件。
- `extras/` 存放内部测试用的 Debug APK，打包为 `extras.zip`。

源码包使用仓库当前受版本控制的文件，排除原签名 APK 和符号链接。恢复 RC3 构建时将 17 款原签名 APK 按 `games/catalog.json` 中的 id 放回 `games/<id>/xeo-<id>.apk`。源码 ZIP 含 Angry Me、Fish Gates 和 Sky Gull 的源码和素材。其他原签名游戏的创作者源码、密钥、模型缓存、板端备份和日志不随包提供。

固件刷写前按[小屏文档](docs/xeo-eye.md#更新-xeo-eye)核对设备和备份。合并镜像的起始地址为 0x0，不要用于其他型号。

本地编译的 APK 沿用调试签名。内部试用包仅供获授权人员使用，公开发布前请核实模型、运行库、品牌素材和第三方 APK 的分发许可。

## XEO Eye 小屏指令

小屏直插 Orange Pi 时，查看 [USB 检查命令速查](firmware/README.md)，可分别检查连接与权限、XEO 游戏回包和下载模式。

[LIVE CUBE 固件](firmware/xeo-eye/) 上电默认关闭轮播。装进机壳后，正常使用、退出演示、刷写和回退都可以通过 USB 完成，无需按 BOOT。[硬件、备份和排障](docs/xeo-eye.md)

**小屏与 Orange Pi 分别插在 Mac 上时**，Mac 必须运行[转发程序](firmware/xeo-eye/bridge.py)。在仓库根目录执行以下命令，保留终端。首次准备环境运行 `./firmware/xeo-eye/build.sh prepare`。只有一台 USB ADB 设备和一块小屏时不需要参数。

```bash
source .local/xeo-eye-venv/bin/activate
adb devices -l
python -B firmware/xeo-eye/bridge.py
```

多设备可在命令末尾加 `--board 4189bbe5e58a9867 --port /dev/cu.usbmodem2101`，端口以 `python -m serial.tools.list_ports -v` 为准。用 `adb -d logcat -s XeoCube XeoEye` 检查板端上报，用转发程序的 `PONG` 核对固件状态。转发只读取游戏状态、横向位置、事件和前台包名，不传相机画面。原签名游戏只能根据前台应用识别进入和退出，无法可靠判断单局结束。

**小屏直插 Orange Pi 时**，将数据线接到空闲 USB Host 口，保留摄像头连接。先更新大厅和游戏。在大厅按 Android 提示允许 XEO 访问小屏。22 款同签名游戏通过大厅服务传递场景，不逐款申请 USB 权限。重启或重新插入后系统可能再次询问。此路径不需要 Mac 转发。

| 场景 | 串口指令 | 状态编号 | 触发与结束 |
| --- | --- | --- | --- |
| 上电欢迎 | `STATE WELCOME` | 6 | 开机自动播放星光约 2.125 秒。无主机时随后待机 |
| 待机 | `STATE IDLE` | 0 | 闭眼呼吸。离开 XEO 或正常模式下失联约 3 秒后待机 |
| 等待配网 | `STATE WIFI_WAIT` | 7 | 信号与问号。暂由指令触发 |
| 配网中 | `STATE WIFI_CONNECTING` | 8 | 逐层点亮信号。暂由指令触发 |
| 浏览中 | `STATE BROWSE` | 13 | 大厅前台显示手柄、星星和球的切换动画 |
| 付费感谢 | `STATE THANKS` | 9 | 暂在首次打开游戏页面时播放星币与爱心，2.6 秒后转游戏眼睛。没有收款动作 |
| 游戏中 | `STATE GAME` | 4 | 沿用共同游玩的眼睛。游戏菜单也保持睁眼，主玩家就绪后跟随，失去跟踪回中 |
| 高分庆祝 | `STATE CELEBRATE` | 14 | 正常从对局进入结算时播放一次奖杯，2.75 秒后恢复游戏眼睛。无需破纪录，不显示虚构分数。中途返回不庆祝 |

**手动控制前先停转发**，前台终端按 Ctrl+C。后台运行时用 `pgrep -fl 'firmware/xeo-eye/bridge.py'` 核对进程，再用 `kill -TERM` 加对应 PID 停止。不要同时开两个串口工具。以下示例均使用上面的 Python 环境。

```bash
python firmware/xeo-eye/eye.py send 'STATE IDLE'                 # 退出轮播
python firmware/xeo-eye/eye.py send 'STATE WIFI_WAIT' --seconds 5
python firmware/xeo-eye/eye.py send 'STATE WIFI_CONNECTING' --seconds 5
python firmware/xeo-eye/eye.py send 'STATE GAME' 'LOOK 60 -30' --seconds 5
python firmware/xeo-eye/eye.py send 'STATE CELEBRATE' --seconds 4
python firmware/xeo-eye/eye.py check-cube                        # 八状态和定时回切
python firmware/xeo-eye/eye.py demo                              # 旧投篮事件和去重
python firmware/xeo-eye/eye.py stress                            # 重连、跟随和超时
```

USB CDC 使用 115200，ASCII 每行以 LF 结束。`eye.py send` 自动握手并在指定秒数内维持心跳。要连续发送多条命令，请放在同一次调用中。手写串口程序按以下协议操作。

- 建立会话发送 `HELLO 1`，收到 `XEO-EYE 1 0.1.0 LIVE CUBE` 后重发当前状态。握手退出轮播、重置事件序号。每秒发 `PING`，回包为 `PONG 帧率 累计事件数 状态编号 横向位置 开机毫秒`。失联超时后需重新握手。开机星光覆盖底层画面时编号仍对应底层状态。
- 在 `GAME` 或等价的 `READY` 下发 `LOOK x [y]`，各轴整数 −100～100，向右、向下为正，省略 y 时垂直居中。投篮事件用 `EVENT SHOT 1`、`EVENT SCORE 2`、`EVENT STREAK 3`、`EVENT MISS 4`。同一会话使用递增正整数，忽略重复和倒序。旧版 `EVENT FINISH 5` 仅在 IDLE 生效。
- 兼容 `STATE SEARCH`（1）、`STATE CANDIDATE`（2）、`STATE CALIBRATING`（3）、`STATE READY`（4）、`STATE HOLD`（5）、`DOWNLOAD 68`（10，0～100）和 `RECORD 12800`（11，0～999999）。演示轮播 `SHOWCASE`（12）仅在显式开启时运行，退出用上面的 IDLE 命令。日常联动无需开启。

**更新固件**时把小屏接到 Mac，关闭所有占用串口的程序。在下面第二步记录刚输出的备份文件路径，替换示例中的本机旧版路径。保留同名校验和设备文件。写入会覆盖分区及 NVS，勿中途断电。

```bash
./firmware/xeo-eye/build.sh
python firmware/xeo-eye/eye.py backup
BACKUP=.local/xeo-eye-backup/original-20261216-163506.bin
python firmware/xeo-eye/eye.py flash --backup "$BACKUP"
python firmware/xeo-eye/eye.py check-cube
# 仅需回退时执行下面一行，整片恢复同一块屏幕的备份
# python firmware/xeo-eye/eye.py restore --backup "$BACKUP"
```

确认 `Verification successful` 和 `PASS: eight Rom Cube states`。双 USB 接法测试完成后重新启动转发程序。镜像在 `build/xeo-eye/xeo-eye-merged.bin`。

## 指标口径

| 界面 | 计算方式 |
| --- | --- |
| 预览 FPS | 每秒 TextureView 更新次数，受显示刷新和 UI 线程影响 |
| 推理 FPS、推理 ms | 每秒完成的推理数，包含无人帧。耗时为最近一次推理及解码时间 |
| 检测人数、主玩家关节 | 所有人框数、主玩家有效点数 / 17。有效点需在画面内且置信度 ≥0.5。没有可靠匹配时显示横线 |
| 预处理、绘制前 P95 | 最近一帧从回调到 RGB 就绪的时间，以及本次会话从回调到首次进入叠加层绘制的第 95 百分位耗时 |
| 分析 FPS | 每秒成功完成 JNI 采样的 Image 数。ImageReader 使用 acquireLatestImage，消费者跟不上时会跳过旧帧 |
| 帧间隔 | 最近两张分析图像的时间戳差值（毫秒），不能用来推断动作到显示的总延迟 |
| 平均亮度 | 在亮度平面横纵每隔 8 个像素抽样，计算 Y 字节的平均值 |
| 采样重复 | 相邻已分析帧的 Y 采样 FNV-1a 指纹相同比例。未比较色度或整幅图像，噪声和哈希碰撞会影响结果 |
| 底栏 | 系统可用 RAM、板端 SoC 温度、NPU 三核全系统负载和屏幕刷新率。温度及负载节点无法读取时省略 |

## 动作与 SDK 验证

确认玩家已锁定。举手后放下再举，横移后回中再移，下蹲后起身再蹲。挥手时让浅绿色手部区域触到 A 或 B 边缘，命中后目标短暂变绿。下列命令只查看启动命令之后的新动作。仪器测试也会打印合成动作，请与人工记录分开。

```sh
adb -d logcat -T 1 -s RomEvent
```

仅构建 SDK 使用 `./sdk/build.sh`，输出 `build/rom-motion-0.3.0.aar`。调试 APK 由 `./build.sh` 构建，优先沿用已有 0.3.0 AAR，缺少时自动构建。如果修改了 SDK 或共享源文件，需先显式运行 `./sdk/build.sh`。测试包按 [v0.5 复测说明](docs/pose-v05.md) 安装，测试项见 [SDK 验证](sdk/README.md#验证)。后续游戏样例只需依赖选定版本和[公开接口](sdk/example/PlayerInput.java)。
