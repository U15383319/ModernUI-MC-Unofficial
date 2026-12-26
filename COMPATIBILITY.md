# Minecraft 1.12.2 Compatibility Matrix (`Modern UI: Rewind`)

本文档记录 `Retro-ModernUI-MC`（1.12.2 分支，含 **Forge Java 8** 与 **Cleanroom Java 25** 双构建）已完成的第三方模组兼容审计、修复适配与实测状态。  
所有第三方模组适配均保持 **零强依赖** 设计（Forge 版仅要求 `MixinBooter`，Cleanroom 版要求 `Cleanroom >= 0.7.0-alpha`）：可选联动通过安全反射或低侵入 Mixin（避免破坏性 `@Redirect`）实现。

---

## 1. 运行环境验证

| 运行环境 | 测试配置 | 检查项目 | 状态 |
| :--- | :--- | :--- | :--- |
| **Forge + Oracle JDK 8** | Forge `14.23.5.2860`, MixinBooter `12.8`, Oracle JDK `1.8.0_391` | ~68 模组联测、内置 OFL-1.1 字体与 T2K CFF UPM=2048 自动补偿、Auto GUI 缩放、Tooltip、背景模糊、配置中心 | 已实测通过 |
| **Forge + OpenJDK 8 (FreeType)** | Azul OpenJDK `1.8.0_432` | 内置字体光栅化指标验证（`Inter Frozen Medium` / `Source Han Sans CN Medium` 保持 `1.0x` 原样渲染） | 已验证通过 |
| **Cleanroom + Java 25** | Cleanroom `0.7.14-alpha`, JDK `25.0.4.1`, `modernui-core 3.13.0`, SDL3 / LWJGL 3 | 完整 Material 3 设置中心、SDF 文本引擎、`bootstrap.properties`、SRG 混淆包构建与字体指标验证 | 已构建验证 |
| **生产混淆包（SRG）** | `forge/gradlew build` & `cleanroom/gradlew build` | 双模块 Mixin Refmap（`mixins.modernui.refmap.json`）与 `reobfJar` 持续校验 | 已持续验证 |

---

## 2. 模组兼容总览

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
| **OptiFine / Iris API** | 可选反射兼容 | `OptiFineIntegration` / `IrisApiIntegration`：光影激活时自动停用 `ShaderGroup` 模糊、禁用 FastRender、让出 Zoom 键 | 双端通用 | 代码适配（待专项实测） | 已适配 |
| **JourneyMap** | 可选兼容 | `BlurHandler` 内置跳过全屏地图 `Fullscreen` / `MapChat` 模糊通道 | 双端通用 | 代码适配（待专项实测） | 已适配 |
| **Smooth Font / Blur（独立模糊）** | — | 功能完全重叠（见第 3 节互斥说明） | 双端通用 | 机制核查 | 不建议同时启用 |

> 注 1：**ModularUI `3.1.6` + Hwyla `1.8.26-B41` 上游冲突说明**：在 ModularUI 3 界面（如精妙背包）内查看物品时模组名会出现两次，并非 Modern UI 引起。原因是 `com.cleanroommc.modularui.api.MCHelper.getItemToolTip` 在调用原版 `GuiScreen.getItemToolTip`（触发 `ItemTooltipEvent`，由 Hwyla 附加第 1 个模组名）后，**仅检查了是否安装 `modnametooltip`** 而未检查 `waila` / 末尾去重，直接无条件追加了第 2 个模组名。

---

## 3. 分模组详细审计与适配说明

### Universal Tweaks (`1.21.0`)
- **Smooth Scrolling（`UTGuiScrollingListMixin` & `UTGuiSlotMixin`）**：
  - 审计发现 Universal Tweaks 的 `UTGuiScrollingListMixin` 对 `GuiScrollingList.handleMouseInput` 的 `Mouse.getEventDWheel()` 使用了 `@Redirect`，而 `UTGuiSlotMixin` 对 `GuiSlot.handleMouseInput` 的 `Mouse.getEventDWheel()` 使用了 `@Inject`。
  - 如果 Modern UI 同样使用 `@Redirect`，在玩家同时开启 UT Smooth Scrolling 时会导致 Mixin 启动硬崩溃。
  - **已修复**：`MixinGuiScrollingList` 改为 `@ModifyVariable(at = @At("STORE"), index = 4)` 拦截局部滚轮变量；`MixinGuiSlot` 改为 `priority = 1100` 的 `@Inject(..., cancellable = true)`。当 UT 未启用 Smooth Scrolling 时由 Modern UI 接管；若玩家显式启用 UT Smooth Scrolling，则零崩溃且自动让位、不双重滚动。
- **Uncap FPS（`UTUncapFPSMixin`）**：
  - 审计发现 `UTUncapFPSMixin` 在 `Minecraft.getLimitFramerate()` 的 `HEAD` 提前返回 `gameSettings.limitFramerate`，曾导致 Modern UI 原本挂在 `RETURN` 的后台/最小化降帧失效。
  - **已修复**：`MixinMinecraft.onGetLimitFramerate` 移至 `HEAD`（`priority = 900`），窗口非激活/最小化时优先执行降帧，窗口激活时正常放行给原版或 UT。
- **其他已核对客户端 Tweak**：`UTDisableTextShadowing`（`@ModifyVariable` 修改 `dropShadow`）、`UTDefaultGuiColors`（`@ModifyVariable` 修改文字颜色）、`UTPotionAmplifierMixin`、`UTCompactMessageMixin` 均工作在 `FontRenderer.renderStringAtPos` 之前或使用标准 API，与 `MixinFontRenderer` 完全兼容。

### HEI / JEI、JEI Integration & Just Enough Characters
- **HEI (`mezz.jei.gui.TooltipRenderer`)**：所有重载最终统一调用 `GuiUtils.drawHoveringText`，无缝走 Modern UI 圆角 Tooltip、自适应稀有度边框与 AppleSkin 食物条。
- **JEI Integration**：通过标准 `ItemTooltipEvent` 注入 NBT/矿词/耐久/燃烧时间等信息，完全兼容。
- **JEC**：拼音搜索与 `MixinGuiTextField` 撤销/重做及聊天补全互不冲突。

### ModularUI 3 (`3.1.6`) & Retro-Sophisticated-Backpacks (`1.1.7`)
- **Tooltip 接管**：ModularUI 3 的 `RichTooltipEvent.Pre` 直接继承 `net.minecraftforge.client.event.RenderTooltipEvent.Pre`，因此默认即可被 Modern UI 的 `ClientEventHandler` 拦截并渲染为圆角 SDF Tooltip（包括自适应边框和 AppleSkin 内嵌食物条）。
- **配置注意**：`modularui.cfg` 中的 `replaceVanillaTooltips` 建议保持默认 `false`，否则 ModularUI 的 `GuiUtilsMixin` 会反过来抢占原版 Tooltip。
- **已知上游限制**：对于纯文本物品提示（如精妙背包物品槽）显示完整；若某些 ModularUI 3 自定义控件在 `RichTooltip` 中内嵌了非文本图形组件（`IDrawable`），在被 `RenderTooltipEvent.Pre` 接管时仅会渲染其文本行。

### Quark (`r1.6-179`)
- **`VisualStatDisplay`（护甲/攻击/攻速图标）**：监听 `RenderTooltipEvent.PostBackground` / `PostText`。`TooltipRenderer` 已在分发事件前对 OpenGL ModelView 矩阵施加 `exactPositioning` 子像素偏移与滚动平移，彻底消除图标与 Modern UI 边框的相对抖动。
- **`ShulkerBoxTooltip` & `MapTooltip`**：均通过 `RenderTooltipEvent.PostText` 读取 `event.getX()` / `event.getY()` 绘制预览框，同步受益于矩阵平移对齐。
- **`FoodTooltip`**：经字节码核查，`FoodTooltip.getIncompatibleMods()` 返回 `{"appleskin"}`，安装 AppleSkin 时 Quark 会自动禁用自身食物提示，不会与 `AppleSkinIntegration` 发生双重绘制。

### AppleSkin (`1.0.14`) & AppleCore (`3.4.0`)
- `AppleSkinIntegration` 通过反射读取 AppleSkin 与 AppleCore 修正后的饥饿值/饱和度数据，将其直接绘入 Modern UI 圆角 Tooltip 内部（对齐 1.17+ 体验），同时自动注销 `MinecraftForge.EVENT_BUS` 上的 `TooltipOverlayHandler` 消除外部独立方框；关闭 `appleSkinIntegration` 或 `tooltip` 选项时自动恢复原版外部框。

### Patchouli (`1.0-23.6`)
- 经字节码核查，`BookTextRenderer.render` 在非方块字体模式下会临时调用 `font.setUnicodeFlag(true)` 并绘制单词，结束后还原。由于 `MixinFontRenderer` 将 `getStringWidth`、`getCharWidth`、`trimStringToWidth` 和 `renderStringAtPos` 全部一致路由至 `TextLayoutEngine`，`BookTextParser` 排版测量与实际渲染完全一致，不会出现换行溢出或截断错位。

### Xaero's World Map (`1.47.0`) & Better PvP (`26.6.0`)
- **全屏地图模糊避让**：`BlurHandler` 内置跳过 `xaero.map.gui.GuiMap`（及 JourneyMap `Fullscreen` / `MapChat`），打开不透明全屏地图时不再浪费 `ShaderGroup` 后处理或产生闪烁。
- **输入脱敏包装器兼容**：Better PvP 的 `CustomTextFieldFontRendererWrapper` 继承 `FontRenderer` 并在调用 `censor()` 后转发给 `mc.fontRenderer`。由于 `MixinFontRenderer` 严格限定仅拦截 `this == mc.fontRenderer`，不会绕过其脱敏逻辑，同时最终渲染仍享受 Modern UI 现代矢量字体。

### Enchanting Plus (`5.0.179`)
- **边距翻折与界面过大**：新增 `MixinScaledResolution` + `useNewGuiScale`（对齐上游 3.12+ V4 响应式缩放，2K=`4x` / 4K=`6x`，且开启文本引擎后解除 Unicode 仅偶数倍率限制），保证高级附魔台侧边信息框有足够边距不再向内翻折遮挡物品槽。
- **提示框标题空行误判**：`TooltipRenderer.shouldShowTitleGap` 修复了对无物品（`ItemStack.EMPTY`）多行段落与空行分隔提示框的误判，不再错误居中标题或插入多余分割线。

### OptiFine / Iris API 与光影包
- `BlurHandler` 在加载 `shaders/post/modernui_blur.json` 前以及每帧 `drawScreenBackground` 中均检查 `ModernUI.areShadersEnabled()`，光影激活时自动停用原版 `ShaderGroup` 模糊通道（保留平滑半透明暗色背景），防止黑屏或渲染状态冲突。
- 检测到 OptiFine 时自动关闭 `FastRender` 并让出 Zoom 键；字体图集使用纯白 RGB + Alpha 的 `RGBA8` 纹理并保护 OpenGL 着色器状态，保证光影下文字清晰不发黑。

### 明确功能重叠 / 不建议同启模组
- **Smooth Font**：直接重写原版 `FontRenderer`，与 Modern UI 现代文本引擎功能完全互斥；若必须共存请在 Modern UI 配置中关闭 `Modern Text Engine`。
- **Blur（独立背景模糊模组）**：与 `BlurHandler` 竞争 `EntityRenderer.shaderGroup`，请关闭其中一个的背景模糊功能。

---

## 4. 后续待扩展与回归计划

### 高优先级 1.12.2 热门外部模组待审计
- **UI / Tooltip / 独立字体框架**：
  - **ModularUI 1 & 2**（GregTech CEu / GTCEu Modern 前身，核查 `GuiDraw` 紫框替换与自定义文本渲染）
  - **The One Probe (TOP)**（准星 HUD 面板与自定义字体测量）
  - **Mantle & Tinkers' Construct 2**（手册自定义字体与冶炼炉流体槽 Tooltip）
  - **Botania**（植物魔法辞典排版与魔力 HUD）
  - **Thaumcraft 6**（Tooltip 源质图标叠加、扭曲 `ShaderGroup` 与 `BlurHandler` 冲突核查）
  - **FTB Quests / BetterQuesting**（任务书自定义 Tooltip、滚动列表与全屏背景）
  - **Applied Energistics 2 (AE2 Unofficial Extended Life)**（终端缩放物品数与搜索框）
  - **Forestry / CoFHCore (Thermal) / EnderIO / Mekanism**（自定义侧边 Tab、流体/能量槽 Tooltip）
- **性能 / 渲染 / 输入法**：
  - **Nothirium / Alfheim / VintageFix / Celeritas / CensoredASM (LoliASM)**（渲染状态、字体缓存、客户端微调项逐项排查）
  - **InputFix / CocoaInput / IMBlocker**（中英文 IME 在 Forge LWJGL 2 与 Cleanroom SDL3 下的输入交互）

### 专项实测回归项
- **OptiFine 1.12.2 + 常见光影包**：界面内实时开关光影时验证 `BlurHandler` 自动切换与文字渲染。
- **Cleanroom + Java 25 多模组实测**：验证上述高相关性模组在 Cleanroom + SDL3 环境下的实机表现。
- **独立服务端（Dedicated Server）**：验证无客户端类泄漏、干净启动与停服。
