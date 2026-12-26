# EXT-BLACKOUT-MODE

## 手机手柄与普通黑屏

「显示 → 视频参数 → 手机手柄（Sunshine）」在建立连接前生效，适配 2560×1600、240 Hz 物理主屏。普通串流仍可在游戏菜单手动开启黑屏，此时只切换手机显示，不重新协商电脑显示模式。

- 手柄模式仅修改 Game 会话里的偏好副本。预览使用系统直出，1024×640 和电脑同为 16:10，目标 30 FPS、2 Mbps。手机默认静音，电脑播放声音。原来的按键布局、摇杆、触控及鼠标模式继续生效。
- NvConnection 在启动或恢复前检查 Sunshine 标识。NvHTTP 两条路径共用 HTTP 请求参数，mode=2560x1600x240，customScreenMode=0，useVdd=0。RTSP 的预览宽高、帧率和码率独立传入 MoonBridge。退出黑屏不会重连或切换电脑显示模式。
- 电脑端以实际设置为准。[杂鱼版显示配置](https://github.com/AlkaidLab/foundation-sunshine/blob/d1bf61510a20169f012deb1d8035ab9fe952696e/src/display_device/parsed_config.h#L25-L80)把拓扑、分辨率、刷新率分开处理。[RTSP 协商](https://github.com/AlkaidLab/foundation-sunshine/blob/d1bf61510a20169f012deb1d8035ab9fe952696e/src/rtsp.cpp#L1937-L1947)读取手机预览参数。想完全保留原显示设置，可按 README 配置主机。HDR 有独立开关。

## 黑层与输入

BlackoutModeController 保留 k.10 的媒体叠加 SurfaceView。BlackoutLayerPlacement 将它放在视频之上、第一层自定义控制视图之前。创建或调整大小时提交黑帧，失败后仅重试一次。临时透视隐藏黑层 3 秒，结束后重建黑层。退出、断开和销毁时清理对话框与计时器。进入画中画前退出黑屏。

返回键打开菜单，再次返回关闭菜单。启用了 ESC 打开游戏菜单的外接键盘也可用 ESC 打开黑屏菜单。黑层不接收触摸，移除了 Activity 的黑屏手势拦截。按键、摇杆和全键盘依赖 Android 分发，命中震动跟随「按键震动」。空白区走现有背景触摸处理，保留禁用触控选项。黑屏时暂停多指键盘快捷操作、虚拟鼠标浮层和视频缩放。

## 电脑画面点位

GameMenuQuickBean 的 btnType=6 保存归一化的 pointX、pointY 和 pointDrag，与按键在手机上的位置无关。HostPointPicker 通过 VideoZoomController 换算坐标，已包含手机留边和缩放，点在留边上不会改变点位。HostPointInput 负责发送：currentMouseMode 为 0 时使用从 64 起的独立触点编号，主机不支持触控或处于其他模式时改用绝对鼠标加左键，由最后按下的点位占用左键。

- HostPointButton 不继承 KeyBoardDigitalButton，从别的按键滑过来不会触发点击。从空白区起手的滑动始终归背景触摸处理。普通按键之间仍保留原有的滑动连按。
- 坐标相对视频帧。手柄模式的预览与电脑同为 16:10，两者一致。普通串流若分辨率比例与电脑不同且主机不改分辨率，视频帧自带黑边，此时选的点位不能直接用于手柄模式。
- 杂鱼版 Sunshine 在 nvhttp.cpp 的 make_launch_session 中强制开启 SOPS，客户端 sops=0 不能阻止改分辨率，因此 mode 必须始终是电脑的原生模式。

## 设备回归检查

1. 在 Windows 确认主屏为 2560×1600、240 Hz。启用手柄模式，检查首次启动和恢复会话。核对 Sunshine 的 Desktop resolution、Display refresh rate 以及 clientViewport。手机 HOST 只代表请求值。
2. 在持续运动的游戏中检查黑底、按键与摇杆。返回后透视，确认实时画面在 3 秒后重新变黑。再次透视期间退出，确认旧计时器不会遮住视频。测试切后台、回前台和断开。
3. 同一鼠标模式下分别测试映射触控板、空白区拖动、按住摇杆同时拖动、第三指加入和取消。再切换到原生多点触摸重复测试。对照亮屏操作，不强制将原生触摸转成鼠标相对移动。
4. 单独记录电脑与手机同时停顿的时间，按连接与断开时间估算两端时钟差。结合游戏帧时间、Sunshine 采集与编码事件、手机接收和输出间隔判断。单个低帧率样本或手工标记无法确定原因。

开启串流日志可查看以下事件。日志不记录触点坐标。

- BLACKOUT 记录黑层创建、提交、重试、销毁和透视。posted 表示提交成功，屏幕合成结果需实机检查。
- TOUCH_INPUT 记录事件时间、处理延迟及各路径的按下、移动和取消次数。MAPPED 是自定义控件，NATIVE、MOUSE、GESTURE_PAD 是直接触摸的不同处理路径。DISABLED 和 UNGRABBED 标记禁用触控和未抓取输入。计数仅反映客户端处理，不能证明主机收到输入。
- FRAME_TIMING 记录完成帧的首包接收间隔、组帧时间、进入解码回调间隔及向 Surface 输出间隔的最大值。输出到 Surface 后还要经过屏幕合成。各项最大值可能来自不同帧。
