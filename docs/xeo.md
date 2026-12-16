# XEO 游戏机演示 0.2.0

本次交付适用于 Orange Pi 5B（RK3588S、Android 12、arm64-v8a）、横屏 1920×1080 和倒装 USB 摄像头。打开 **XEO** 进入全屏大厅，原生 Launcher3 继续负责系统 Home。系统启动页保留 Android 默认行为，随后显示黑底、粒子和 XEO 标志。大厅和仓库内的自研游戏使用 2.2 秒片头，X 先加速再减速转两圈。

## 安装和启动

| APK | 包名 | 内容 |
| --- | --- | --- |
| xeo-launcher.apk | com.xeo.launcher | 英文大厅、分类和应用管理 |
| xeo-prism-party.apk | com.xeo.games.prismparty | 多人镜像派对 |
| xeo-strike-club.apk | com.xeo.games.strikeclub | 1～4 人十瓶保龄球 |
| xeo-hoop-rush.apk | com.xeo.games.hooprush | 1～3 人限时投篮 |
| xeo-x-dash.apk | com.xeo.games.skydash | Little X 单人追尾视角跑酷 |
| xeo-everything-drums.apk | com.xeo.games.everythingdrums | Party 分类，单人自由演奏，保留创作者原签名 |
| xeo-radio-fit.apk | com.xeo.games.radiofit | Sports 分类，单人，保留创作者原签名 |
| xeo-fruit-rush.apk | com.xeo.games.fruitrush | Action 分类，单人限时切水果，保留创作者原签名 |

在仓库的 build 目录或演示包解压目录执行。下列命令适用于仅连接一台 USB 板的环境，多台时把 `-d` 换成 `-s 序列号`。首次通过 Android 界面安装时，在进入玩法后允许使用摄像头。带 `-g` 的调试安装命令会授予相机权限。Radio Fit 首次使用时在板端确认授权。

```sh
adb devices -l
adb -d install --no-incremental -r xeo-launcher.apk
adb -d install --no-incremental -r -g xeo-prism-party.apk
adb -d install --no-incremental -r -g xeo-strike-club.apk
adb -d install --no-incremental -r -g xeo-hoop-rush.apk
adb -d install --no-incremental -r -g xeo-x-dash.apk
adb -d install --no-incremental -r -g xeo-everything-drums.apk
adb -d install --no-incremental -r xeo-radio-fit.apk
adb -d install --no-incremental -r xeo-fruit-rush.apk
adb -d shell am start -W -n com.xeo.launcher/com.xeo.Home
```

每个 APK 都能单独覆盖安装或卸载。请保留本地调试签名以便后续更新。七款游戏固定显示封面，缺少对应包时显示 **Coming Soon**，安装后恢复 **Play**。构建时已把所需库打进游戏，无需另装 Debug 或 AAR。

## 本版变化

- 全屏大厅采用 XEO 紫色、星轨和分类下划线，保留居中大封面、方向键和触屏交互。紫色只用于大厅等内容页，片头沿用黑底。
- 原 Sky Dash 更新为 **X Dash**。选择 Start Run 后 Little X 从正面待机转到背面跟随视角。金币代表星球上失落的感官回声。游戏沿用原包名并保留最高分。
- 三款运动游戏使用 OpenGL ES 3 程序化网格。球体有独立材质、视角相关高光和接触阴影。保龄球增加树脂纹理与连续瓶身，篮球的球缝跟随球体转动。Prism Party 继续以实时镜像为主。

## 大厅操作

- 鼠标停在侧边封面上可把它移到中央，点击中央封面或 Play 启动。触屏水平滑动切换游戏，垂直滑动切换分类，也可点选顶部分类。
- 大卡片上按 D-pad 左右切游戏，按上聚焦当前分类，按下保持原位。顶部左右依次经过各分类和 **Manage Apps**，移到分类即更新卡片。按下或在分类上按确认回到大卡片。确认支持 Android 的 BUTTON_A、DPAD_CENTER、Enter 和空格。DualSense 的叉键和 Xbox 的 A 键依赖设备映射为 BUTTON_A。Back、Esc 或手柄 B 从游戏返回 XEO。长按方向键可连续选择。
- 点右上角、按 Menu 或 Start，或在顶部选中 Manage Apps 再确认，打开 **Manage Apps**。Add 和 Remove 只控制 **My Apps** 的快捷入口，保留第三方应用与数据。增删操作静音，移动、分类切换、确认、启动和返回各有独立声音。Sound Effects 控制大厅音效。
- 可选默认桌面入口为 `com.xeo.launcher/.Desktop`，出厂配置禁用。需要桌面模式时可单独执行 `adb -d shell pm enable com.xeo.launcher/.Desktop`，随后在 Android 默认应用设置中选 XEO。恢复时先在系统内选回 Launcher3，再执行 `adb -d shell pm disable com.xeo.launcher/.Desktop`。本轮没有切换默认桌面，也没有锁定系统导航。

## 七款游戏

### Prism Party

1～4 人可以同时站进同一画面。摄像头的 720p 画面实时镜像显示，叠加着色器、虚拟物体和粒子。64×36 运动网格检测局部变化。手、身体或衣服移动都能触发目标，所有人共用团队分数。该模式不分配个人身份，旁人移动或光影变化也可能参与计分。

| 模式 | 玩法 |
| --- | --- |
| Free Play | 方向键或屏幕箭头切换 12 种效果。按确认或点 Auto Shuffle 启停 15 秒轮播，进入应用默认关闭 |
| Bubble Burst | 30 秒内碰破上浮的气泡，每个计 1 分 |
| Color Rush | 触碰与提示同色的圆，每次命中计 1 分并切换目标 |
| Freeze Party | 每轮跳舞 4 秒、定格 2 秒，完成一轮计 10 分，30 秒结算 |

滤镜依次为 Stretch Up、Squish、Bubble World、Twister、Funny Mirror、Kaleidoscope、Rainbow Trails、Pixel Pop、Jelly Dance、Neon Motion、Time Echo 和 Confetti Storm。点左下角 Game Menu 回到模式选择。

### Everything Drums

在 All Games 或 Party 选择 Everything Drums，进入后依照提示选音色、举右手加入。该作品独立安装，使用创作者提交时内置的 SDK 和游戏界面，本轮未重打包。

### Fruit Rush

在 All Games 或 Action 选择 Fruit Rush。单人举右手保持 1 秒或按 OK 开始，60 秒内用任一只手划过水果得分，切中香蕉可获得强化效果。游戏入口为 `com.xeo.FruitRushGame`。

[原签名 APK 0.2.0](../games/fruit-rush/xeo-fruit-rush.apk) 的版权归 Camilla Xue 所有。运行 `./shared/build.sh fruit-rush` 校验并复制原包，再运行 `./shared/build.sh launcher` 更新大厅封面和署名。

### Radio Fit

在 All Games 或 Sports 选择 Radio Fit。收录的是[创作者原包 0.5.0](../games/radio-fit/xeo-radio-fit.apk)，入口为 `com.xeo.RadioFitGame`。清单声明相机和联网权限，并允许明文 HTTP。尚未验证实际网络行为。运行 `./shared/build.sh radio-fit` 会校验并复制原包，更新卡片还需重建 Launcher。

### 三款运动游戏

进入后站在中央，保持头和双脚同时入镜。主玩家完成站立校准，倒计时结束才开始计分。首次进入默认显示实时头像。游戏首页按 Menu 或点右下角 Live portrait 可切换为图标，设置在各游戏内保存。

- 左下角显示本回合的 P1～P4、镜像头像和位置条。小圆点跟随髋中心左右移动，竖线表示画面中央。头像暂不可用时显示图标。每次只跟踪一人。
- 遮挡或匹配不可靠时暂停游戏并清空头像，短暂恢复后倒计时继续。超过约 0.8 秒未匹配会释放锁定。原玩家回到中央站稳后，举右手齐肩保持 1 秒，或按 OK 继续。此操作只确认参与意愿，无法验证是否为原玩家。
- 多人轮流时由下一位站到中央并确认，SDK 重新选人。画面仅在板端内存使用。

| 游戏 | 操作与规则 |
| --- | --- |
| Strike Club | 侧移瞄准，手放到髋附近再向前上方挥出。十局轮流，每局最多两球，末局全中或补中有奖励球。全中加后两球，补中加后一球，奖励未确定时累计栏暂空。X 为全中，/ 为补中，- 为零瓶。结算按总分排名，支持并列。采用十瓶计分，未模拟现实球馆的踩线犯规和裁判流程 |
| Hoop Rush | 双手在胸前短暂停住，再向上举腕投篮。每人 60 秒，前 45 秒每球 2 分，最后 15 秒每球 3 分。以出手时间定分值，压哨球落定再结算。显示比分、命中数、出手数和最长连中 |
| X Dash | 左右跨步换道，回中回到中道。跳过橙色矮栏，下蹲通过粉色高门。每米 1 分，金币每枚 25 分。初始 3 颗心，受撞后保护 2 秒，结束保存本机最高分 |

保龄和投篮根据站位、挥臂方向和速度做适度瞄准辅助。球、瓶、篮圈和篮板用 Bullet 刚体近似模拟。单目相机无法直接量出真实前后深度或三维球速。

## 开发与验证

在仓库根目录执行。沿用 [Android 工具链](../README.md#构建和安装)。首次构建运动游戏会准备模型依赖，保龄球和投篮还会按 SHA-256 校验并构建 Bullet 3.24。封面图标生成使用 macOS 的 sips。

```sh
./shared/build.sh
./shared/build.sh prism-party
./tests/run.sh
./sdk/verify-game.sh
./shared/package.sh
./tests/console/run.sh 设备序列号
./tests/console/cycles.sh 设备序列号 20
./tests/console/filters.sh 设备序列号
```

- 运行 `./shared/package.sh` 可将已有签名安装包、操作说明和 SHA-256 清单打包到 `build/xeo-demo.zip`。开发用 AAR 单独保留在 build 目录。
- [大厅](../launcher/java/Home.java)、[通用输入与动效](../shared/java/Shell.java)、[封面及生成提示词](../shared/covers/README.md)和[合成音效](../shared/audio/compose.py)独立维护。品牌标志取自提供的 XEO SVG，字体为 Outfit 和 Geist。
- [派对相机](../games/prism-party/java/Mirror.java)单独处理 Camera2 和 OpenGL ES 3。三款运动游戏通过[共有的运动游戏基类](../shared/sport/Sport.java)消费 [ROM Motion 0.2.0](../sdk/README.md) 公开回调。为节省运算，游戏关闭面部推理。SDK 由 Debug 0.8.0 单独验证。
- [AAR 锁定文件](../sdk/rom-motion-0.2.0.sha256)记录本次联调包。若不同工具链或目录的 Debug 原生库导致重建哈希不同，优先复用已验证的 AAR。升级 SDK 时分开构建，核查差异、跑回归并单独更新锁定文件。
- 测试前先安装上述八个 APK，关闭其他相机应用。三款运动游戏与对应仪器测试包需使用相同签名。run.sh 使用临时 instrumentation 包注入合成动作，在实际游戏场景里运行到结算，随后卸载测试包。cycles.sh 会在 1080p 板端轮流打开游戏、检查相机归属、按 Back 并检查前台窗口和相机释放。执行中请勿操作手柄。filters.sh 从大厅启动 Free Play，检查 12 种效果和轮播开关的渲染日志。三个脚本均不保存现场图像。
- 开发日志可用 `adb -d logcat -T 1 -s XeoParty XeoGL XeoGame RomLive` 查看。渲染帧率、跟踪帧率和玩家实际感受到的延迟需要分开评估。
- 玩法方向参考 [Mirrorama](https://www.nexplayground.com/games/mirrorama) 和 [Bowling Strike](https://www.nexplayground.com/games/bowling-strike)。十瓶计分参照 [IBF 规则](https://bowling.sport/universal-playing-rules-chapter-2/)。本包用于本地演示，对外分发前需复核[模型和运行库许可](pose-v04.md)。

## 2026-12-16 同版本更新

- [Everything Drums 原包](../games/everything-drums/xeo-everything-drums.apk) 保存在游戏目录。构建时核对目录中的 SHA-256、APK 签名、16 KB 对齐、包名、入口 `com.xeo.EverythingDrumsGame` 和内置封面。运行 `./shared/build.sh everything-drums` 单独复制，或运行全量构建。只安装 Launcher 会显示 Coming Soon。
- 主机合成输入验证顶部导航、跟踪换序、无效头像、锁定超时、重返和换人。使用 SwiftShader 在 OpenGL ES 3 离屏检查 Little X 的正面、侧转、背面，未测板端帧率。
- 收录 Radio Fit 前，已在板端验证其余五款游戏从大厅启动并返回。板端当时未识别摄像头，头像、重入和换人待验证。Radio Fit 仅完成主机校验。

## 2026-12-15 XEO 0.2.0 板端短测

- 五个 APK 已覆盖安装。板端确认 X Dash 正面待机、背面跑动及大厅布局。三款运动游戏运行无摄像头的合成输入至结算，保龄 80 次出手，投篮 62 次出手，跑酷 86 米加 3 枚金币共 161 分。渲染日志分别出现每 180 帧 2999、2999、3480 ms 的样本，GL 错误码为 0。重新打开 X Dash 开始页后未占用相机。
- [故事设定](x-dash.md)、[新游戏接入与元数据](../sdk/game-guide.md)、[SDK 适配](../sdk/compatibility.md)。SDK 继续锁定 0.2.0，未修改识别算法。
- 本轮采用短测。没有重新跑连续 20 轮，也未重新做真人动作和长时间负载验收。

## 2026-12-15 XEO 0.1.0 实测范围

| 项目 | 结果 |
| --- | --- |
| 构建与部署 | 五个独立 APK 均已签名并覆盖安装，板端与本地 SHA-256 逐个一致。Android 默认 HOME 仍为 `com.android.launcher3/.uioverrides.QuickstepLauncher`。本次临时测试 APK 已清理 |
| 主机回归 | 姿态解码、YUV、方向、跟踪、动作、面部、手部区域、十瓶计分与奖励球、Bullet 正中与偏离、跑酷判定均通过。包含满分 300 和全补中 150 分 |
| 板端合成输入 | 四人保龄球共 80 次出手，各 80 分并列。三人投篮共 62 次出手，47、47、45 分，排序及并列正确。跑酷在 69 米结束。测试直接注入事件，无真人识别率含义 |
| 实机渲染 | 派对初版 Bubble Burst 在采集期间每 120 帧约 2.00～2.32 秒。运动游戏板端短测样本每 180 帧约 3.00～4.50 秒，采样点 GL 错误码均为 0。短时样本没有覆盖所有效果和长时间满负载 |
| 大厅与相机 | 目标连续 20 轮，前 16 轮通过，四款游戏各 4 次。从 All Games 依次进入、启动相机、按 Back 返回大厅并检查释放。第 17 轮等待 adb shell dumpsys media.camera 时，其他 ADB shell 也无响应。重连时短暂 offline，随后开发机 USB 总线上也未检出目标板。中断原因未定，无法核实最后一次相机状态 |

待复测项包括完整连续 20 轮、12 种效果逐项切换与 15 秒轮播、真人多人同框误触、运动游戏出手及跳蹲灵敏度、长时间帧率与温度、真实手柄按键映射和音效听感。恢复连接时先按[USB 排查说明](environment.md#usb-连接排查)核对设备，确认当前游戏已返回大厅且摄像头空闲，再跑脚本。
