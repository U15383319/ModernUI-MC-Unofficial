# Minecraft 1.7.10 Compatibility Matrix (`Modern UI: Rewind`)

本文档记录 `Retro-ModernUI-MC` 1.7.10 分支已完成的兼容适配、逐项检查维度与实测状态。  
所有第三方模组适配均采用 **零强依赖** 设计（生产包仅要求 `UniMixins`）：可选模组通过 `ModernUILateMixins`（`ILateMixinLoader` + 类资源探测）或安全反射按需激活。

---

## 1. 运行环境验证

| 运行环境 | 测试配置 | 检查项目 | 状态 |
| :--- | :--- | :--- | :--- |
| **Java 25 + LWJGL3ify** | Forge `10.13.4.1614`, LWJGL3ify `3.0.33`, UniMixins `0.3.1` | 15 模组（41 个活跃 Mod 容器）联测、矢量字体与彩色 Emoji、圆角 SDF Tooltip、配置中心 UI、模糊背景 | 已实测通过 |
| **Java 8 原生 Forge** | Forge `10.13.4.1614`, UniMixins `0.3.1`（Jabel 单包 Java 8 字节码） | 核心客户端启动、字体渲染、Tooltip、配置界面基础验证 | 已实测通过（核心包） |
| **独立服务端（Dedicated Server）** | `runServer --args=nogui` | `@SideOnly` 隔离、避免客户端资源重载 Lambda 污染 `@Mod` 主类、干净启动并停服 | 已实测通过 |
| **生产混淆包（SRG）** | `./gradlew build`（无 `-PcompatTest`） | `checkstyleMain`、`reobfJar`、`javap` 核查全部 Early/Late Mixin 的 SRG 字段与方法映射 | 已持续验证 |

---

## 2. 模组兼容总览

| 模组 | 实测版本 | 接入方式 | 验证方式 | 状态 |
| :--- | :--- | :--- | :--- | :--- |
| **UniMixins / GTNHMixins** | `0.3.1` / `2.2.0` | `IEarlyMixinLoader` + `ILateMixinLoader` | 联测 + 生产构建 | 已通过 |
| **Angelica（含 Iris / NotFine）** | `2.1.61` | Mixin 优先级协调 + 反射检测 + 独立 Alpha 混合 | 联测 + 截图验证 | 已通过 |
| **Hodgepodge** | `2.7.206` | 原生解析扩展颜色/渐变格式码 | 联测 + 截图验证 | 已通过 |
| **GTNHLib** | `0.11.48` | 零依赖反射桥接 `RenderTooltipEvent` | 联测 + 日志验证 | 已通过 |
| **NEI / CodeChickenCore / CCL** | `2.8.117-GTNH` / `1.4.16` | Late Mixin（`MixinGuiContainerManager`, `MixinGuiDraw`） | 联测 + 截图验证 | 已通过 |
| **ModularUI 1** | `1.3.4` | Late Mixin（`MixinModularUI1Gui`, `MixinModularUI1GuiHelper`） | 联测 + 截图验证 | 已通过 |
| **ModularUI 2** | `2.3.88-1.7.10` | Late Mixin（`MixinModularUI2GuiDraw`） | 联测 + 截图验证 | 已通过 |
| **Waila (GTNH)** | `1.20.3` | Late Mixin（`MixinWailaOverlayRenderer`） | 联测 + 截图验证 | 已通过 |
| **AppleCore (GTNH)** | `3.3.13` | 反射集成 + FML 总线接管 | 联测 + 截图验证 | 已通过 |
| **Applied Energistics 2 (GTNH)** | `rv3-beta-1104-GTNH` | 字节码审计确认无需侵入式 Mixin | 联测 + 字节码核查 | 已通过 |
| **Thaumcraft 4** | `4.2.3.5` | Late Mixin（`MixinThaumcraftUtilsFX`）+ 渲染审计 | 联测 + 截图验证 | 已通过 |
| **Baubles Expanded** | `2.2.21-GTNH` | 原生无冲突共存 | 联测 + 截图验证 | 已通过 |
| **BetterQuesting (GTNH)** | `3.10.2-GTNH` | Late Mixin（`MixinBetterQuestingRenderUtils`） | 联测 + 截图验证 | 已通过 |
| **Forestry (GTNH)** | `4.12.4` | Late Mixin（`MixinForestryGuiUtil`） | 联测 + 字节码/SRG 核查 | 已通过 |
| **Mantle (GTNH)** | `0.6.0` | Late Mixin（`MixinMantleSmallFontRenderer`） | 联测 + 字节码核查 | 已通过 |
| **Tinkers' Construct (GTNH)** | `1.15.10-GTNH` | Late Mixin（`MixinSmelteryGui`）+ Mantle 字体 | 联测 + 字节码/SRG 核查 | 已通过 |
| **JourneyMap 5.x (GTNH 标准)** | `1.7.10-5.1.4p8` | `@Pseudo` Late Mixin（`MixinJourneyMap5JmUI`）+ 模糊避让 | 联测 + 字节码/SRG 核查 | 已通过 |
| **JourneyMap 6.x** | `1.7.10-6.0.10` | `@Pseudo` Late Mixin（`MixinJourneyMapJmUI`, `MixinJourneyMapJmUILegacy`）+ 模糊避让 | 字节码核查 + Mixin 加载验证 | 已适配（注 1） |
| **CoFHCore** | `3.1.4-329` | 作为传递依赖同环境共存 | 联测无冲突 | 已共存 |
| **OptiFine / AppleSkin / Xaero** | 可选反射兼容 | `OptiFineIntegration` / `AppleSkinIntegration` / `BlurHandler` 地图白名单 | 代码兼容适配 | 待专项实测 |

> 注 1：JourneyMap `6.0.10` 本身与 Hodgepodge `2.7.206` 的 `journeymap.MixinConstants` 存在上游冲突；在无 Hodgepodge 冲突时我们的 `MixinJourneyMapJmUI` / `MixinJourneyMapJmUILegacy` 已验证可成功注入，在 GTNH 环境下则自动启用 `MixinJourneyMap5JmUI` 匹配 `5.1.4p8`。

---

## 3. 分模组详细检查项

### Angelica（含 Iris 光影、HUDCaching、BatchingFontRenderer、Zoom）
- **字体渲染优先级**：`MixinFontRenderer` 设为 `priority = 900` 并在 `drawString` / `renderString` 入口拦截，确保开启 Modern UI 字体引擎时优先于 Angelica 的 `BatchingFontRenderer`（默认 `1000`）；关闭引擎后无损回退。
- **HUDCaching 离屏 FBO Alpha 保护**：`TextLayoutEngine`、`TooltipRenderer`、`BlurHandler`、`AppleSkinIntegration` 统一使用 `glBlendFuncSeparate(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ONE_MINUS_SRC_ALPHA)`，避免离屏 HUD FBO 出现透明挖洞。
- **光影与背景模糊互斥**：`IrisApiIntegration` 反射检测 `IrisApi` 与 `AngelicaConfig`，当光影包激活时（含界面内实时切换）自动停用原版 `ShaderGroup` 模糊通道防止黑屏/闪烁。
- **缩放键避让**：仅在 `AngelicaConfig.enableZoom` 为 `true` 时让出缩放键，避免两个缩放功能叠加。

### Hodgepodge & GTNH 扩展文本格式
- **24-bit RGB 与双色渐变**：`TextLayout`（`COLOR_RGB` 标志）与 `TextLayoutEngine` 原生解析 `§x§R§R§G§G§B§B` 真彩色和 `§g§x...§x...` 逐字渐变文本。
- **扩展控制码清理**：正确消费 `§u`（自定义阴影色）以及 `§q` / `§z` / `§v` 效果码，不残留乱码字符。
- **自适应边框取色**：`TooltipRenderer` 的 `collectColors` / `findSingleStyle` / `isBlankLine` 均已识别 `§x` 与 `§g` 颜色。

### GTNHLib
- **`RenderTooltipEvent` 桥接**：`GTNHLibIntegration` 通过零依赖反射在 `MixinGuiScreen.onDrawHoveringText` 触发 GTNHLib 的 `RenderTooltipEvent`，完整支持事件取消、`alternativeRenderer`、坐标/字体修改以及自定义边框渐变色（自动提升低 Alpha 边框在 SDF 细描边上的可见度）。

### NEI / CodeChickenCore / CodeChickenLib
- **悬停物品同步**：`MixinGuiContainerManager` 同步 NEI 物品列表、书签、配方界面与背包槽位的 `activeStack`，保证自适应稀有度边框与 AppleCore 食物条一致生效。
- **自定义 Tooltip 与行处理器**：`MixinGuiDraw` 拦截 `GuiDraw.drawMultilineTip`，支持 `GuiDraw.ITooltipLineHandler` 自定义图形行渲染、`\u00a7h` 行间距标记，并在 `finally` 中安全清理 `tipLineHandlers`。

### ModularUI 1 & ModularUI 2
- **ModularUI 1（GT5u 旧版 UI）**：
  - `MixinModularUI1Gui` 拦截 `ModularGui.renderToolTip(5参)` 恢复槽位 `activeStack` 追踪。
  - `MixinModularUI1GuiHelper` + `ModularUI1TextRendererBridge` 拦截 `GuiHelper.drawHoveringTextFormatted`，保留其 `TextRenderer` 排版、缩放与对齐，同时将 9-rect 紫色底框替换为 Modern UI SDF 背景。
- **ModularUI 2**：
  - `MixinModularUI2GuiDraw` 拦截 `GuiDraw.drawTooltipBackground`，保留 MUI2 富文本/图标内容与 `RichTooltipEvent.Color` 自定义边框色；同时核查 1.7.10 MUI2 `MCHelper.getItemToolTip` 确认不存在 1.12.2 版本的重复模组名问题。
  - 确认 MUI2 `GuiScreenWrapper` / `GuiContainerWrapper` 自动兼容背景模糊。

### Waila (GTNH)
- **HUD 悬浮信息框美化**：`MixinWailaOverlayRenderer` 拦截 `OverlayRenderer.drawTooltipBox(7参)`，通过 `TooltipRenderer.drawOverlayBox` 绘制 Modern UI 圆角 SDF 卡片，并尊重 Waila 配置的透明度与自定义调色板。

### AppleCore (GTNH)
- **生命周期与防双绘**：初始化延迟至 `POSTINITIALIZATION` 后并在进入主界面时同步钩子，避免 `preInit` 阶段因加载顺序导致 `AppleCoreAPI.accessor` 为空；自动注销 `FMLCommonHandler.instance().bus()` 上的 `squeek.applecore.client.TooltipOverlayHandler`（关闭 Modern UI Tooltip 时自动恢复），消除 `(0, 0)` 残留紫框与双重绘制。
- **配置与贴图坐标适配**：遵守 `SHOW_FOOD_VALUES_IN_TOOLTIP` 与 `ALWAYS_SHOW_FOOD_VALUES_TOOLTIP`；适配 AppleCore 1.7.10 的 `applecore:textures/icons.png` 贴图布局（`9x9 @ v=0/9`、`u=0,9,18,27,36` 按 `0.75x` 叠绘在空饥饿槽底图上），基线数值采用 `getFoodValues(stack)` 与 `getFoodValuesForPlayer(stack, player)` 保持与原版 AppleCore 行为一致。

### Applied Energistics 2 (GTNH)
- **零侵入核查**：通过 `javap` 核查确认 `AEBaseGui$AEGuiTooltip` 已委托至 `GuiDraw.drawMultilineTip`、`AEBaseGui` 走标准 `GuiContainer`/`GuiScreen` 路径、`StackSizeRenderer` 使用 `FontRenderer + glScalef`（由 `TextLayoutEngine.detectUniform2DScale()` 自动高清光栅化），联测确认无冲突。

### Thaumcraft 4
- **自定义 Tooltip 拦截**：`MixinThaumcraftUtilsFX` 拦截 `UtilsFX.drawCustomTooltip`（已核对 SRG 重映射），保留首行 `subTipColor` 与后续行灰字样式并统一为 Modern UI 圆角卡片。
- **扭曲着色器与 Shift 要素排查**：核查确认 `RenderEventHandler.shaderGroups` 不覆盖 `EntityRenderer.theShaderGroup`（与 `BlurHandler` 互不干扰）；`ClientTickEventsFML.renderAspectsInGui` 使用独立 `glPushMatrix/glPushAttrib` 且绘于鼠标上方，与 Tooltip 无状态污染。

### BetterQuesting (GTNH)
- **任务书全局 Tooltip 拦截**：`MixinBetterQuestingRenderUtils` 拦截 `RenderUtils.drawHoveringText(8参)`，覆盖任务节点、奖励槽、按钮及 `GuiScreenCanvas`，并完整传递 `ItemStack` 上下文。

### Forestry (GTNH)
- **控件提示拦截与坐标还原**：`MixinForestryGuiUtil` 拦截 `GuiUtil.drawToolTips`，在 `drawGuiContainerForegroundLayer` 中通过 `glTranslatef(-guiLeft, -guiTop, 0)` 还原全屏坐标，确保储罐/蜂箱/侧边栏提示在屏幕边缘正确裁剪与滚动。

### Tinkers' Construct & Mantle (GTNH)
- **冶炼炉液体/燃料槽提示**：`MixinSmelteryGui` 拦截 `SmelteryGui.drawToolTip`，还原 GUI 平移偏移至屏幕坐标后交由 Modern UI 渲染。
- **匠魂手册独立字体引擎**：`MixinMantleSmallFontRenderer` 接管未继承 `FontRenderer` 的 `mantle.client.SmallFontRenderer`（含 `drawString`、`renderString`、`getStringWidth`、`getCharWidth`、`trimStringToWidth`、`sizeStringToWidth`、`bidiReorder`），使所有 Mantle / 匠魂手册享受现代矢量排版与中文清晰渲染。

### JourneyMap（5.x & 6.x）
- **双版本 Tooltip 适配**：通过 `@Pseudo` + 类探测分别适配 5.x（`journeymap.client.ui.component.JmUI.drawHoveringText`）与 6.x（`screens.JmUI` / `screens.JmUILegacy` 的 `renderWrappedToolTip`）。
- **全屏地图模糊避让**：`BlurHandler` 内置跳过 `journeymap.client.ui.fullscreen.Fullscreen`、`MapChat`（及 `xaero.map.gui.GuiMap`）的背景模糊通道，避免对不透明全屏地图浪费后处理或引发开合闪烁。

---

## 4. 后续待扩展与回归计划

- **高优先级热门 1.7.10 / GTNH 模组待排查**：
  - **Botania**（辞典 `GuiLexicon` 自定义字体/Tooltip、魔力 HUD）
  - **IC2 / GregTech 5 Unofficial**（机器 GUI、NEI 配方页、GT5u Tooltip / 覆盖层）
  - **EnderIO / Thermal Expansion / CoFHCore**（`GuiBase` 自定义元素提示与 Tab 栏）
  - **Mekanism / Twilight Forest / Bibliocraft**（特殊流体槽 Tooltip、书本/展示架字体）
- **专项实测项**：
  - Java 8 原生 Forge + 非 Angelica/LWJGL3ify 环境的完整多模组回归
  - OptiFine 1.7.10 与 AppleSkin 1.7.10 的独立实测
