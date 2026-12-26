# Minecraft 1.12.2 Compatibility Matrix (`Modern UI: Rewind`)

本文档记录 `Retro-ModernUI-MC`（1.12.2 分支，含 **Forge Java 8** 与 **Cleanroom Java 25** 双构建）已完成的第三方模组兼容审计、修复适配与实测状态。  
所有第三方模组适配均保持 **零强依赖** 设计（Forge 版仅要求 `MixinBooter`，Cleanroom 版要求 `Cleanroom >= 0.7.0-alpha`）：可选联动通过安全反射、低侵入 Mixin 或 `ModernUILateMixins`（`ILateMixinLoader` + `CompatMixinPlugin` 类资源探测）按需激活。

---

## 1. 运行环境验证

| 运行环境 | 测试配置 | 检查项目 | 状态 |
| :--- | :--- | :--- | :--- |
| **Forge + Oracle JDK 8** | Forge `14.23.5.2860`, MixinBooter `12.8`, Oracle JDK `1.8.0_391` | ~68 模组联测、内置 OFL-1.1 字体与 T2K CFF UPM=2048 自动补偿、Auto GUI 缩放、Tooltip、背景模糊、配置中心 | 已实测通过 |
| **Forge + OpenJDK 8 (FreeType)** | Azul OpenJDK `1.8.0_432` | 内置字体光栅化指标验证（`Inter Frozen Medium` / `Source Han Sans CN Medium` 保持 `1.0x` 原样渲染） | 已验证通过 |
| **Cleanroom + Java 25** | Cleanroom `0.7.14-alpha`, JDK `25.0.4.1`, `modernui-core 3.13.0`, SDL3 / LWJGL 3 | 完整 Material 3 设置中心、SDF 文本引擎、`bootstrap.properties`、SRG 混淆包构建与字体指标验证 | 已构建验证 |
| **生产混淆包（SRG）** | `forge/gradlew build` & `cleanroom/gradlew build` | 双模块 Early/Late Mixin Refmap、`reobfJar` 与 `javap` SRG 字段/方法映射持续校验 | 已持续验证 |

---

## 2. 模组兼容总览

### 2.1 第一批（实测实例 + 字节码审计）

| 模组 | 审计/实测版本 | 接入/兼容方式 | Forge / Cleanroom 差异 | 验证方式 | 状态 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Universal Tweaks** | `1.21.0` | 非破坏性 `@ModifyVariable` / `@Inject` 滚动让位 + `getLimitFramerate` 优先级协调 | 双端通用（`common`） | 联测 + 字节码审计 | 已通过 |
| **HEI (Had Enough Items) / JEI** | `4.24.0.1043` | 原生走 `GuiUtils.drawHoveringText` + `FontRenderer` | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **JEI Integration** | `1.6.0` | 标准 `ItemTooltipEvent` 注入 | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **Just Enough Characters (JEC)** | `3.7.5` | 与 `GuiTextField` / JEI 搜索框无冲突共存 | 双端通用 | 联测 | 已通过 |
| **ModularUI 3 & 精妙背包 (RSB)** | `3.1.6` / `1.1.7` | `RichTooltipEvent.Pre` 继承 `RenderTooltipEvent.Pre`，自动接入圆角 Tooltip | 双端通用 | 联测 + 截图 + 字节码审计 | 已通过（注 1） |
| **Quark** | `r1.6-179` | `TooltipRenderer` GL 矩阵子像素/滚动平移同步 + 自动避让 `FoodTooltip` | 双端通用 | 联测 + 截图 + 字节码审计 | 已通过 |
| **AppleSkin & AppleCore** | `1.0.14` / `3.4.0` | 反射集成 `AppleSkinIntegration`（内嵌圆角提示框 + 抑制外部旧框） | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **Hwyla / Jade / Wawla** | `1.8.26-B41` / `0.1.0` / `2.6.275` | 标准 `FontRenderer` 测量与 `ItemTooltipEvent` 共存 | 双端通用 | 联测 + 字节码审计 | 已通过（注 1） |
| **Enchanting Plus** | `5.0.179` | `MixinScaledResolution` 响应式缩放 + `shouldShowTitleGap` 非物品多行布局修复 | 双端通用 | 联测 + 截图验证 | 已通过 |
| **Enchantment Descriptions** | `1.1.20` | 标准 `ItemTooltipEvent` 注入 | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **Patchouli** | `1.0-23.6` | `MixinFontRenderer` 统一测量与绘制，兼容 `setUnicodeFlag(true)` 书本排版 | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **Xaero's World Map** | `1.47.0` | `BlurHandler` 内置跳过全屏地图 `xaero.map.gui.GuiMap` 模糊通道 | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **Xaero's Better PvP / Minimap** | `26.6.0` | `MixinFontRenderer` 仅拦截 `mc.fontRenderer`，保留 `CustomTextFieldFontRendererWrapper` 脱敏委托 | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **TrashSlot** | `8.4.10` | 调用 `GuiUtils.drawHoveringText`，自动接管为 Modern UI Tooltip | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **BetterAdvancements / AdvancementPlaques** | `0.1.0.77` / `1.4.10` | 仅使用标准 `FontRenderer` 与 `ScaledResolution` | 双端通用 | 联测 + 字节码审计 | 已通过 |
| **OverflowingBars / Baubles** | `8.0.8` / `1.5.2` | 无冲突共存 | 双端通用 | 联测 + 字节码审计 | 已通过 |

### 2.2 第二批（主流整合包核心模组字节码审计 + Late Mixin 适配）

| 模组 | 审计版本 | 接入/兼容方式 | Forge / Cleanroom 差异 | 验证方式 | 状态 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **CoFHCore（热力膨胀 / Thermal 全系）** | `4.6.6.1` | Late Mixin（`MixinCoFHGuiContainerCore`）接管自绘 `drawTooltipHoveringText` | 双端通用（`common`） | 字节码审计 + SRG 核查 | 已适配 |
| **Thaumcraft 6（神秘时代 6）** | `6.1.BETA26` | Late Mixin（`MixinThaumcraftUtilsFX`）接管 `UtilsFX.drawCustomTooltip` + 源质/扭曲着色器审计 | 双端通用 | 字节码审计 + SRG 核查 | 已适配 |
| **JourneyMap** | `5.7.1p3` | Late Mixin（`MixinJourneyMapJmUI`）接管 `JmUI.drawHoveringText` + `BlurHandler` 全屏地图模糊避让 | 双端通用 | 字节码审计 + SRG 核查 | 已适配 |
| **FTBLib / FTB Quests / FTB Utilities** | `5.4.7.2` / `1202.9.0.15` / `5.4.1.131` | `GuiWrapper` 原生调用 `GuiUtils.drawHoveringText`，零侵入兼容 | 双端通用 | 字节码审计 | 已通过 |
| **BetterQuesting** | `3.5.329` | `RenderUtils.drawHoveringText` 原生分发 `RenderTooltipEvent.Pre/PostText` | 双端通用 | 字节码审计 | 已通过 |
| **Botania（植物魔法）** | `r1.10-364.4` | `TooltipAdditionDisplayHandler` 监听 `RenderTooltipEvent.PostText`，随矩阵同步无抖动 | 双端通用 | 字节码审计 | 已通过 |
| **Applied Energistics 2 (AE2)** | `rv6-stable-7` | `AEBaseGui` 走 `drawHoveringText`，`StackSizeRenderer` 2D 缩放自动高清光栅化 | 双端通用 | 字节码审计 | 已通过 |
| **Mantle & Tinkers' Construct 2（匠魂 2）** | `1.3.3.55` / `2.13.0.183` | `GuiSmeltery` 走 `drawHoveringText`；独立 `CustomFontRenderer` 不被 `MixinFontRenderer` 误拦截 | 双端通用 | 字节码审计 | 已通过 |
| **Forestry（林业）** | `5.8.2.422` | `GuiUtil.drawToolTips` 自带平移还原并调用 `GuiUtils.drawHoveringText` | 双端通用 | 字节码审计 | 已通过 |
| **Mekanism（通用机械）** | `9.8.3.390` | `GuiMekanism.displayTooltip` 委托 `GuiScreen.drawHoveringText` | 双端通用 | 字节码审计 | 已通过 |
| **IndustrialCraft 2 (IC2)** | `2.8.164-ex112` | `GuiIC2.flushTooltips` 委托 `GuiScreen.drawHoveringText` | 双端通用 | 字节码审计 | 已通过 |
| **Astral Sorcery（星辉魔法）** | `1.10.27` | 仅调用标准 `FontRenderer` 接口，无冲突 | 双端通用 | 字节码审计 | 已通过 |
| **LoliASM (CensoredASM)** | `5.33` | 核查全部 39 份 Mixin 与 `LoliTransformer`，零目标方法冲突 | 双端通用 | 字节码审计 | 已通过 |
| **VintageFix / FoamFix / VanillaFix** | `0.7.1` / `0.10.14` / `1.0.10` | 核查全部动态/静态 Mixin，零字体/Tooltip/滚动冲突 | 双端通用 | 字节码审计 | 已通过 |
| **Nothirium / Alfheim** | `0.4.9-beta` / `1.6` | 仅涉及区块/光照渲染，零 UI 钩子冲突 | 双端通用 | 字节码审计 | 已通过 |
| **FancyMenu / CustomMainMenu / Controlling / ScalingGUIs** | `2.14.9` / `2.0.9.1` / `3.0.12.4` / `1.0.3.1` | 纯 Forge 事件 / 自定义 `GuiScreen`，无 Mixin/ASM 冲突 | 双端通用 | 字节码审计 | 已通过 |
| **OptiFine / Iris API** | `HD_U_G6_pre1` | 核实 `net.optifine.shaders.Shaders.shaderPackLoaded` 与 `ofFastRender`；光影激活自动停用 `ShaderGroup` 模糊、让出 Zoom 键 | 双端通用 | 字节码核查 + 反射适配 | 已适配 |
| **Smooth Font** | `2.1.4` | ASM 全量重写 `FontRenderer` 及 `ScaledResolution` 构造器（硬互斥） | 双端通用 | ASM 字节码核查 | 互斥（见第 3 节） |
| **Blur（独立模糊）** | `1.0.4-14` | `BlurTransformer` ASM 改写 `GuiScreen.drawWorldBackground` 并竞争 `EntityRenderer.shaderGroup` | 双端通用 | ASM 字节码核查 | 互斥（见第 3 节） |

> 注 1：**ModularUI `3.1.6` + Hwyla `1.8.26-B41` 上游冲突说明**：在 ModularUI 3 界面（如精妙背包）内查看物品时模组名会出现两次，并非 Modern UI 引起。原因是 `com.cleanroommc.modularui.api.MCHelper.getItemToolTip` 在调用原版 `GuiScreen.getItemToolTip`（触发 `ItemTooltipEvent`，由 Hwyla 附加第 1 个模组名）后，**仅检查了是否安装 `modnametooltip`** 而未检查 `waila` / 末尾去重，直接无条件追加了第 2 个模组名。

---

## 3. 分模组详细审计与适配说明

### Universal Tweaks (`1.21.0`)
- **Smooth Scrolling（`UTGuiScrollingListMixin` & `UTGuiSlotMixin`）**：
  - 审计发现 Universal Tweaks 的 `UTGuiScrollingListMixin` 对 `GuiScrollingList.handleMouseInput` 的 `Mouse.getEventDWheel()` 使用了 `@Redirect`，而 `UTGuiSlotMixin` 对 `GuiSlot.handleMouseInput` 的 `Mouse.getEventDWheel()` 使用了 `@Inject`。
  - **已修复**：`MixinGuiScrollingList` 改为 `@ModifyVariable(at = @At("STORE"), index = 4)` 拦截局部滚轮变量；`MixinGuiSlot` 改为 `priority = 1100` 的 `@Inject(..., cancellable = true)`。当 UT 未启用 Smooth Scrolling 时由 Modern UI 接管；若玩家显式启用 UT Smooth Scrolling，则零崩溃且自动让位、不双重滚动。
- **Uncap FPS（`UTUncapFPSMixin`）**：
  - `MixinMinecraft.onGetLimitFramerate` 移至 `HEAD`（`priority = 900`），窗口非激活/最小化时优先执行降帧，避免被 UT 的 `UTUncapFPSMixin` 提前返回绕过。
- **其他已核对客户端 Tweak**：`UTDisableTextShadowing`、`UTDefaultGuiColors`、`UTPotionAmplifierMixin`、`UTCompactMessageMixin` 均与 `MixinFontRenderer` 完全兼容。

### CoFHCore (`4.6.6.1`，热力膨胀 / Thermal 全系)
- 字节码审计发现 `cofh.core.gui.GuiContainerCore.drawTooltipHoveringText` 使用 9 次硬编码 `drawGradientRect` 绘制机器能量槽、流体槽与侧边 Tab 提示，完全绕过了 Forge `GuiUtils`。
- **已适配**：通过零依赖 Late Mixin `MixinCoFHGuiContainerCore`（`@Pseudo`）在开启 Modern UI Tooltip 时将其路由至 `GuiUtils.drawHoveringText`，自动获得圆角 SDF 边框与现代排版；关闭 Modern UI Tooltip 时无损回退原实现。
- `cofh.core.render.FontRendererCore` 继承 `FontRenderer` 并注册了自定义精灵字符渲染器；因 `MixinFontRenderer` 严格检查 `this == mc.fontRenderer`，不会破坏其自定义图标渲染。

### Thaumcraft 6 (`6.1.BETA26`)
- **自定义 Tooltip 接管**：`thaumcraft.client.lib.UtilsFX.drawCustomTooltip`（6 参重载委托至 7 参重载）使用 9 次硬编码 `drawGradientRect` 绕过 `GuiUtils`，影响魔导手册研究浏览页、研究台、悬浮按钮等。已通过零依赖 Late Mixin `MixinThaumcraftUtilsFX` 路由至 `GuiUtils.drawHoveringText`，同时保留 `subTipColor` 首行/灰字着色并清理 TC6 专用的 `"@@"` 副标题前缀标记。
- **源质提示与扭曲着色器**：`RenderEventHandler.tooltipEvent` 监听 `RenderTooltipEvent.PostBackground`，随 `TooltipRenderer` 矩阵平移精准对齐；`ShaderHandler` 使用独立的 `RenderEventHandler.shaderGroups` 表，不覆盖 `EntityRenderer.shaderGroup`，与 `BlurHandler` 互不冲突。

### JourneyMap (`5.7.1p3`)
- **Tooltip 接管**：`journeymap.client.ui.component.JmUI.drawHoveringText(List, int, int, FontRenderer)` 硬编码 9 次 `drawGradientRect` 绕过 `GuiUtils`。已通过零依赖 Late Mixin `MixinJourneyMapJmUI` 接管至 Modern UI Tooltip 管线。
- **全屏地图模糊避让**：`BlurHandler` 内置跳过 `journeymap.client.ui.fullscreen.Fullscreen` 与 `MapChat`。

### ModularUI 3 (`3.1.6`) & Retro-Sophisticated-Backpacks (`1.1.7`)
- ModularUI 3 的 `RichTooltipEvent.Pre` 直接继承 `net.minecraftforge.client.event.RenderTooltipEvent.Pre`，默认自动接入圆角 SDF Tooltip 与 AppleSkin 内嵌食物条。
- 建议保持 `modularui.cfg` 中 `replaceVanillaTooltips=false`，避免反向抢占原版 Tooltip。
- 若部分 ModularUI 3 控件在 `RichTooltip` 中混入非文本图形组件（`IDrawable`），经 `RenderTooltipEvent.Pre` 接管时仅渲染文本行。

### Quark (`r1.6-179`) & Botania (`r1.10-364.4`)
- Quark 的 `VisualStatDisplay`、`ShulkerBoxTooltip`、`MapTooltip` 及 Botania 的 `TooltipAdditionDisplayHandler` 均监听 `RenderTooltipEvent.PostBackground/PostText` 并使用事件坐标；`TooltipRenderer` 已在发事件前同步施加 `exactPositioning` 子像素偏移与滚动平移，彻底消除相对抖动。
- Quark 的 `FoodTooltip.getIncompatibleMods()` 内置检测 `"appleskin"`，安装 AppleSkin 时自动停用，不与 `AppleSkinIntegration` 重绘。

### AppleSkin (`1.0.14`) & AppleCore (`3.4.0`)
- `AppleSkinIntegration` 通过反射读取 AppleSkin 与 AppleCore 修正后的饥饿值/饱和度数据，将其直接绘入 Modern UI 圆角 Tooltip 内部，同时自动注销 `MinecraftForge.EVENT_BUS` 上的 `TooltipOverlayHandler` 消除外部独立方框；关闭选项时自动恢复原版外部框。

### FTBLib / FTB Quests、BetterQuesting、AE2、TiC 2 / Mantle、Forestry、Mekanism、IC2、Patchouli
- **FTBLib / BetterQuesting / Forestry / Mekanism / IC2 / AE2 / TiC 2 冶炼炉**：经字节码核查均直接走 `GuiUtils.drawHoveringText`、`GuiScreen.drawHoveringText` 或标准 `RenderTooltipEvent`，零侵入自动适配 Modern UI Tooltip。
- **AE2 终端物品数**：`StackSizeRenderer` / `FluidStackSizeRenderer` 对 `mc.fontRenderer` 施加 2D 缩放，由 `TextLayoutEngine.computeDeviceFontSize` 自动以对应物理字号高清光栅化。
- **Patchouli**：`BookTextRenderer` 临时切换 `setUnicodeFlag(true)`，因 `MixinFontRenderer` 测量与绘制口径完全一致，书本自动换行无溢出。
- **TiC 2 (`CustomFontRenderer`) / BetterQuesting (`BqFontRenderer`) / Xaero (`CustomTextFieldFontRendererWrapper`)**：均为独立 `FontRenderer` 子类，`MixinFontRenderer` 严格限定仅拦截 `this == mc.fontRenderer`，避免破坏其特殊格式或脱敏逻辑。

### OptiFine (`HD_U_G6_pre1`) / Iris API 与光影包
- 已核实 `OptiFine_1.12.2_HD_U_G6_pre1` 中的 `net.optifine.shaders.Shaders.shaderPackLoaded` 静态布尔字段与 `GameSettings.ofFastRender` 字段与 `OptiFineIntegration` 反射签名完全一致。
- `BlurHandler` 在加载 `shaders/post/modernui_blur.json` 前以及每帧 `drawScreenBackground` 中均检查 `ModernUI.areShadersEnabled()`，光影激活时自动停用原版 `ShaderGroup` 模糊通道（保留平滑半透明暗色背景）。

### 明确功能重叠 / 互斥模组
- **Smooth Font (`2.1.4`)**：ASM 重写了 `FontRenderer` 全部渲染/测量方法以及 `ScaledResolution` 构造器，与 Modern UI 文本引擎和 `MixinScaledResolution` 硬冲突，**请勿同时安装**。
- **Blur (`1.0.4-14`)**：`BlurTransformer` 通过 ASM 修改 `GuiScreen.drawWorldBackground` 并竞争 `EntityRenderer.shaderGroup`，与 Modern UI 内置背景模糊功能完全重叠，**请移除 Blur 或仅保留其一**。

---

## 4. 后续待扩展与回归计划

### 待补充审计的外部模组
- **ModularUI 1 & 2**（GregTech CEu / GTCEu 2.8+）
- **The One Probe (TOP)**（准星 HUD 面板与自定义字体测量）
- **InputFix / CocoaInput / IMBlocker**（中英文 IME 在 Forge LWJGL 2 与 Cleanroom SDL3 下的输入交互）
- **Celeritas**（新版 Sodium 1.12.2 移植，核查渲染管线与文字/光影状态）

### 专项实测回归项
- **CoFHCore / Thaumcraft 6 / JourneyMap 实机联测**：验证三个 Late Mixin 在 Enigmatica 2 Expert / MC Eternal 环境下的实际 Tooltip 效果。
- **OptiFine 1.12.2 + 常见光影包**：界面内实时开关光影时验证 `BlurHandler` 自动切换与文字渲染。
- **Cleanroom + Java 25 多模组实测**：验证上述模组在 Cleanroom + SDL3 环境下的实机表现。
- **独立服务端（Dedicated Server）**：验证 `ModernUILateMixins` 与 `CompatMixinPlugin` 在服务端完全跳过、干净启动与停服。
