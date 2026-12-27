# 月光·k7tmiz

基于 [月光·阿西西](https://github.com/Axixi2233/moonlight-android) 与 [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) 的个人改版安卓游戏串流客户端，把电脑上的游戏和桌面串流到手机、平板等 Android 设备，并在此基础上加入了黑屏盲操等自己的改动。

## 下载

| 项目 | 入口 |
| --- | --- |
| 月光·k7tmiz Android 版 | [GitHub Releases](https://github.com/k7tmiz/moonlight-android/releases) |

Releases 里的 APK 由 GitHub Actions 自动构建：`master` 每次推送会更新滚动版本，带 `v*` 标签的提交会生成正式版本。调试包（`com.limelight.debug`）单独签名，可与原版共存；测试版包含的功能以实际构建为准。

电脑端安装任意兼容的服务端（[Sunshine](https://github.com/LizardByte/Sunshine) 及其改版、[Sunshine·阿西西](https://github.com/Axixi2233/Sunshine)、StarCore 星核等）即可，**不需要对服务端做任何修改**；本仓库的改动全部在客户端，黑屏模式也只依赖既有的键盘 / 鼠标 / 手柄输入通道。

## 本仓库的新增内容

- **黑屏模式（黑屏盲操）**：串流中把游戏画面和其它界面隐藏为纯黑，**自定义的虚拟按键/摇杆布局一直显示在黑底上**，像手柄一样在手机屏幕上直接按；电脑屏幕照常显示游戏。
  - 入口：串流中打开「游戏菜单 → 黑屏模式」。
  - 黑屏时电脑只编码一路极小画面（长边 640、10 FPS、0.5 Mbps），手机收到后直接丢弃，不解码。Sunshine 只在采集画面时才能换算触控位置，因此不能完全不传。声音不受影响，普通串流时手机照常播放。
  - 进入黑屏、透视和退出黑屏都会重新连接，需要等几秒，期间按键不可用。请求电脑的显示模式不变，触控模式、按键和本次串流里临时改过的设置（横竖屏、麦克风、画面缩放、虚拟鼠标等）会保留，没保存的按键布局会自动保存。途中切到其他应用，回来后会继续连接。如果主机设置了断开时恢复显示，切换时电脑屏幕可能会闪一下。
  - 远程串流不能中途重连，暂不支持黑屏。使用外接显示器时，黑屏期间外接屏也没有画面。
  - **多指操作**：摇杆 + 多个按键同时按、滑动都不受影响；盲按命中按键/摇杆的轻震跟随「按键震动」开关（游戏菜单 → 虚拟手柄与虚拟按键，默认关；关掉就完全不震）。
  - **空白黑区可正常滑动**：黑底空白处恢复普通串流的触控/鼠标模式行为——触控板等模式下拖动即可移动鼠标 / 转视角、轻点=点击等（取决于你选的鼠标模式）；按在自定义按键/摇杆上的手指仍优先当按键处理。
  - **返回键**打开黑屏菜单，选择「透视 3 秒」可临时看画面，结束后自动切回黑屏，选择「退出黑屏」可恢复持续显示。再次按返回键会关闭菜单。黑屏期间停用多指呼出软键盘的快捷操作。
  - 黑屏时虚拟鼠标和画面缩放输入被抑制；悬浮球、性能信息、网络提示、输入法、游戏菜单等均不显示，避免遮挡或误触；串流断开/失败时自动退出黑屏。
- **手机手柄（Sunshine）** 适合在电脑上运行游戏或手游模拟器、用手机操作的场景。在连接前打开「设置 → 显示 → 视频参数 → 手机手柄（Sunshine）」，默认关闭。
  - 首次连接和恢复会话均向 Sunshine 请求电脑自己的显示模式，不使用手机的分辨率和帧率，手机自动进入黑屏，继续使用已启用的按键布局和触控模式。声音留在电脑，手机默认静音。
  - 「电脑显示模式」留空时自动读取主屏的当前模式。主机没有提供时会停止连接并提示填写，例如 `2560x1600x240`。杂鱼版 v2026.1202 需要填写。更换显示器或电脑后记得同步修改。
  - 手机的分辨率、帧率和码率沿用上方设置，可按手机屏幕自由选择，不影响电脑。比例不同时画面会留黑边，不拉伸，点位仍按电脑画面对齐。这些设置在透视和退出黑屏后生效。
  - 操作手游时使用多点触控模式。从黑边起手滑动会从画面边缘开始计算，滑出画面后触点停在边缘。想持续转视角，可在触控设置中打开灵敏度和自动回中，默认只作用于右半屏，越界时会抬起触点并从画面中央重新按下。
  - 退出黑屏后可在「编辑模式 → 新增按钮 → 点位」绑定电脑画面上的位置，选中按键后点「设置点位」可重新调整，「拖动跟随」让按住后的位置跟着手指移动。多点触控模式下点位和空白区滑动互不影响；鼠标类模式只有一个光标，点位会移动光标，按住点位时滑动等于拖拽。
  - 实际显示模式由服务端决定。若要让电脑始终保留当前设置，在杂鱼版 Sunshine 选择「串流时的显示器配置 → 不更改」「分辨率 → 忽略客户端的分辨率要求」「刷新率 → 禁用」。HDR 切换也要设为不更改，否则手机以 SDR 连接时，服务端会关闭电脑已开启的 HDR。使用物理主屏，关闭虚拟显示器，检查应用启动命令是否还会改分辨率。
- 应用名、关于页、检查更新与反馈入口改为本项目自己的地址。
- GitHub Actions 自动构建并发布 APK。

详细设计见 [dev/extensions/EXT-BLACKOUT-MODE.md](dev/extensions/EXT-BLACKOUT-MODE.md)。

## 继承自上游的主要功能

### 串流与界面

- 全新首页与游戏菜单，支持主机卡片、列表切换，集中查看设备、手柄和连接状态。
- 自定义分辨率、帧率与码率，按设备和网络环境调整串流参数。
- 息屏、切换后台后恢复串流；后台连接中断时，返回应用可自动尝试回连。
- 支持横竖屏切换、画面缩放与顶部对齐，适应手机、平板和折叠屏的操作习惯。

### 画面与外接显示

- 支持系统直出与 GLES 渲染，可在 GLES 模式下启用 FSR 超分辨率并调整锐度。
- 支持 HDR 输出，以及 GLES 下的原生 HDR 与 SDR 色调映射选项。
- 支持外接显示器，画面输出到外屏，手机保留输入和菜单操作。
- 支持 SBS 2D 转 3D、Full-SBS / Half-SBS 显示及立体效果调节，可搭配兼容的 AR 眼镜使用。

HDR、外接显示和手柄高级反馈的可用性取决于设备、系统与服务端支持；SBS 模式使用 SDR 输出。

### 触控、鼠标与键盘

- 自定义虚拟手柄与按键布局，支持配置导入、导出，自由摇杆及设备陀螺仪输入。
- 多种鼠标与触控模式：普通鼠标、多点触控、触控板、本地鼠标及禁用触屏操作。
- 多手势触控板支持左右键、双指滚动、缩放和边缘移动，可调整触控区域与灵敏度。
- 提供虚拟鼠标、手柄键鼠模式、自定义快捷指令，以及可移动、空闲自动隐藏的 DS 触控板。
- 内置全键盘、数字键盘和组合键模式，支持切换手机软键盘及竖屏快捷键栏。

### 手柄、震动与音频

- 支持 USB、蓝牙及内置手柄，扩展适配 DualShock 4、DualSense、Switch Pro 等 USB 手柄驱动。
- 支持兼容设备的震动、陀螺仪与 DualSense 自适应扳机等反馈。
- 音频震动可调整输出目标、强度与人声过滤，也可选择使用设备自身的震动马达。
- 支持麦克风上行，可在游戏菜单中快捷开关。

### 性能信息与诊断

- 提供精简与完整两种性能信息，查看实时帧率、码率、网络延迟、解码耗时与丢包情况。
- 完整性能信息展示渲染方式、超分状态、麦克风、音频震动及 USB 手柄状态。
- HDR 串流时可查看系统 HDR 峰值亮度、HDR/SDR 比例和主机 HDR 母版峰值，具体项目以系统和主机提供的信息为准。
- 支持串流日志采集，便于反馈连接、解码和外设问题。

> 仓库中没有 `private/` 下的可选私有模块（Kishi 触觉、3D AI、Vulkan 帧生成），构建时会自动跳过，对应功能不会出现在本仓库的构建产物中。

## 构建

### GitHub Actions

`.github/workflows/android-build.yml` 会在每次 push（以及手动 `workflow_dispatch`）时：

1. 校验版本号与更新日志（`build.gradle` / `update.json` / `CHANGELOG.md` 三处一致；推送到 `master` 必须递增版本号与 `versionCode`；`v*` 标签必须等于 `v<versionName>`）；
2. 检出代码与子模块（`moonlight-common-c`），安装 JDK 21、Android SDK 34、NDK `27.0.12077973`，解码仓库 Secrets 里的固定签名密钥；
3. 执行 `./gradlew -PincludeKishiHaptics=false -PincludeStereo3dAi=false -PincludeVulkanFrameGen=false :app:assembleNonRootDebug`；
4. 运行全部单元测试 `:app:testNonRootDebugUnitTest`（包含手柄模式、遮罩层级、触控统计和帧间隔的回归测试）；
5. 校验证书指纹（仓库 Secrets 里的固定签名：`ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`），上传 APK artifact；
6. 在 `master` / 手动触发时把 `update.json` 的更新日志写进最新 Release 并上传 APK；推 `v*` 标签生成对应正式 Release。

> 本地构建如果没有传入 `-Pk7tmizKeystoreFile=…` 等签名参数，会回退到 Android 默认调试签名，仅用于自己调试；正式安装包以 Releases 里的为准。

### 本地构建

使用 Android Studio 打开项目，安装 Android SDK 34 和 NDK `27.0.12077973`，JDK 21。初始化子模块后：

```shell
git submodule update --init --recursive
./gradlew -PincludeKishiHaptics=false -PincludeStereo3dAi=false -PincludeVulkanFrameGen=false :app:assembleNonRootDebug
./gradlew -PincludeKishiHaptics=false -PincludeStereo3dAi=false -PincludeVulkanFrameGen=false :app:testNonRootDebugUnitTest
```

APK 输出到 `app/build/outputs/apk/nonRoot/debug/`；单元测试（含黑屏模式的纯逻辑回归测试）通过 `:app:testNonRootDebugUnitTest` 运行。

## 版本号规则

- **versionName**：`<原版版本号>-k.<序号>`，例如 `26.12.20-k.5` 表示基于原版 `26.12.20` 的第 5 个改版。合并上游新版本后前缀跟着换（例如 `26.12.28-k.1`），序号从 1 重新开始；同一原版上的自建修改继续加序号。
- **versionCode**：`YYMMDD * 100 + 两位序号`（例如 `26122505` = 2026-12-25 的第 05 个包）。只增不减，与原版的 503/504… 无关，保证 Android 始终按升级处理。
- **AXI_CODE**（应用内检查更新、版本日志用）与 `versionCode` 保持一致。
- **每次推送 `master` 都必须升级版本并写更新日志**，三处同步（CI 会在构建前校验，不一致或版本号没升就直接失败）：
  1. `app/build.gradle`：`versionName`、`versionCode`、`AXI_CODE`
  2. `update.json`：`data.latest` 的 `code` / `versionName` / `desc`，并在 `data.history` 增加一条同版本记录（应用内「检查更新 / 版本日志」读它）
  3. `CHANGELOG.md`：增加 `## v<versionName>` 小节
- **GitHub Release**：workflow 自动把 `update.json` 里的更新日志写进 Release 说明（含版本号、versionCode、提交、构建时间、固定签名说明）；`master` 推送更新滚动 `latest` Release，并把 `latest` 标签移到这次的提交，让自动附带的 Source code 对应同一提交（GitHub 的压缩包不含子模块 `moonlight-common-c`，完整源码请用 `git clone --recursive`）；推 `v*` 标签生成对应正式 Release。
- **合并上游**：`git fetch upstream && git merge upstream/master`。冲突时 `app/build.gradle` 用新的原版版本号并把 `-k.` 序号置 1，`versionCode` 按当天日期重新生成，同时更新 `update.json` 与 `CHANGELOG.md`（注明基于的新原版）。

## 与上游同步

本仓库是 [月光·阿西西](https://github.com/Axixi2233/moonlight-android) 的 fork，不会向上游提交 PR；但会定期合并上游更新并保留自己的修改：

```shell
git fetch upstream
git checkout master
git merge upstream/master
```

- `upstream` 指向 `Axixi2233/moonlight-android`，`origin` 指向本仓库。
- 本仓库的改动用 `EXTENSION DEVELOPMENT [EXT-BLACKOUT-MODE]` 标记块隔离，合并冲突时可按标记定位；改名、关于页等品牌改动单独成提交。

## 问题反馈

请在本仓库的 [Issues](https://github.com/k7tmiz/moonlight-android/issues) 反馈问题，并附上设备型号、系统版本、服务端版本、串流设置及相关日志。

## 致谢与许可证

本项目基于 [Moonlight Android](https://github.com/moonlight-stream/moonlight-android)、[月光·阿西西](https://github.com/Axixi2233/moonlight-android) 修改，遵循 GPL-3.0 许可证，原项目版权归原作者所有。

Moonlight 原作者包括 [Cameron Gutman](https://github.com/cgutman)、[Diego Waxemberg](https://github.com/dwaxemberg)、[Aaron Neyer](https://github.com/Aaronneyer) 和 [Andrew Hennessy](https://github.com/yetanothername)。

本仓库许可证见 [GPL-3.0](LICENSE.txt)。
