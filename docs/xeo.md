# XEO 游戏机演示 0.3.0

本次交付适用于 Orange Pi 5B（RK3588S、Android 12、arm64-v8a）、横屏 1920×1080 和USB 摄像头（[当前安装方向](#相机安装方向)）。打开 **XEO** 进入全屏大厅，原生 Launcher3 继续负责系统 Home。系统启动页保留 Android 默认行为，随后显示黑底、粒子和 XEO 标志。大厅和使用共用外壳的游戏从首次绘制开始播放 3.36 秒片头。X 先加速再减速转两圈，光环扩散后标志停稳 1.25 秒，粒子继续缓慢散开。

## 安装和启动

2026-12-18 RC2 在 RC1 基础上新增 [Rom Blocks](#rom-blocks)、[Fish Gates](#fish-gates)、[Sky Gull](#sky-gull) 和 [Ken Liu 的五款游戏](#ken-liu-的五款游戏)。共 23 款游戏，须同时更新 Launcher 和游戏。RC1 归档保留原清单。

**v0.3.0-RC3** 随包提供 Launcher 0.3.0、Debug 0.9.1、SDK 0.3.0、Creator Kit 0.3.0 和 XEO Eye 0.1.0 LIVE CUBE。当前方向首选的游戏中，Radio Fit LIVE 为 0.6.0，Juggle Pop! LIVE 为 0.9.0，Super Me 板端版为 0.3.1，另 20 款均为 0.3.0。发行包中的 APK 带版本后缀，下表使用本地构建名。解压完整包后可执行 `bash install.sh` 安装大厅和 23 款首选游戏。手动安装时请参照[相机安装方向](#相机安装方向)选择版本。

| APK | 包名 | 内容 |
| --- | --- | --- |
| xeo-launcher.apk | com.xeo.launcher | 英文大厅、分类和应用管理 |
| xeo-prism-party.apk | com.xeo.games.prismparty | 多人镜像派对 |
| xeo-strike-club.apk | com.xeo.games.strikeclub | 1～4 人十瓶保龄球 |
| xeo-hoop-rush.apk | com.xeo.games.hooprush | 1～3 人限时投篮 |
| xeo-x-dash.apk | com.xeo.games.skydash | Little X 单人追尾视角跑酷 |
| xeo-everything-drums.apk | com.xeo.games.everythingdrums | Party 分类，单人自由演奏，保留创作者原签名 |
| xeo-radio-fit.apk | com.xeo.games.radiofit | Sports 分类，单人，保留创作者原签名 |
| xeo-float-friends.apk | com.xeo.games.floatfriends | Party 分类，单人拍气球，保留创作者原签名 |
| xeo-half-duel.apk | com.xeo.games.halfduel | Party 和 Action 分类，双人同屏 |
| xeo-juggle-pop.apk | com.xeo.games.jugglepop | Party 分类，单人杂耍 |
| xeo-fruit-rush.apk | com.xeo.games.fruitrush | Action 分类，单人限时切水果，保留创作者原签名 |
| xeo-coast-rally.apk | com.xeo.games.coastrally | Sports 分类，单人网球对战电脑，保留创作者原签名 |
| xeo-pulse-punch.apk | com.xeo.games.pulsepunch | Sports 和 Action 分类，单人节奏拳击，保留创作者原签名 |
| xeo-angry-me.apk | com.xeo.games.angryme | Action 和 Party 分类，单人扇翼飞行，支持按键模式 |
| xeo-bag-dodge.apk | com.xeo.games.bagdodge | Sports 分类，单人闪避沙包 |
| xeo-wind-whisper.apk | com.xeo.games.windwhisper | Sports 和 Action 分类，单人体感射箭 |
| xeo-rom-blocks.apk | com.xeo.games.romblocks | Action 分类，单人节拍落块（RC1 之后新增） |
| xeo-fish-gates.apk | com.xeo.games.fishgates | Action 分类，单人或两人轮流，左右移动选闸，下蹲开闸，站起关闸 |
| xeo-super-me.apk | com.xeo.games.supermeink | Action 和 Party 分类，单人漫画风格挑战，板端版沿用 com.xeo.games.superme.board |
| xeo-beat.apk | com.xeo.games.beat | Sports 和 Party 分类，单人跟随左右提示踩拍击鼓 |
| xeo-drift.apk | com.xeo.games.drift | Action 和 Party 分类，单人左右移动，穿过绿色赛道门 |
| xeo-freeze.apk | com.xeo.games.freeze | Sports 和 Party 分类，单人模仿企鹅姿势并保持 1 秒 |
| xeo-mochi.apk | com.xeo.games.mochi | Action 和 Party 分类，单人双手分别控制两个碗接麻薯 |
| xeo-sky-gull.apk | com.xeo.games.skygull | Action 分类，单人拍翼飞行 |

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
adb -d install --no-incremental -r xeo-float-friends.apk
adb -d install --no-incremental -r xeo-half-duel.apk
adb -d install --no-incremental -r xeo-juggle-pop.apk
adb -d install --no-incremental -r xeo-fruit-rush.apk
adb -d install --no-incremental -r xeo-coast-rally.apk
adb -d install --no-incremental -r xeo-pulse-punch.apk
adb -d install --no-incremental -r xeo-angry-me.apk
adb -d install --no-incremental -r xeo-bag-dodge.apk
adb -d install --no-incremental -r -g xeo-wind-whisper.apk
# 仅适用于新增 Rom Blocks 后的构建
adb -d install --no-incremental -r -g xeo-rom-blocks.apk
# 原签名包。当前板子请改用下方「相机安装方向」中的板端版。
for id in fish-gates super-me beat drift freeze mochi sky-gull; do
    adb -d install --no-incremental -r "xeo-$id.apk"
done
adb -d shell am start -W -n com.xeo.launcher/com.xeo.Home
```

每个 APK 都能单独覆盖安装或卸载。请保留本地调试签名以便后续更新。23 款游戏固定显示封面，缺少对应包时显示 **Coming Soon**，安装后恢复 **Play**。构建时已把所需库打进游戏，无需另装 Debug 或 AAR。

## 本版变化

- 全屏大厅采用 XEO 紫色、星轨和分类下划线，保留居中大封面、方向键和触屏交互。紫色只用于大厅等内容页，片头沿用黑底。
- 原 Sky Dash 更新为 **X Dash**。选择 Start Run 后 Little X 从正面待机转到背面跟随视角。金币代表星球上失落的感官回声。游戏沿用原包名并保留最高分。
- 三款运动游戏使用 OpenGL ES 3 程序化网格。球体有独立材质、视角相关高光和接触阴影。保龄球增加树脂纹理与连续瓶身，篮球的球缝跟随球体转动。Prism Party 继续以实时镜像为主。

## 大厅操作

- 鼠标停在侧边封面上可把它移到中央，点击中央封面或 Play 启动。触屏水平滑动切换游戏，垂直滑动切换分类，也可点选顶部分类。
- 大卡片上按 D-pad 左右切游戏，按上聚焦当前分类，按下保持原位。顶部左右依次经过各分类和 **Manage Apps**，移到分类即更新卡片。按下或在分类上按确认回到大卡片。确认支持 Android 的 BUTTON_A、DPAD_CENTER、Enter 和空格。DualSense 的叉键和 Xbox 的 A 键依赖设备映射为 BUTTON_A。长按方向键可连续选择。
- **分层返回。** 遥控器 Back、键盘 Esc 和手柄 B 都按当前页面返回。21 款有独立首页的游戏在校准、对局、暂停或结算时按一次会结束本局，释放相机并回到游戏首页。再按一次返回 XEO 大厅。Super Me Ink 的首页使用体感选择，从二级选项、教学、对局或排名返回时保留取景，再按一次释放相机并回大厅。Angry Me 没有独立首页，按一次直接回大厅。
- [小屏直连](xeo-eye.md#日常使用)只在大厅申请 USB 访问。RC3 中的 22 款游戏通过同签名 Launcher 服务驱动小屏，Half Duel 仍使用独立实现。旧版游戏需要分别更新。首次使用相机时，Android 仍可能要求单独授权。
- 点右上角、按 Menu 或 Start，或在顶部选中 Manage Apps 再确认，打开 **Manage Apps**。Add 和 Remove 只控制 **My Apps** 的快捷入口，保留第三方应用与数据。增删操作静音，移动、分类切换、确认、启动和返回各有独立声音。
- **Sound Effects** 控制大厅操作音，**Music** 控制大厅配乐，分别保存。首次更新时沿用已有的静音偏好。两个开关均不改变 Android 系统音量或独立游戏设置。
- 可选默认桌面入口为 `com.xeo.launcher/.Desktop`，出厂配置禁用。需要桌面模式时可单独执行 `adb -d shell pm enable com.xeo.launcher/.Desktop`，随后在 Android 默认应用设置中选 XEO。恢复时先在系统内选回 Launcher3，再执行 `adb -d shell pm disable com.xeo.launcher/.Desktop`。本轮没有切换默认桌面，也没有锁定系统导航。

## 游戏列表与作者署名

按大厅 All Games 的顺序列出 23 款游戏。19 款显示署名，4 款未填写。下表只记录当前卡片的显示信息。Super Me 采用 Ink 版。

| 序号 | 游戏 | 大厅署名 | 原包或源码 |
| ---: | --- | --- | --- |
| 1 | Prism Party | 未署名 | [源码](../games/prism-party/java/Party.java) |
| 2 | Strike Club | 未署名 | [源码](../games/strike-club/java/Bowling.java) |
| 3 | Hoop Rush | 未署名 | [源码](../games/hoop-rush/java/Hoops.java) |
| 4 | X Dash | 未署名 | [源码](../games/x-dash/java/Dash.java) |
| 5 | Everything Drums | Yong Liu | [0.2.0](../games/everything-drums/xeo-everything-drums.apk) |
| 6 | Radio Fit | Allen Wang | [0.5.0](../games/radio-fit/xeo-radio-fit.apk) |
| 7 | Float Friends | Simon Wei | [0.2.0](../games/float-friends/xeo-float-friends.apk) |
| 8 | Half Duel | Hope Zhou | [0.2.0](../games/half-duel/xeo-half-duel.apk) |
| 9 | Juggle Pop! | Allen Wang | [0.7.0](../games/juggle-pop/xeo-juggle-pop.apk) |
| 10 | Fruit Rush | Camilla Xue | [0.2.0](../games/fruit-rush/xeo-fruit-rush.apk) |
| 11 | Coast Rally | Camilla Xue | [0.2.0](../games/coast-rally/xeo-coast-rally.apk) |
| 12 | Pulse Punch | Aldis Kong | [0.2.0](../games/pulse-punch/xeo-pulse-punch.apk) |
| 13 | Angry Me | William Wang | [0.2.0](../games/angry-me/xeo-angry-me.apk) |
| 14 | Bag Dodge | Leo Yan | [0.2.0](../games/bag-dodge/xeo-bag-dodge.apk) |
| 15 | Wind Whisper | Oscar Xu | [0.3.0 源码](../games/wind-whisper/java/WindWhisperGame.java) |
| 16 | Rom Blocks | Quentin Liu | [0.3.0 源码](../games/rom-blocks/java/RomBlocksGame.java) |
| 17 | Fish Gates | Max Gao | [0.2.0](../games/fish-gates/xeo-fish-gates.apk) · [源码](../games/fish-gates/java/FishGatesGame.java) |
| 18 | Super Me | Ken Liu | [0.2.0](../games/super-me/xeo-super-me.apk) |
| 19 | XEO Beat | Ken Liu | [0.2.0](../games/beat/xeo-beat.apk) |
| 20 | XEO Drift | Ken Liu | [0.2.0](../games/drift/xeo-drift.apk) |
| 21 | XEO Freeze | Ken Liu | [0.2.0](../games/freeze/xeo-freeze.apk) |
| 22 | XEO Mochi | Ken Liu | [0.2.0](../games/mochi/xeo-mochi.apk) |
| 23 | Sky Gull | Max Gao | [0.2.0](../games/sky-gull/xeo-sky-gull.apk) · [源码](../games/sky-gull/java/SkyGullGame.java) |

大厅卡片的署名来自 [games/catalog.json](../games/catalog.json) 的 `rightsHolder`。17 款原 APK 的签名和内容保持不变，封面取自各自原包。对外发布或分发改编版前需向相应权利人确认授权。

## 相机安装方向

2026-12-17 摄像头相对前一次安装转了 180°。外接 DCXIN Camera 的 HAL 仍报 90°。Debug 预览抵消 HAL 旋转，默认关闭「倒装补偿」。游戏统一按正立 YUV 输入，只有显示层做水平镜像。Prism Party 的着色器、运动分区和跟踪输入同步切换。SDK 0.3.0 AAR 没有改动。

同一块 Orange Pi 通过无线 ADB，先后用 Debug 启动参数 `--ez inverted true`、`--ez inverted false` 各采集约 7 秒。旧方向五次逐秒抽样的有效关节总数为 3、2、1、0、1，新方向为 30、26、30、30、33，预览约 60 FPS。新方向检测到 3～4 人，以上为所有检测结果合计。两轮均未进入 READY，不能作为单人全身关节有效率或动作准确率。现场只读数值，未导出相机画面。后续板端记录显示 Angry Me 板端版打开并释放相机，Bag Dodge LIVE 以 `inverted=false` 启动 RKNN，取景绘制为 320×180。17:02:06，系统报告外接相机服务 external/0-4 退出，Bag Dodge 收到相机错误 4。同秒设备重新枚举，17:02:17 系统相机再次连接。服务退出原因和长时间稳定性待查。

**按当前板端方向安装**时使用下列组合。原包仍保留提交时的方向。Launcher 在同一卡片优先选择本地适配版本。Half Duel 的独立双人相机使用固定原包中 `inverted` 偏好的新默认值，构建时校验原包摘要和唯一指令。Angry Me、Fish Gates 和 Sky Gull 由仓库源码编译。Super Me 使用独立相机逻辑，构建时检查原包摘要及唯一的相机调用，调整倒装参数。Beat、Drift、Freeze、Mochi 沿用作者的回合逻辑，接入当前游戏外壳和校准取景。以上九款使用单独的 `.board` 包名和数据目录，系统桌面直接打开原包仍沿用原方向。

```sh
./shared/build.sh
./shared/build.sh all --tracked
./shared/build.sh all --board
adb -d install --no-incremental -r build/xeo-launcher.apk
for id in prism-party strike-club hoop-rush x-dash wind-whisper rom-blocks; do
    adb -d install --no-incremental -r "build/xeo-$id.apk"
done
for apk in build/tracked/xeo-*-tracked.apk build/board/xeo-*-board.apk; do
    adb -d install --no-incremental -r "$apk"
done
```

## 本地头像版

Prism Party、Strike Club、Hoop Rush、X Dash、Wind Whisper 和 Rom Blocks 的常规安装包直接提供主玩家追踪与头像。Everything Drums、Float Friends、Radio Fit、Fruit Rush、Coast Rally、Pulse Punch、Bag Dodge 和 Juggle Pop! 另有本地头像版。Half Duel 保留原作双人相机。Angry Me 使用自带的体感和头像拍摄功能。只装原版时，Launcher 仍能启动原版。两版并存时，Launcher 在同一卡片标注 **LIVE** 并优先打开头像版，系统桌面可分别打开。新包使用本地调试签名，独立保存数据、相机权限和偏好设置。

从仓库根目录构建。本机使用 Android Studio 内置的 dexlib2 和 Guava，可通过 `ANDROID_STUDIO_HOME` 指向安装包的 Contents 目录。脚本先核对原包哈希、签名、16 KB 对齐、启动入口和封面，再把作品特有的 Java 字节码和资源与当前 XEO 游戏外壳、固定 AAR 一起打包。其中 Juggle Pop! 使用下文列出的固定源码和原包资源，其他七款使用原包中的游戏代码。更新原包时须检查游戏接口，优先使用创作者提供的源码重新构建。

```sh
./shared/build.sh
./shared/build.sh all --tracked
python3 -B tests/console/tracked.py
adb -d install --no-incremental -r build/tracked/xeo-float-friends-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-everything-drums-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-radio-fit-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-juggle-pop-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-fruit-rush-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-coast-rally-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-pulse-punch-tracked.apk
adb -d install --no-incremental -r build/tracked/xeo-bag-dodge-tracked.apk
```

### 校准与站位提示

2026-12-17 更新大厅首选的 15 款游戏。找人、校准和加入时用[站位框](../shared/sport/StanceFrame.java)标出建议位置。镜像只做一次。淡紫色角标和头肩轮廓帮助玩家找到位置，金色提示校准或调整动作，薄荷绿色表示已识别或该侧已就绪。框外两侧压暗，中央保留原色。角标不参与骨骼识别、加入判定或计分。

2026-12-18 更新 22 个使用 ROM Motion 0.3.0 的大厅首选包。高清版 AAR 摘要前缀为 `39911951`。取景、头像和上半身裁剪使用与骨骼结果相同的 1280×720 采集帧。头图和上半身图分别最高 128×128 和 384×288。游戏内窗口大小和站位框保持原样。远处人脸的实际细节取决于入镜大小、光照和对焦。

- 采用[左下角取景窗](../shared/sport/FramingView.java)的游戏在 720p 采集时使用最高 1280×720 的预览，在 1440×810 逻辑画布上按比例显示为 384×216。暂停时用半透明遮罩保留游戏场景，取景窗居中显示为 448×252。图标模式只关闭游玩头像，触屏射箭不开相机。
- Super Me Ink 板端版把独立的镜像显示缓冲从 320×180 改为 1280×720。[原生绘制](../shared/tracked/ink_mirror.cpp)直接按显示缓冲的行跨度写入 RGBA，水平镜像一次，保留原作的动作坐标和时序。
- Prism Party 的计分模式把角标直接画在镜像游戏画面上。Free Play 不要求站位，保留原有滤镜和多人自由活动空间。
- [Half Duel 板端版](#half-duel) 共用一幅 704×396 的镜像画面，左右各画一组角标和加入进度。Fruit Catch 和 Don't Pop! 保留压暗的场地，Buzz Off! 的主画面本身是相机，校准时用游戏封面打底，避免双重镜像。
- 现场图像只留在板端内存。共享取景窗在退出、暂停采集或断帧 250 毫秒时清空。主机以合成画面检查角标、镜像、遮罩、残帧和双人状态。实机需复测各游戏的文字遮挡、不同光照下的可读性、校准和离场恢复。

ROM Motion 0.3.0 首次锁定和重建站姿需要头部、肩髋、膝盖和脚入镜。站在角标之间，站稳约一秒。校准后，双肩与髋部仍能稳定匹配时，头脚出框不触发暂停。投篮、射箭等动作只使用自身所需的有效关节，关节缺失时不沿用旧坐标。

[站位提示](../shared/sport/PositionGuide.java)根据画面中的肩宽、躯干高度和横向位置给出建议，未测量实际距离。连续偏离 450 毫秒后提示 **Take a step back**、**Step closer** 或 **Move to the center**。距离本身不触发暂停。已开始的回合失去有效输入时立即阻断计分、计时和跨帧动作，220 毫秒后提示，连续 2 秒未就绪再显示全屏 **Game paused** 和返回中央的引导。初次找人不显示暂停。SDK 仍在失去匹配 800 毫秒时释放单人锁，之后需要重新校准并确认。

2026-12-18 在同一块 Orange Pi 5B 上，冷启动 Super Me 后第 13、17、21 秒分别读取 SurfaceFlinger 最近约 126 帧的时间戳。旧版 320×180 相机层为 15.9～16.1 FPS，高清版 1280×720 为 15.5～15.6 FPS，两版游戏界面均约 60 FPS。相机层帧率只表示画面更新频率。另在 Angry Me、Wind Whisper 和 X Dash 的实机取景日志中确认 1280×720。真人远距离人脸清晰度仍待现场评价。

[板端合成测试](../tests/console/DetailCheck.java)用色条和单像素线验证同帧采样、180° 转向、头像裁剪、镜像、颜色和回调清零。先安装对应的 Super Me 板端版，在没有同名测试包时运行以下命令。测试会中断 Super Me，完成后移除本次测试包。默认只跑合成画面。已授予相机权限时，在 `instrument -w` 后加 `-e menu true` 可启动真实取景，模拟二级选择、教学、对局和排名状态，检查 Back 回首页及 Esc 退出。

```sh
./tests/console/build.sh
adb -d install --no-incremental -t build/test-superme.board.apk
adb -d shell am instrument -w com.xeo.check.superme.board/dev.romlive.debug.DetailCheck
adb -d uninstall com.xeo.check.superme.board
```

2026-12-17 板端逐款启动 15 款游戏，确认相机连接后按 Back，最终大厅在前台，相机空闲。八款 LIVE、Wind Whisper、X Dash、Hoop Rush、Strike Club 和 Angry Me 的日志均有 320×180 取景绘制记录。Wind Whisper 切换三次头像设置，三次都有新预览。Coast Rally LIVE 首次运行补授相机权限。Half Duel 和 Prism Party 直接绘制主画面，本次以相机会话验证启停，未导出现场画面。

首页按 Menu 或点 **View** 切换上半身、头图和图标。Prism Party 已显示完整镜像，保留 **Live portrait** 开关。小窗只跟随当前主玩家，位置条按镜像方向标记所在位置。锁定超时后回到中央，举右手齐肩 1 秒或按 OK 确认，再按游戏自己的提示继续。头像仅保留在板端内存。Radio Fit 保留原作的联网权限和明文 HTTP 设置，头像接入适用于 RK3588S 的外接 USB 摄像头路径。独立的手机前置相机模式未改动。

## 23 款游戏

### Sky Gull

Max Gao 的单人飞行游戏。在 All Games 或 Action 选择 **Sky Gull**，点 Play，右手举至肩高保持 1 秒加入。双臂抬至肩高后向下拍动，海鸥会上升一次。再次抬臂才能继续拍翼。每穿过一道障碍得 1 分，撞上障碍或落到下方边界即结算。最高分保存在本机，可选择 Retry 重开或 Menu 回到游戏菜单。

运行 `./shared/build.sh sky-gull` 校验并复制 0.2.0 原包，用 `./shared/build.sh sky-gull --board` 从源码构建板端版。大厅优先启动 `com.xeo.games.skygull.board/com.xeo.SkyGullGame`。首次进入玩法时允许相机权限。

### Fish Gates

Max Gao 的水闸救鱼游戏位于 Action 分类。选择 Solo 或两人轮流，每人 45 秒。右手举至肩高一秒加入。左右移动选闸，下蹲开闸，站起关闸。每救一条鱼得 1 分，救下整群另加 2 分。第二位玩家按 OK 后重新校准。下蹲深度使用髋部和脚踝，膝盖被遮挡时仍可继续。

### Ken Liu 的五款游戏

| 游戏 | 玩法 |
| --- | --- |
| Super Me | Ink 版，体感选择、单人挑战和排名，使用冲击波、激光和护盾 |
| XEO Beat | 100 BPM 共 32 拍，按左右提示举手后向下击鼓 |
| XEO Drift | 左右移动穿过 18 道绿色门，争取连续通过 |
| XEO Freeze | 模仿企鹅做出 10 个姿势，每个保持 1 秒 |
| XEO Mochi | 两只手各控制一个碗，横移接住 20 轮落下的麻薯 |

2026-12-18 用 Ken Liu 的 `xeo-super-me-ink.apk` 替换原 Super Me，保留目录 ID `super-me`。原包为 `com.xeo.games.supermeink`，大厅优先打开 `com.xeo.games.superme.board/com.xeo.SuperMeInkGame`。板端包名与旧版相同，可直接覆盖更新。第二次提交的原包仍标为 0.2.0，以 SHA-256 前缀 `2cf4bb8a` 区分。板端版 0.3.1 在片头结束后开启 720p 取景，沿用作者的体感菜单和本地排名。[返回适配](../shared/tracked/InkBack.java)复用游戏自身的回合初始化与玩家重置。

六款 0.2.0 原签名游戏与板端版分开保存。除 Super Me 外，其余五款板端版均为 0.3.0。运行 `./shared/build.sh fish-gates --board` 可单独构建，其他游戏替换为 `super-me`、`beat`、`drift`、`freeze` 或 `mochi`。首次进入玩法时需允许相机权限。

### Rom Blocks

在 All Games 或 Action 选择 **Rom Blocks**（© Quentin Liu）。站到取景框中央，右手举至肩高保持 1 秒加入。左右移动一格后先回到中央，再向同侧移动。举高双手，放下一只手向该侧旋转，两手一起放下快速落块。下一次操作前重新举起双手。

填满一行可消除，连续消行、快速落块和踩准节拍都有加分。每消除 8 行升一级，方块堆到顶部无法生成时结算。双手在胸前靠近保持 2 秒休息，举过头顶约 0.6 秒继续。按 Back 返回游戏首页，再按一次回大厅。

分别用 `./shared/build.sh rom-blocks` 和 `./shared/build.sh launcher` 构建。入口为 `com.xeo.RomBlocksGame`。游戏配乐在本机实时合成。休息时音乐和游戏暂停，举手时长继续由相机帧时间计算。

2026-12-18 在 Orange Pi 5B 覆盖安装 0.3.0 大厅、16 款首选游戏和 0.9.1 调试台，18 个 APK 与本地 SHA-256 逐项一致。从 All Games 实测 Rom Blocks 卡片显示 © Quentin Liu 和 Play，可进入单人菜单并按 Back 返回大厅。系统桌面仍是 Launcher3。Android 当时报告 0 台相机，未测试实时预览或真人动作。首次开始游戏时需允许相机权限。

### Bag Dodge

在 All Games 或 Sports 打开 **Bag Dodge**。站在画面中央，右手举至肩高保持一秒，左右移动躲避沙包。Leo Yan 提供的 0.2.0 原签名包和封面保存在仓库，大厅在当前板子上打开 `com.xeo.games.bagdodge.tracked`。

### Wind Whisper

**《风语者·关山》**（© Oscar Xu）在 All Games、Sports 和 Action 中显示为 Wind Whisper。入口为 `com.xeo.WindWhisperGame`，构建用 `./shared/build.sh wind-whisper`。选择弓种（左右或数字键 1～4）、磅数（点击磅数或按加减键），可直接开始，或点「配置箭袋」选择预设和调整配比。预设空位用靶头补齐。

- **体感**。全身入镜站定，右手举至肩高一秒加入。双手在胸前靠近搭箭，向两侧拉开，转头左右瞄准、左手控制高低，右手向内快速回收撒放。举高右手切换箭头。每次射击或遮挡后重新合手。SDK 只提供二维关节，游戏用肩宽估算拉距，无法直接测量米数和手指松弦。
- **鼠标或触屏**。在目标上按住并向下拖约 200 像素拉满，松开发射。滚轮或点右下切换箭头。此模式不启动相机。
- **守关**。靶场三箭后，举右手一秒、按 OK 或点击过场继续。风谷每波 20 秒，宽刃射疾行兽，破甲锥攻石甲兽。三波累计击杀至少六只过关。关山之主有 660 点生命，瞄准眼睛或胸口发光处，咆哮时用钝击或射中核心打断。城墙耗尽或箭袋打空则失败。回合中按一次 Back 保存本机最高分并回到游戏首页，再按一次返回大厅。自然结束时仍显示结算页。配装编辑页按 Back 收起编辑。
- **试玩范围**。本版实现四把弓各三档磅数、四种箭头和自动幕间补给，按设定公式处理破甲和伤害。数值表与平衡清单有冲突，例如 70 磅清弓配靶头满弓破甲值为 54，仍可穿透护甲 50。保留公式结果，未强制特定装备。只记录本机最高分。暂未提供索箭位移、独立试拉、幕间换弓或完整排行榜。


### Prism Party

1～4 人可以同时站进同一画面。摄像头的 720p 画面实时镜像显示，叠加着色器、虚拟物体和粒子。64×36 运动网格检测局部变化。手、身体或衣服移动都能触发目标，所有人共用团队分数。主玩家头像与跟踪来自同一相机帧，显示一位主玩家的位置。其他人可以共同触发目标，旁人移动或光影变化仍可能参与计分。Free Play 始终显示滤镜，三个计分模式只在主玩家就绪后计时，跟踪中断时暂停。

| 模式 | 玩法 |
| --- | --- |
| Free Play | 方向键或屏幕箭头切换 12 种效果。按确认或点 Auto Shuffle 启停 15 秒轮播，进入应用默认关闭 |
| Bubble Burst | 30 秒内碰破上浮的气泡，每个计 1 分 |
| Color Rush | 触碰与提示同色的圆，每次命中计 1 分并切换目标 |
| Freeze Party | 每轮跳舞 4 秒、定格 2 秒，完成一轮计 10 分，30 秒结算 |

滤镜依次为 Stretch Up、Squish、Bubble World、Twister、Funny Mirror、Kaleidoscope、Rainbow Trails、Pixel Pop、Jelly Dance、Neon Motion、Time Echo 和 Confetti Storm。点左下角 Game Menu 回到模式选择。

### Half Duel

2026-12-16 替换为同版本 0.2.0 新构建，SHA-256 前缀为 `c8ff9fc6`，署名 © Hope Zhou。新版已核对原签名及封面，双人实机体验待复测。

在 All Games、Party 或 Action 选择 Half Duel。Android 应用名为 `1/2`，原包入口为 `com.xeo.HalfDuelGame`。两名玩家同屏参与。沿用创作者的双人相机和画面分区，避免单人跟踪覆盖双人输入。

2026-12-17 在 Launcher 首选的 `com.xeo.games.halfduel.board` 中更新 Fruit Catch、Don't Pop! 和 Buzz Off! 的双人恢复逻辑。两人各站一侧，各自举右手到肩高保持 1 秒，可以先后加入。校准时居中分区取景，分别显示 P1、P2 的加入进度。偏离时先在对应半屏提示，超时后显示全屏暂停引导，请各自站回所在半区中央。Don't Pop! 会分别记录站姿。请从大厅进入，系统桌面的原签名包保持原样。

- 任一侧短暂遮挡时冻结计时、计分和倒计时，清除未完成的动作轨迹。同一侧在 2 秒内恢复匹配时自动继续，恢复首帧只更新位置。持续匹配到人但缺少必要关节，或 Buzz Off! 两人过近时，保留确认和校准，等站位恢复。
- 连续 2 秒无法匹配到一侧玩家时，只解除该侧锁定并清除该侧站姿。另一人无需再举手，两侧得分保留。缺席方重新确认后倒计时继续。双方都离开、手动暂停或退出采集时仍需双方重新确认。

原版倒计时中一次丢帧、对局中约 230 毫秒的跟踪丢失或超过 320 毫秒的过期帧均可能触发双方重置。板端版在[四处调用点](../shared/tracked/half/LinkDuel.java)接入[分侧恢复](../shared/tracked/half/DuelRecovery.java)，沿用原包的选人、动作和计分逻辑。构建校验固定原包及调用点，`Api.java` 只供编译。ROM Motion 0.3.0 的主玩家接口未改动。

用以下命令在板上复测，最后一行可追加 ADB 序列号。测试核对已安装 APK 摘要后加载其中的游戏逻辑，输入合成骨骼，不占用相机。

```sh
./shared/build.sh half-duel --board
adb -d install --no-incremental -r build/board/xeo-half-duel-board.apk
./tests/console/duel.sh
```

2026-12-17 三种玩法均通过板端合成回归，覆盖先后加入、候选顺序变化、倒计时遮挡、左右轮流短缺及超时、单侧重新加入、延迟帧、双人离场和手动暂停。另测了缺髋部关节和两人距离过近。更新前两段 Half Duel 相机会话分别持续 53 秒和 187 秒，期间系统未记录断开。17:26:54 相机空闲时系统另有一次移除和重新添加记录。真人双人对局、交叉换位和 USB 长时间稳定性仍待验证。

### Juggle Pop!

在 All Games 或 Party 选择 Juggle Pop!，入口为 `com.xeo.JugglePopGame`。0.7.0 原版与 0.9.0 LIVE 版可并存。大厅优先打开 LIVE 版。原版数据与签名保持不变。

[Actions 构建](https://github.com/xeolab/juggle-pop/actions/runs/49752781383/artifacts/16976982135) 的签名与板上原版不同。[对应提交](https://github.com/xeolab/juggle-pop/commit/9e4b87d90741b65eb2683725f216ae5a935ddaee) 的自动恢复仅覆盖手机前摄。LIVE 版复用已核对相同的原包资源，按[源码表](../shared/tracked/juggle-sources.tsv)逐文件验证 Git 对象哈希，应用[板端补丁](../shared/tracked/juggle.patch)后编译。首次执行 `./shared/build.sh juggle-pop --tracked` 需要有该私有仓库读取权限的 GitHub CLI。源码仅缓存在 `.local/xeo/juggle-9e4b87d/`。运行 `bash tests/console/juggle.sh` 可对比原有及修正后的 USB 行为。

两种模式都要先举右手到肩高保持 1 秒。已加入的玩家进入 HOLD 时冻结回合，清空待接球和手部轨迹。同一 ID 在 800 毫秒前恢复时，首帧只恢复手的位置。超时或换人后，站回中央并重新举手 1 秒或按 OK 确认一次。

### Float Friends

在 All Games 或 Party 选择 Float Friends，选好角色后按提示加入，用身体动作拍起气球。包名为 `com.xeo.games.floatfriends`，入口为 `com.xeo.FloatFriendsGame`。单独构建原包用 `./shared/build.sh float-friends`，本地头像版追加 `--tracked`。

### Everything Drums

在 All Games 或 Party 选择 Everything Drums，进入后依照提示选音色、举右手加入。原版保留创作者内置的 SDK，另有可并存的本地头像版。

### Fruit Rush

在 All Games 或 Action 选择 Fruit Rush。单人举右手保持 1 秒或按 OK 开始，60 秒内用任一只手划过水果得分，切中香蕉可获得强化效果。游戏入口为 `com.xeo.FruitRushGame`。LIVE 版首次开局需要单独允许摄像头权限。

[原签名 APK 0.2.0](../games/fruit-rush/xeo-fruit-rush.apk) 的版权归 Camilla Xue 所有。运行 `./shared/build.sh fruit-rush` 校验并复制原包，再运行 `./shared/build.sh launcher` 更新大厅封面和署名。

### Coast Rally

在 All Games 或 Sports 选择 Coast Rally，按 **Play Tennis** 进入单打。右手举到肩高保持 1 秒加入，左右挥拍发球和控制回球方向。每两分交换发球权，玩家和电脑谁先得 7 分谁获胜。

[Coast Rally 0.2.0 原包](../games/coast-rally/xeo-coast-rally.apk) 版权归 Camilla Xue 所有，入口为 `com.xeo.CoastRallyGame`。运行 `./shared/build.sh coast-rally` 校验并复制原包，追加 `--tracked` 构建带镜像取景和头像的本地版本。两个版本分别申请相机权限。

原游戏的 `Match.pause()` 会清除加入状态和待处理的挥拍。Coast Rally 和 Fruit Rush 的 LIVE 版通过 [GuestRound](../shared/sport/GuestRound.java) 适配已校验的原包。原游戏仍会清除旧手势。SDK 0.3.0 的 [PlayerRecovery](../sdk/README.md#短时遮挡与回合恢复) 判定同一玩家恢复后，首帧只重建输入，再恢复本局的加入标记。升级任一原包时需复核游戏字段并重跑 `tests/console/tracked.py`。

### Pulse Punch

在 All Games、Sports 或 Action 选择 Pulse Punch。单人举右拳至肩高保持 1 秒加入，跟随《Neon Jab》的节奏，在圆环收拢时用对应的手击靶。结算页显示准确率和最高连击。

[Pulse Punch 0.2.0 原包](../games/pulse-punch/xeo-pulse-punch.apk) 版权归 Aldis Kong 所有，入口为 `com.xeo.PulsePunchGame`。运行 `./shared/build.sh pulse-punch` 校验并复制原包，追加 `--tracked` 构建独立 LIVE 版。两版使用各自的相机权限和游戏记录。

### Angry Me

在 All Games、Action 或 Party 选择 Angry Me。进入体感模式后，双手放在胸前稍微分开并保持 1 秒，平展双臂起飞。双臂同时下扇增加升力，抬起后可再次扇动。三次机会内击落紫毛怪即可获胜。无摄像头时选择「使用按键」，点「确认起飞」和「扇翅」控制飞行，按 Back 返回大厅。

作者为 William Wang。RC5 使用[原签名 APK 0.2.0](../games/angry-me/xeo-angry-me.apk)，SHA-256 前缀为 `37099f03`。游戏通过 [AngryMeGame](../games/angry-me/java/AngryMeGame.java) 接收体感帧，在 Android WebView 中加载[离线场景](../games/angry-me/assets/flight.json)。场景与封面已和原 APK 逐字节核对。首次进入会请求相机权限。

执行 `./shared/build.sh angry-me` 校验并复制原包。使用 `./shared/build.sh angry-me --from-source` 可用当前 SDK 独立编译源码，输出 `build/from-source/xeo-angry-me.apk`。验证包采用本地签名，不能直接覆盖作者签名的同包名应用。

### Radio Fit

在 All Games 或 Sports 选择 Radio Fit。收录的是[创作者原包 0.5.0](../games/radio-fit/xeo-radio-fit.apk)，入口为 `com.xeo.RadioFitGame`。清单声明相机和联网权限，并允许明文 HTTP。尚未验证实际网络行为。运行 `./shared/build.sh radio-fit` 会校验并复制原包，更新卡片还需重建 Launcher。

板端首选 Radio Fit LIVE 0.6.0。2026-12-18 的 [回合恢复修复](../shared/tracked/RadioRecovery.java) 已随 RC3 发布，单独构建可使用 `./shared/build.sh radio-fit --tracked`。原游戏的跟踪回调与 150 ms 画面超时检查都会清空加入状态。修复后，肩髋和手腕仍可见时，Easy 的前屈判分沿用原作，无需看见脸。发生短暂 HOLD 时冻结节拍并取消待判动作，同一玩家在 800 ms 以内恢复后继续。达到 800 ms 或换人时需要重新确认，已加入的回合确认一次即可。未加入、手动暂停和手机相机仍沿用原流程。

板端回归使用 Easy 的 Classic 8 前屈节拍和合成关节，不打开摄像头。先安装上述 LIVE 版，确认没有同名测试包，再运行以下命令。测试会切换前台，结束后移除临时测试包。

```sh
./tests/console/build.sh
adb -d install --no-incremental -t build/test-radiofit.tracked.apk
adb -d shell am instrument -w -e game RadioFitGame com.xeo.check.radiofit.tracked/com.xeo.Check
adb -d uninstall com.xeo.check.radiofit.tracked
```

### 三款运动游戏

进入后站在中央，保持头和双脚同时入镜。主玩家完成站立校准，倒计时结束才开始计分。首页按 Menu 或点右下角 **View** 循环切换 **Upper body**（默认）、**Head** 和 **Icon**，设置在各游戏内保存。图标偏好保留，找人和校准时仍显示实时取景。

- 左下角显示本回合的 P1～P4、镜像小窗和位置条。小圆点跟随髋中心左右移动，竖线表示画面中央。头像暂不可用时显示图标。每次只跟踪一人。
- 上半身小窗以肩膀和髋部为中心，显示头部、躯干与手臂。通过同一帧的关节位置扩大取景，收手后平滑缩回。手臂遮脸时继续显示动作。另一人的头部关键点进入窗口时暂停输出该帧。取景范围受相机边缘限制。
- 同一主玩家短暂缺图或在头图模式下遮脸时，保留最近 600 ms 内的清晰图像。进入 HOLD 立即暂停输入和计分，头像最多再保留 220 ms，且总图龄不超过 600 ms。短暂恢复不重复倒计时，长时间中断会重新倒计时。换人、关闭头像、暂停应用或释放锁定时清空。达到 0.8 秒未匹配会释放锁定。原玩家回到中央站稳后，举右手齐肩保持 1 秒，或按 OK 继续。此操作只确认参与意愿，无法验证是否为原玩家。
- 多人轮流时由下一位站到中央并确认，SDK 重新选人。画面仅在板端内存使用。

| 游戏 | 操作与规则 |
| --- | --- |
| Strike Club | 侧移瞄准，手放到髋附近再向前上方挥出。十局轮流，每局最多两球，末局全中或补中有奖励球。全中加后两球，补中加后一球，奖励未确定时累计栏暂空。X 为全中，/ 为补中，- 为零瓶。结算按总分排名，支持并列。采用十瓶计分，未模拟现实球馆的踩线犯规和裁判流程 |
| Hoop Rush | 双手在胸前短暂停住，再向上举腕投篮。每人 60 秒，前 45 秒每球 2 分，最后 15 秒每球 3 分。以出手时间定分值，压哨球落定再结算。显示比分、命中数、出手数和最长连中 |
| X Dash | 左右跨步换道，回中回到中道。跳过橙色矮栏，下蹲通过粉色高门。每米 1 分，金币每枚 25 分。初始 3 颗心，受撞后保护 2 秒，结束保存本机最高分 |

保龄和投篮根据站位、挥臂方向和速度做适度瞄准辅助。球、瓶、篮圈和篮板用 Bullet 刚体近似模拟。单目相机无法直接量出真实前后深度或三维球速。

### 球类画面、物理与音效

- Hoop Rush 使用独立的 80×48 球面网格，球缝凹陷、颗粒与高光跟随球体旋转。入网时菱形球网拉伸并回弹。出手声随力度变调，碰筐、打板、落地、普通入网和空心入网分别播放。只有球向下过筐且此前未碰筐或碰板才触发空心音效。
- Strike Club 的出手速度为 5.15～7.25 m/s。前段滑行，10 米后摩擦增大。摆臂方向和左右手影响侧旋，球瓶碰撞后留出倒瓶时间。落球、持续滚动、入沟、首撞和后续倒瓶分别发声，暂停或撞瓶时停止滚动声。首撞录音已包含整组球瓶倒下的声音，开始倒瓶 0.8 秒后至多补一次较轻的尾声。
- [物理层](../shared/physics/world.cpp)按每个子步的接触冲量生成事件，限制持续接触重复发声。球场实录已经截取并保存在各游戏的 assets 目录，构建不需联网。可用 `adb -d logcat -s XeoSport XeoAudio XeoPortrait` 查看实际出手、播放请求及每五秒的头像统计。缺图数、使用上次图像的帧数和图像过期次数分别记录，日志不包含像素。

#### 大厅配乐与操作音

- [《Violet Drift》](../shared/audio/lobby.py) 是为紫色星轨大厅创作的 16 小节循环配乐。电钢琴、合成器铺底、贝斯和轻鼓点均在构建时合成，无外部录音、采样或 MIDI。速度为 96 BPM，40 秒一轮。延迟和尾音跨循环点叠加，仅 Launcher 打包 `lobby.wav`。
- [X 开场动画](../shared/java/Shell.java) 在第 250 毫秒触发 [品牌音效](../shared/audio/compose.py)。前 200 毫秒留白，随后两次掠过声跟随 X 的两圈旋转，光环展开时以 D 大调和弦收尾。按混音时间计算，声音在开场后 2.11 秒结束。实际声画同步还受播放设备延迟影响。
- [共用片头](../shared/java/Shell.java) 在 1.90 秒停稳，3.15 秒开始淡出。即使已完成加载，也在 3.36 秒进入大厅或游戏，3.60 秒完成画面淡入。Half Duel 板端版沿用自己的粒子动画，在相同时间段静态展示标志。原签名包保持原样。
- 开场动画结束后，音乐用 750 毫秒淡入。进入游戏或切到后台时在 120 毫秒内淡出。返回同一大厅实例时从上次位置续播。配乐增益在 [CueMixer](../shared/java/CueMixer.java) 的 `LOBBY_LEVEL` 设置。
- [共用提示音](../shared/audio/compose.py) 使用 14 毫秒起音，翻卡为 92 毫秒的 330 Hz 单音，确认采用 294、440 Hz 两个上行音。板端版和 LIVE 版在提取游戏资源后再写入提示音。Bag Dodge 只替换导航和品牌声，保留自带的启动、节拍和玩法反馈。
- `./tests/run.sh` 检查混音峰值、循环边界、淡入淡出、续播与独立开关。`python3 -B tests/console/tracked.py` 检查八款 LIVE 包的共用音效和创作者资源。板端听感需在相同音量下对比连续翻卡、切换分类、确认和进出游戏。

#### 实录来源和音频排查

- 篮球使用 [fattirewhitey 的户外投篮](https://freesound.org/people/fattirewhitey/sounds/381410/) 和 [kyles 的打板、落地录音](https://freesound.org/people/kyles/sounds/450722/)。保龄球使用 [driftworks 的球道滚动](https://freesound.org/people/driftworks/sounds/128969/) 和 [juskiddink 的球瓶近场录音](https://freesound.org/people/juskiddink/sounds/82358/)。前三段为 CC0，最后一段按 CC BY 4.0 署名。来源、授权链接和编辑说明随两款 APK 的 `assets/LICENSE-audio.txt` 交付。
- [剪辑脚本](../shared/audio/sports.py)记录每个片段的起点、长度、高通频率和目标峰值。需要重剪时，用数字 ID 命名 Freesound 的 HQ MP3 预览，在已安装 ffmpeg 的主机执行 `python3 shared/audio/sports.py 录音目录`。碰筐、入沟等反馈按听感选用相近的实录撞击声。滚动声在循环点交叉淡化。
- [Shell](../shared/java/Shell.java) 在接受输入前加载 24 kHz 单声道 PCM。大厅、自研游戏和 LIVE 外壳共用 [CueMixer](../shared/java/CueMixer.java)，25 ms 内同一音效合并，音量渐变，混合输出峰值限制为 25800。前台使用一条 48 kHz AudioTrack，启动预填充，退到后台时淡出游戏声并保留启动和返回提示音尾部。创作者原签名包与游戏自带的独立播放器保持原样。
- 查看 `adb -d logcat -s XeoAudio AudioFlinger`。暂停日志的 peak 为输出 PCM 峰值，underruns 是播放期间的缓冲欠载数。输出设备的阻塞、扬声器失真或蓝牙延迟需要另外排查。切换输出设备做对比时保持系统音量一致。

## 开发与验证

在仓库根目录执行。沿用 [Android 工具链](../README.md#构建和安装)。首次构建运动游戏会准备模型依赖，保龄球和投篮还会按 SHA-256 校验并构建 Bullet 3.24。封面图标生成使用 macOS 的 sips。

```sh
./shared/build.sh
./shared/build.sh prism-party
./tests/run.sh
./sdk/verify-game.sh
./shared/package.sh
./tests/console/run.sh 设备序列号
./tests/console/cycles.sh 设备序列号 13 --menus
./tests/console/cycles.sh 设备序列号 20
./tests/console/filters.sh 设备序列号
```

- 运行 `./shared/package.sh` 可将已有签名安装包、操作说明和 SHA-256 清单打包到 `build/xeo-demo.zip`。开发用 AAR 单独保留在 build 目录。
- [大厅](../launcher/java/Home.java)、[通用输入与动效](../shared/java/Shell.java)、[封面及生成提示词](../shared/covers/README.md)和[合成音效](../shared/audio/compose.py)独立维护。品牌标志取自提供的 XEO SVG，字体为 Outfit 和 Geist。
- [派对相机](../games/prism-party/java/Mirror.java)处理 Camera2 和 OpenGL ES 3。[预览适配器](../sdk/preview/PreviewTracking.java) 在镜像流关闭 Image 前提交同帧像素，由 AAR 的 LivePose 与 MotionProcessor 处理。该适配器依赖固定版本的内部接口，仅随 Prism Party 编译。四款自研运动游戏通过[共用的运动游戏基类](../shared/sport/Sport.java)消费 [ROM Motion 0.3.0](../sdk/README.md) 公开回调。为节省运算，游戏关闭面部推理。当前候选配套 ROM Live Debug 0.9.1。
- [AAR 锁定文件](../sdk/rom-motion-0.3.0.sha256)记录本次联调包。若不同工具链或目录的 Debug 原生库导致重建哈希不同，优先复用已验证的 AAR。升级 SDK 时分开构建，核查差异、跑回归并单独更新锁定文件。
- 测试前确保 23 款游戏在大厅可用，关闭其他相机应用。三款运动游戏与对应仪器测试包需使用相同签名。run.sh 使用临时 instrumentation 包注入合成动作，在实际游戏场景里运行到结算，随后卸载测试包。
- cycles.sh 加 `--menus` 时逐项检查启动入口、Back 返回和相机空闲状态。默认模式还会进入玩法并检查相机归属、返回首页时的相机释放和再次返回大厅，需要先在板上授权。执行中请勿操作手柄。filters.sh 从大厅启动 Free Play，检查 12 种效果和轮播开关的渲染日志。三个脚本均不保存现场图像。
- 开发日志可用 `adb -d logcat -T 1 -s XeoParty XeoGL XeoGame RomLive` 查看。渲染帧率、跟踪帧率和玩家实际感受到的延迟需要分开评估。
- 玩法方向参考 [Mirrorama](https://www.nexplayground.com/games/mirrorama) 和 [Bowling Strike](https://www.nexplayground.com/games/bowling-strike)。十瓶计分参照 [IBF 规则](https://bowling.sport/universal-playing-rules-chapter-2/)。本包用于本地演示，对外分发前需复核[模型和运行库许可](pose-v04.md)。

## 2026-12-16 RC4 复测

- 大厅、Hoop Rush、Strike Club 和 Debug 0.9.0 已上板。大厅快速导航时录得 PCM 峰值 11832，播放期间欠载 0 次，应用队列目标 100 ms。系统曾记录蓝牙 A2DP 输出线程阻塞 755 ms，当时尚未确认单个应用的路由。未改动系统音量、蓝牙连接或音频输出设置。
- 合成测试用显式的站立与居中输入，避免将无效的横移量传给篮球。三人 66 次投篮、四人 80 次保龄球均通过并列结算。日志确认出手、空心入网、落地、滚动、撞瓶及倒瓶声音请求。扬声器听感、真人动作和长时间连续运行仍待验证。
- 安装临时测试包时发生过一次[内核异常与重启](environment.md#2026-12-16-安装期间重启)，已用非增量安装恢复 Strike Club。小屏未枚举，见[直连测试](xeo-eye.md#从-orange-pi-验证直连)。

## 2026-12-16 同版本更新

- Launcher 0.2.0、Debug 0.8.0、SDK 0.2.0（AAR 哈希前缀 `5a7dd5e4`）。板端 15 个相关安装包与本地 SHA-256 一致。Hoop Rush、Strike Club、X Dash、Everything Drums LIVE、Float Friends LIVE、Radio Fit LIVE 和 Juggle Pop! LIVE 的相机日志均确认找人时绘制 320×180 取景，Back 后回到大厅，相机空闲。Fruit Rush LIVE 仅验证首页与返回，首次相机授权待确认。
- Juggle Pop! 0.8.0 在 USB 模式下可复现 HOLD 或 150 毫秒断帧导致重新加入。板端修正版在两种玩法下通过主机合成 50、149、150、350、799 毫秒遮挡、800 毫秒超时、换人、断开举手和计分检查。同签名仪器测试用合成帧验证 500 毫秒中断恢复、换人后一次确认、镜像及过期清空。临时包已卸载。尚未做真人遮挡和连续接球验收。

- 上半身小窗随 SDK 0.2.0 同版本构建交付，AAR SHA-256 前缀为 `2dfba916`。主机合成测试覆盖遮眼、伸腕、排序变化、同框排除、HOLD、禁用和旧接口。板端通过双色合成图检查镜像及换人清空，已移除临时测试包。
- USB 恢复后已更新 Hoop Rush、Strike Club、X Dash 及四个本地头像版，安装时逐项核对 SHA-256。Radio Fit 在上半身模式下连续五组 5 秒的回调数为 244、249、248、247、246。各组缺图、沿用旧图、过期均为零。该记录只反映当时的小窗更新，未测端到端延迟或真人投篮遮挡。未采集现场截图。

- 新增 Half Duel 和 Juggle Pop!，保留原签名和创作者署名。十个常规 APK 和两个开发包均通过校验。四个本地头像版另行构建，检查了包名、签名、对齐、资源和游戏代码对 SDK 的引用。
- 板端合成输入回归通过。四人保龄球共 80 次出手，每人 80 分。三人投篮各 22 次，每人 50 分。模拟换人时停表，确保新玩家获得完整 60 秒。X Dash 跑出 121 米，收集 7 枚金币，共 296 分。
- 板端模拟中等力度保龄球约 2.86 秒撞瓶。SoundPool 成功启动落球、滚动、撞瓶、倒瓶、投篮、空心球和落地声。碰筐、打板、普通入网和入沟事件另有主机物理回归。以上测试不衡量真人识别率或扬声器听感。
- 板端已安装的 12 个 XEO APK 均与本地 SHA-256 一致，系统报告一台相机。通过大厅打开 Float Friends 头像版、Half Duel 原版、Juggle Pop! 头像版和 Prism Party，逐项返回后相机空闲。随后 ADB 连接中断，未跑完九款首页巡检。此时尚未开始真人试投。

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
