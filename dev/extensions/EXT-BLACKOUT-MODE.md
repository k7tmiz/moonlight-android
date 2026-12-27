# EXT-BLACKOUT-MODE

## 手机手柄与普通黑屏

「显示 → 视频参数 → 手机手柄（Sunshine）」在建立连接前生效。连接后自动进入黑屏。普通串流可在游戏菜单手动开启，两者使用同一种黑屏。

- 手柄模式仅修改 Game 会话里的偏好副本。画面使用系统直出，分辨率、帧率和码率沿用用户设置。手机默认静音，电脑播放声音。原来的按键布局、摇杆、触控及鼠标模式继续生效。
- NvConnection 在启动或恢复前检查 Sunshine 标识。NvHTTP 两条路径共用 HTTP 请求参数，mode 取自 HostDisplayMode，customScreenMode=0，useVdd=0。RTSP 的手机画面宽高、帧率和码率独立传入 MoonBridge。退出黑屏或透视会重连手机画面，每次仍请求同一个电脑显示模式。
- HostDisplayMode 优先使用「电脑显示模式」中填写的值，留空时通过 display-devices 读取主屏。读取不到就停止连接，不猜测。杂鱼版 d1bf615 没有这个接口。该版本仅在 resume 时把零值 mode 当作保持现状，launch 会按 0×0 处理，因此不能用零值代替。
- 电脑端以实际设置为准。[杂鱼版显示配置](https://github.com/AlkaidLab/foundation-sunshine/blob/d1bf61510a20169f012deb1d8035ab9fe952696e/src/display_device/parsed_config.h#L25-L80)把拓扑、分辨率、刷新率分开处理。[RTSP 协商](https://github.com/AlkaidLab/foundation-sunshine/blob/d1bf61510a20169f012deb1d8035ab9fe952696e/src/rtsp.cpp#L1937-L1947)读取手机预览参数。想完全保留原显示设置，可按 README 配置主机。HDR 有独立开关。

## 只传操作的黑屏

BlackoutVideoMode 决定手机接收的画面，保存在 Game 的 Intent 中。CONTROL 是黑屏，请求长边 640、10 FPS、500 Kbps 的画面，MediaCodecDecoderRenderer 的 discardVideo 让它不创建解码器并丢弃所有帧。PEEK 和 FULL 使用用户设置的画质。手柄模式默认 CONTROL，普通串流默认 FULL。

- 极小尺寸只通过 StreamConfiguration.setVideoOverride 传给 MoonBridge.startConnection。width、height 和 refreshRate 保留用户设置，供 launch 的 mode 和虚拟显示器参数使用，否则普通串流进入黑屏会把电脑切到 640 像素。
- 重建页面前，saveSessionControls 先保存未保存的按键布局，再把只在本次串流有效的设置写入 Intent 的 SessionControls。影响界面创建的设置（触控模式、手柄和按键显示、全键盘、横竖屏、性能信息、远程桌面鼠标、本地光标、悬浮球、插帧）在 onCreate 恢复。画面缩放、虚拟鼠标、DS 触控板、手柄鼠标模式和麦克风在连接建立后由 restoreSessionControls 恢复。新增只在本次串流有效的开关时，要一并加到这里。
- DS 触控板在黑屏时不显示，避免黑层下有看不见的区域挡住触摸。退出黑屏或透视时恢复。
- 不能改成完全没有视频的 control-only 会话。杂鱼版 d1bf615 和 v2026.1226 都只在采集线程中发布 touch_port，input.cpp 的 client_to_touchport 没有它就会丢弃触控和绝对鼠标输入。
- 极小画面与用户设置的画面比例相同，prefConfig 保留用户设置，因此布局和触控换算在各模式间一致。HostPictureMap 使用实际请求的尺寸。
- 切换时先停止旧连接，再用 recreate() 重建页面并恢复会话，复用后台回连的状态和重试。透视从首帧显示后计 3 秒，10 秒内没有首帧也会切回。旧连接关闭时离开应用，会等回到前台再重建。新连接建立途中离开时画面表面已销毁，postponeReconnectUntilResumed 放弃这次连接，回到前台后重新连接。首次连接途中离开仍会结束串流。
- 连接请求主机期间还没有原生连接。ConnectionSlot 让此时被停止的 NvConnection 不再启动，并保证每个连接只归还自己占用的名额。
- CONTROL 没有画面，因此不自动进入画中画。远程串流的隧道不能随页面重建，videoMode 为 null，不提供黑屏。

## 黑层与输入

BlackoutModeController 保留 k.10 的媒体叠加 SurfaceView。BlackoutLayerPlacement 将它放在视频之上、第一层自定义控制视图之前。创建或调整大小时提交黑帧，失败后仅重试一次。黑层只负责显示纯黑，透视和退出由 Game 重连完成。退出、断开和销毁时清理对话框与计时器。进入画中画前退出黑屏。

返回键打开菜单，再次返回关闭菜单。启用了 ESC 打开游戏菜单的外接键盘也可用 ESC 打开黑屏菜单。黑层不接收触摸，移除了 Activity 的黑屏手势拦截。按键、摇杆和全键盘依赖 Android 分发，命中震动跟随「按键震动」。空白区走现有背景触摸处理，保留禁用触控选项。黑屏时暂停多指键盘快捷操作、虚拟鼠标浮层和视频缩放。

## 电脑画面点位

GameMenuQuickBean 的 btnType=6 保存归一化的 pointX、pointY 和 pointDrag，与按键在手机上的位置无关。HostPointPicker 通过 VideoZoomController 换算坐标，已包含手机留边和缩放，点在留边上不会改变点位。HostPointInput 负责发送：currentMouseMode 为 0 时使用从 64 起的独立触点编号，主机不支持触控或处于其他模式时改用绝对鼠标加左键，由最后按下的点位占用左键。

- HostPointButton 不继承 KeyBoardDigitalButton，从别的按键滑过来不会触发点击。从空白区起手的滑动始终归背景触摸处理。普通按键之间仍保留原有的滑动连按。
- 坐标相对电脑画面。手柄模式下 HostPictureMap 按电脑模式和手机串流尺寸算出视频帧内的黑边，发送和选点时换算，因此改手机分辨率不用重新选点。计算假定主机实际使用了所请求的模式。普通串流不知道电脑的模式，按整帧处理；若主机不改分辨率且比例不同，此时选的点位不能直接用于手柄模式。
- EdgeTouchAnchor 仅跟踪黑屏时按下的原生触点。触点停在画面边缘，越界距离不累计。启用灵敏度处理时改走原有的相对移动，自动回中使用同一画面边界。
- 杂鱼版 Sunshine 在 nvhttp.cpp 的 make_launch_session 中强制开启 SOPS，客户端 sops=0 不能阻止改分辨率，因此 mode 必须始终是电脑的原生模式。

## 设备回归检查

1. 在 Windows 记下主屏的分辨率和刷新率。启用手柄模式，分别测试与电脑比例相同和不同的手机分辨率，检查首次启动和恢复会话。核对 Sunshine 的 Desktop resolution、Display refresh rate 以及 clientViewport。手机 HOST 只代表请求值。
2. 在持续运动的游戏中检查黑底、按键与摇杆。返回后透视，确认实时画面在 3 秒后重新变黑。透视期间从游戏菜单切换黑屏，确认只重连一次。普通串流进入黑屏后，确认电脑分辨率没有变成 640 像素，触控模式和按键显示状态不变。旋转成竖屏、打开麦克风和画面缩放、拖动按键但不保存，再进出黑屏，确认都还在。重新连接的几秒内切到其他应用再回来，确认会继续连接。测试切后台、回前台和断开。
3. 同一鼠标模式下分别测试映射触控板、空白区拖动、按住摇杆同时拖动、第三指加入和取消。再切换到原生多点触摸重复测试。对照亮屏操作，不强制将原生触摸转成鼠标相对移动。
4. 单独记录电脑与手机同时停顿的时间，按连接与断开时间估算两端时钟差。结合游戏帧时间、Sunshine 采集与编码事件、手机接收和输出间隔判断。单个低帧率样本或手工标记无法确定原因。

开启串流日志可查看以下事件。日志不记录触点坐标。

- BLACKOUT 记录黑层创建、提交、重试和销毁。CONNECT 记录画面模式切换。posted 表示提交成功，屏幕合成结果需实机检查。
- TOUCH_INPUT 记录事件时间、处理延迟及各路径的按下、移动和取消次数。MAPPED 是自定义控件，NATIVE、MOUSE、GESTURE_PAD 是直接触摸的不同处理路径。DISABLED 和 UNGRABBED 标记禁用触控和未抓取输入。计数仅反映客户端处理，不能证明主机收到输入。
- FRAME_TIMING 记录完成帧的首包接收间隔、组帧时间、进入解码回调间隔及向 Surface 输出间隔的最大值。输出到 Surface 后还要经过屏幕合成。各项最大值可能来自不同帧。
