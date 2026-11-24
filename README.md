# Retro Modern UI (Minecraft 1.12.2 Forge)

[Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) 在 **Minecraft 1.12.2 Forge** 上的移植版。

原版 ModernUI-MC 依赖 ModernUI 框架（modernui-core + Arc3D），需要 Java 17+ 与 LWJGL3，
无法在 1.12.2 Forge（Java 8 + LWJGL2）上运行。因此本移植版不包含 ModernUI 框架，
而是参考原仓库的 `1.18.2` 分支，用 1.12.2 的 API 和 Mixin 原生重新实现了模组的各项功能。
本项目基于 [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) 模板。

## 项目结构

同一分支里有两个独立的 Gradle 构建，共用 `common/` 中的代码：

| 目录 | 内容 |
|---|---|
| `common/` | 两个版本共用的源码与资源（必须兼容 Java 8），不单独构建 |
| `forge/` | 普通 Forge 1.12.2 版（Java 8 + LWJGL2，ForgeDevEnv 模板，依赖 MixinBooter），把 `common/` 作为额外源码目录编译 |
| `cleanroom/` | Cleanroom 版（Java 25 + LWJGL3/SDL3，Cleanroom 官方模组模板）。包含 Forge 版的全部功能，窗口模式改用 SDL 实现并额外支持"最大化（带边框）"；另外接入了真正的 ModernUI 框架（见下文） |

## 已实现的功能

| 功能 | 说明 |
|---|---|
| 界面背景模糊 | 打开界面时对游戏画面做两次高斯模糊，半径可随动画渐变 |
| 背景颜色与淡入 | 可配置 1~4 个角的渐变背景色，带淡入动画 |
| 现代提示框 | 圆角、抗锯齿边框、阴影；边框颜色根据物品名称/稀有度自适应并循环变化；标题居中与分隔线；超长提示框自动滚动；可退回矩形样式 |
| 平滑滚动 | 原版列表（`GuiSlot`）与 Forge 滚动列表（`GuiScrollingList`） |
| 视野缩放 | 按住 C 键缩放 4 倍（安装 OptiFine 时自动禁用） |
| 叮 | 游戏首次进入主菜单时播放提示音 |
| 非活动窗口限制 | 窗口失去焦点/最小化时限制帧率、渐变降低主音量 |
| 窗口模式 | 普通、全屏、无边框全屏、无边框最大化（占满桌面工作区，不遮挡任务栏）、窗口化、无边框窗口化；选择无边框模式时，F11 在该模式与普通窗口之间切换。多显示器时使用主显示器 |
| 物品栏暂停 | 可选：打开物品栏时暂停单人游戏 |
| 输入框撤销/重做 | 所有 `GuiTextField` 支持 Ctrl+Z / Ctrl+Y / Ctrl+Shift+Z，连续输入会合并 |
| 文字引擎 | 用 TrueType/OpenType 字体替换原版像素字体：按界面缩放的实际分辨率光栅化、抗锯齿；逐字符字体回退（中日韩文字等）；双向文本与阿拉伯文字形；支持全部 `§` 格式代码（颜色、粗体、斜体、下划线、删除线、乱码）；排版结果缓存 |
| 彩色 Emoji | 使用 Google Noto Color Emoji 图片渲染 Emoji 序列（肤色、ZWJ 组合、按键帽等；未包含国旗图片，国旗显示为字母方块），按当前分辨率缩放；遵循 Emoji 呈现规则（如 ❤ 需要 VS16 才显示为彩色）；输入框中光标与删除不会拆开 Emoji |
| Emoji 短代码 | 在聊天栏输入 Slack/Discord 风格的短代码（如 `:smile:`）会自动替换为 Emoji，可撤销 |
| 本地音乐播放器 | 设置中心的"音乐"页：播放游戏目录下 `music` 文件夹中的 Ogg Vorbis（.ogg）和 WAV 文件；播放/暂停、上一首/下一首、可拖动的进度条（精确定位）与音量条；60 段频谱与随低音弹出的粒子效果；自动播放下一首。音量同时跟随游戏主音量和失焦降音量设置 |
| 设置中心 | 仿照原版 ModernUI 的设置界面：标题、导航标签（带滑动指示条）、主题色分隔线，分类列出所有选项；开关、滑块与输入框带动画；悬停显示说明；修改即时生效，关闭时保存 |
| Unicode 断行 | 自动换行（提示框、书本、聊天栏、告示牌）遵循 Unicode 断行规则：中日韩文字可在字与字之间换行，标点不会出现在行首；聊天栏换行后的行首不再有多余空格 |
| 界面尺寸滑块 | 视频设置中的"界面尺寸"改为滑块，可选当前窗口支持的所有缩放倍数（自动、1、2、3、4…） |
| 额外字体注册 | 自动注册 `resourcepacks` 和 `config/ModernUI/fonts` 文件夹中的 TTF/OTF 字体，也可在配置中指定字体文件或文件夹，之后即可在字体列表中按名称使用 |

## ModernUI 框架（仅 Cleanroom 版）

Cleanroom 版内置了原版使用的 ModernUI 框架（modernui-core 3.13.0 + Arc3D，打包进模组 jar），
可以直接使用框架的 View 系统（`TextView`、`Button`、`Switch`、`SeekBar`、`EditText` 等控件、布局、动画、主题）：

- 视图运行在独立的 UI 线程上，绘制命令录制到 Arc3D Granite 表面，由游戏渲染线程提交并叠加到画面上
- 鼠标（移动、按键、滚轮）与键盘（按键、字符输入）事件转发给视图；支持复制粘贴、文本/手形光标
- 框架原本依赖 GLFW 创建窗口和计时，Cleanroom 使用 SDL3，因此用 Mixin 替换了框架中这部分代码，运行时不需要 GLFW
- 框架内文字使用与文字引擎相同的字体设置（首选字体、后备字体、额外注册的字体），并支持彩色 Emoji：
  框架 3.13 本身尚不能绘制 Emoji（原版也一样），这里用 Arc3D 的彩色字形接口绘制模组自带的 Noto Emoji 图片，
  并修复了 Arc3D 彩色字形着色器的一个编译错误。修改字体设置后，已打开的框架界面会立即换用新字体
- `MuiScreen` 是承载框架视图的 1.12.2 界面

**设置中心（框架版）**：Cleanroom 版的设置中心用框架视图重写，样式参照原版 ModernUI：
左侧 Material 3 导航栏（图标 + 标签），右侧可滚动的分类卡片；开关、带滑块的数值输入、文本/列表输入（颜色列表带色块预览）、
下拉框，悬停显示说明；音乐页有频谱、进度条、播放控制、音量和播放列表。修改即时生效，关闭时保存。
两个版本的设置项定义在同一处（`SettingsSpec`），原生设置中心也由它生成；
"通用"页中的"经典设置中心"可切换回原生实现（Forge 版始终使用原生实现）。

文字引擎只作用于 `Minecraft.fontRenderer`，附魔台的标准银河字母和 Forge 加载界面不受影响。
字体默认依次尝试 Source Han Sans CN Medium、Noto Sans、Segoe UI、San Francisco、Open Sans、
Microsoft YaHei UI、SimHei、STHeiti、Segoe UI Symbol，未安装的会跳过，最后回退到 Java 的 SansSerif。
1.12.2 没有 JSON 字体定义，因此资源包里的字体以"放进文件夹注册"的方式支持；
TTC 字体集合在 Java 8 上只能注册第一个字体。

在游戏中按 **Ctrl+K**，或在模组列表中点击 Config，可以打开设置中心。配置保存在
`config/ModernUI/client.cfg`，设置中心里的"配置文件..."按钮会打开 Forge 自动生成的配置界面。

## 尚未移植

- 文字引擎的高级部分：SDF 世界文字渲染、位图字体
- 窗口模式中的"最大化（带边框）"（LWJGL2 没有最大化接口）；音乐播放器的 MP3/FLAC 格式与系统文件选择框
- Forge 版不包含 ModernUI 框架（需要 Java 17+ 与 LWJGL3），框架只在 Cleanroom 版中提供
- 框架版设置中心暂无原版的"恢复默认值"右键菜单
- 国旗 Emoji：不支持，且不打算支持。模组自带的 Noto Emoji 图片不含国旗（区域指示符组合），
  支持需要另外打包约 260 张国旗图片，因此本移植版不提供；国旗在游戏文字中显示为字母方块，在框架界面中显示为字母

## 构建与运行

需要 JDK 25 运行 Gradle（Java 8 工具链会自动下载）。在 `forge/` 目录下执行：

```
cd forge
./gradlew build          # 输出到 forge/build/libs/modernui-<version>.jar
./gradlew runClient      # 启动开发客户端，运行目录为 forge/run
```

运行时依赖 [MixinBooter](https://github.com/CleanroomMC/MixinBooter)（8.0 以上）。

Cleanroom 版需要 JDK 25，在 `cleanroom/` 目录下执行（Cleanroom 自带 Mixin，不需要 MixinBooter）：

```
cd cleanroom
./gradlew build          # 输出到 cleanroom/build/libs/
./gradlew runClient      # 运行目录为 cleanroom/run/client
```

开发自检：加上 `-Dmodernui.dev.selfTest=true` 启动客户端，会自动创建测试世界、
在聊天栏输出格式化文本、多语言文字（含中文断行）与 Emoji、模拟输入 Emoji 短代码与退格、
打开物品栏、暂停菜单与视频设置（并拖动界面尺寸滑块）、绘制示例提示框、
放置告示牌与带名牌的盔甲架（并截取原版字体的对照图）、打开 F3 调试界面、
切换到 1920×1080 下的界面缩放 4 和 1，截图保存到 `forge/run/screenshots/` 后退出。
自检期间会静音，并关闭"失去焦点时暂停"，因此游戏窗口不需要在前台；结束时恢复原设置：

```
./gradlew runClient "-Pextra_jvm_args=-Dfml.coreMods.load=icyllis.modernui.mc.forge.ModernUIPlugin -Dmodernui.dev.selfTest=true"
```

Cleanroom 版的框架自检（打开框架版设置中心，模拟点击开关、拖动滑块、输入数值、悬停说明、切换所有页面、播放音乐，
检查关闭时保存，截图后恢复原配置并退出）：

```
./gradlew runClient "-Pextra_jvm_args=-Dfml.coreMods.load=icyllis.modernui.mc.cleanroom.ModernUIPlugin -Dmodernui.dev.frameworkTest=true"
```

## 许可证

与原项目相同，使用 [LGPL-3.0-or-later](LICENSE)。Modern UI 版权归 BloCamLimb 所有。

Emoji 图片来自 [Google Noto Emoji](https://github.com/googlefonts/noto-emoji)，使用 Apache License 2.0，
见 [assets/modernui/emoji/license.txt](src/main/resources/assets/modernui/emoji/license.txt)。
Emoji 短代码数据（`emoji_data.json`）来自原 ModernUI-MC 项目。
