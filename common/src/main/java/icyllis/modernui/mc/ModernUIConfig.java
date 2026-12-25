/*
 * Modern UI.
 * Copyright (C) 2019-2026 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */

package icyllis.modernui.mc;

import icyllis.modernui.mc.client.AppleSkinIntegration;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.GuiScaleSlider;
import icyllis.modernui.mc.client.TooltipRenderer;
import icyllis.modernui.mc.client.WindowModeHandler;
import icyllis.modernui.mc.text.TextLayoutEngine;
import icyllis.modernui.mc.text.VanillaBitmapFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.common.config.Config;

import java.util.Locale;

/**
 * Modern UI client config, stored at {@code config/ModernUI/client.cfg}.
 * <p>
 * The values mirror the "screen", "tooltip" and "general" sections of
 * the original Modern UI client config. Forge generates the in-game
 * config screen from this class automatically.
 */
@Config(modid = ModernUI.ID, name = ModernUI.NAME_CPT + "/client")
@Config.LangKey("modernui.config.title")
public final class ModernUIConfig {

    @Config.Name("screen")
    @Config.LangKey("modernui.config.screen")
    @Config.Comment("Screen Config")
    public static final Screen SCREEN = new Screen();

    @Config.Name("tooltip")
    @Config.LangKey("modernui.config.tooltip")
    @Config.Comment("Tooltip Config")
    public static final Tooltip TOOLTIP = new Tooltip();

    @Config.Name("general")
    @Config.LangKey("modernui.config.general")
    @Config.Comment("General Config")
    public static final General GENERAL = new General();

    @Config.Name("text")
    @Config.LangKey("modernui.config.text")
    @Config.Comment("Text Engine Config")
    public static final Text TEXT = new Text();

    private ModernUIConfig() {
    }

    private static String sLastTextSignature;

    private static String sLastFontSignature;

    public static final class Screen {

        @Config.LangKey("modernui.config.screen.animationDuration")
        @Config.Comment("The duration of GUI background color and blur radius animation in milliseconds. (0 = OFF)")
        @Config.RangeInt(min = 0, max = 800)
        public int animationDuration = 200;

        @Config.LangKey("modernui.config.screen.backgroundColor")
        @Config.Comment({
                "The GUI background color in #RRGGBB or #AARRGGBB format. Default value: #99000000",
                "Can be one to four values representing top left, top right, bottom right and bottom left color.",
                "Multiple values produce a gradient effect, whereas one value produces a solid color.",
                "When values is less than 4, the rest of the corner color will be replaced by the last value."})
        public String[] backgroundColor = {"#99000000"};

        @Config.LangKey("modernui.config.screen.blurEffect")
        @Config.Comment({
                "Add blur effect to GUI background when opened, it is incompatible with OptiFine's FXAA shader " +
                        "and some mods.",
                "Disable this if you run into a problem or are on low-end PCs."})
        public boolean blurEffect = true;

        @Config.LangKey("modernui.config.screen.blurWithBackground")
        @Config.Comment({
                "This option means that blur effect only applies for GUI screens with a background.",
                "This is only meaningful when blur effect is enabled."})
        public boolean blurWithBackground = true;

        @Config.LangKey("modernui.config.screen.blurRadius")
        @Config.Comment({
                "The strength for two-pass gaussian convolution blur effect.",
                "samples/pixel = ((radius * 2) + 1) * 2, sigma = radius / 2."})
        @Config.RangeInt(min = 2, max = 18)
        public int blurRadius = 7;

        @Config.LangKey("modernui.config.screen.blurBlacklist")
        @Config.Comment("A list of GUI screen superclasses that won't activate blur effect when opened.")
        public String[] blurBlacklist = {"net.minecraft.client.gui.GuiChat"};

        @Config.LangKey("modernui.config.screen.windowMode")
        @Config.Comment({
                "Control the window mode, normal mode does nothing.",
                "When a borderless mode is selected, F11 toggles between it and a normal window."})
        public WindowModeHandler.WindowMode windowMode = WindowModeHandler.WindowMode.NORMAL;

        @Config.LangKey("modernui.config.screen.useNewGuiScale")
        @Config.Comment({
                "Use Modern UI's responsive Auto GUI scale calculation (matches Modern UI 3.12 / 1.20.1+):",
                "chooses a more comfortable Auto scale on 2K (4x) and 4K (6x) screens and allows odd scales in Unicode mode."})
        public boolean useNewGuiScale = true;

        @Config.LangKey("modernui.config.screen.inventoryPause")
        @Config.Comment("(Beta) Pause the game when inventory (also includes creative mode) opened.")
        public boolean inventoryPause = false;

        @Config.LangKey("modernui.config.screen.framerateInactive")
        @Config.Comment("Framerate limit on window inactive (out of focus or minimized), 0 = no change.")
        @Config.RangeInt(min = 0, max = 255)
        public int framerateInactive = 30;

        @Config.LangKey("modernui.config.screen.framerateMinimized")
        @Config.Comment({
                "Framerate limit on window minimized, 0 = same as framerate inactive.",
                "This value will be no greater than framerate inactive."})
        @Config.RangeInt(min = 0, max = 255)
        public int framerateMinimized = 0;

        @Config.LangKey("modernui.config.screen.masterVolumeInactive")
        @Config.Comment("Master volume multiplier on window inactive (out of focus or minimized), 1 = no change.")
        @Config.RangeDouble(min = 0, max = 1)
        public double masterVolumeInactive = 0.5;

        @Config.LangKey("modernui.config.screen.masterVolumeMinimized")
        @Config.Comment({
                "Master volume multiplier on window minimized, 1 = same as master volume inactive.",
                "This value will be no greater than master volume inactive."})
        @Config.RangeDouble(min = 0, max = 1)
        public double masterVolumeMinimized = 0.25;
    }

    public static final class Tooltip {

        @Config.LangKey("modernui.config.tooltip.enable")
        @Config.Comment("Whether to enable Modern UI tooltip style, or back to vanilla style.")
        public boolean enable = true;

        @Config.LangKey("modernui.config.tooltip.roundedShape")
        @Config.Comment("Whether to use rounded tooltip shapes, or to use vanilla style.")
        public boolean roundedShape = true;

        @Config.LangKey("modernui.config.tooltip.centerTitle")
        @Config.Comment({
                "True to center the tooltip title if rendering an item's tooltip.",
                "Following lines are not affected by this option."})
        public boolean centerTitle = true;

        @Config.LangKey("modernui.config.tooltip.titleBreak")
        @Config.Comment({
                "True to add a title break below the tooltip title line.",
                "TitleBreak and CenterTitle will work/appear at the same time."})
        public boolean titleBreak = true;

        @Config.LangKey("modernui.config.tooltip.exactPositioning")
        @Config.Comment("True to exactly position tooltip to pixel grid, smoother movement.")
        public boolean exactPositioning = true;

        @Config.LangKey("modernui.config.tooltip.colorFill")
        @Config.Comment({
                "The tooltip FILL color in #RRGGBB or #AARRGGBB format. Default: #D4000000",
                "Can be one to four values representing top left, top right, bottom right and bottom left color.",
                "Multiple values produce a gradient effect, whereas one value produces a solid color."})
        public String[] colorFill = {"#D4000000"};

        @Config.LangKey("modernui.config.tooltip.colorStroke")
        @Config.Comment({
                "The tooltip STROKE color in #RRGGBB or #AARRGGBB format.",
                "Default: #F0AADCF0, #F0FFC3F7, #F0BFF2B2 and #F0D27F3D",
                "Can be one to four values representing top left, top right, bottom right and bottom left color.",
                "Multiple values produce a gradient effect, whereas one value produces a solid color.",
                "If less than 4 are provided, repeat the last value."})
        public String[] colorStroke = {"#F0AADCF0", "#F0FFC3F7", "#F0BFF2B2", "#F0D27F3D"};

        @Config.LangKey("modernui.config.tooltip.borderCycleTime")
        @Config.Comment("The cycle time of tooltip border color in milliseconds. (0 = OFF)")
        @Config.RangeInt(min = 0, max = 5000)
        public int borderCycleTime = 1000;

        @Config.LangKey("modernui.config.tooltip.borderWidth")
        @Config.Comment("The width of tooltip border, if rounded, in GUI Scale Independent Pixels.")
        @Config.RangeDouble(min = 0.5, max = 2.5)
        public double borderWidth = 4 / 3.0;

        @Config.LangKey("modernui.config.tooltip.cornerRadius")
        @Config.Comment("The corner radius of tooltip border, if rounded, in GUI Scale Independent Pixels.")
        @Config.RangeDouble(min = 0, max = 8)
        public double cornerRadius = 3;

        @Config.LangKey("modernui.config.tooltip.shadowRadius")
        @Config.Comment({
                "The shadow radius of tooltip, if rounded, in GUI Scale Independent Pixels.",
                "No impact on performance."})
        @Config.RangeDouble(min = 0, max = 32)
        public double shadowRadius = 10;

        @Config.LangKey("modernui.config.tooltip.shadowOpacity")
        @Config.Comment("The shadow opacity of tooltip, if rounded. No impact on performance.")
        @Config.RangeDouble(min = 0, max = 1)
        public double shadowOpacity = 0.35;

        @Config.LangKey("modernui.config.tooltip.adaptiveColors")
        @Config.Comment("When true, tooltip border colors adapt to item's name and rarity.")
        public boolean adaptiveColors = true;

        @Config.LangKey("modernui.config.tooltip.arrowScrollFactor")
        @Config.Comment("Amount to scroll a tall tooltip when pressing Up/Down arrow keys. (0 = OFF)")
        @Config.RangeInt(min = 0, max = 180)
        public int arrowScrollFactor = 60;

        @Config.LangKey("modernui.config.tooltip.appleSkinIntegration")
        @Config.Comment("Render AppleSkin food hunger and saturation icons inside Modern UI tooltips instead of an external box.")
        public boolean appleSkinIntegration = true;
    }

    public static final class General {

        @Config.LangKey("modernui.config.general.ding")
        @Config.Comment("Play a sound effect and flash the window when the game is loaded.")
        public boolean ding = true;

        @Config.LangKey("modernui.config.general.dingSound")
        @Config.Comment("Custom sound event ID to play when loaded (empty = entity.experience_orb.pickup).")
        public String dingSound = "";

        @Config.LangKey("modernui.config.general.dingVolume")
        @Config.Comment("Volume of the ding sound effect when the game finishes loading.")
        @Config.RangeDouble(min = 0, max = 1)
        public double dingVolume = 0.25;

        @Config.LangKey("modernui.config.general.zoom")
        @Config.Comment({
                "Press 'C' key (by default) to zoom 4x, the same as OptiFine's.",
                "This is auto disabled when OptiFine is installed."})
        public boolean zoom = true;

        @Config.LangKey("modernui.config.general.smoothScrolling")
        @Config.Comment("Enable smooth scrolling in vanilla selection lists and Forge scrolling lists.")
        public boolean smoothScrolling = true;

        @Config.LangKey("modernui.config.general.textFieldUndo")
        @Config.Comment("Enable undo (Ctrl+Z) and redo (Ctrl+Y, Ctrl+Shift+Z) in all text fields.")
        public boolean textFieldUndo = true;

        @Config.LangKey("modernui.config.general.guiScaleSlider")
        @Config.Comment({
                "Change the GUI scale option in video settings to a slider,",
                "which covers every scale available for the window size (Auto, 1, 2, 3, 4...)."})
        public boolean guiScaleSlider = true;

        @Config.LangKey("modernui.config.general.emojiShortcodes")
        @Config.Comment("Allow Slack or Discord shortcodes (e.g. :smile:) to be replaced by emoji while typing in chat.")
        public boolean emojiShortcodes = true;

        @Config.LangKey("modernui.config.general.nativeSettings")
        @Config.Comment({
                "Use the classic settings center, which is drawn without the Modern UI framework.",
                "Only matters on Cleanroom, where the framework is available."})
        public boolean nativeSettings = false;
    }

    public enum DefaultFontBehavior {
        IGNORE_ALL(VanillaBitmapFont.BEHAVIOR_IGNORE_ALL),
        KEEP_ASCII(VanillaBitmapFont.BEHAVIOR_KEEP_ASCII),
        KEEP_OTHER(VanillaBitmapFont.BEHAVIOR_KEEP_OTHER),
        KEEP_ALL(VanillaBitmapFont.BEHAVIOR_KEEP_ALL),
        ONLY_INCLUDE(VanillaBitmapFont.BEHAVIOR_ONLY_INCLUDE);

        public final int value;

        DefaultFontBehavior(int value) {
            this.value = value;
        }
    }

    public static final class Text {

        @Config.LangKey("modernui.config.text.enable")
        @Config.Comment({
                "Enable Modern UI text engine, replacing Minecraft's bitmap font with TrueType fonts.",
                "Text will be anti-aliased and rendered at the native resolution of the GUI scale."})
        public boolean enable = true;

        @Config.LangKey("modernui.config.text.firstFontFamily")
        @Config.Comment("The first font family to use. See fallbackFontFamilyList.")
        public String firstFontFamily = "Inter Frozen Medium";

        @Config.LangKey("modernui.config.text.fallbackFontFamilyList")
        @Config.Comment({
                "A list of fallback font families to determine the typeface to use.",
                "The order is first > fallbacks > Java logical SansSerif font.",
                "Each element can be the name of an installed font family (for instance: Segoe UI),",
                "or the path of a font file (for instance: C:/Fonts/x.ttf). Missing fonts are skipped."})
        public String[] fallbackFontFamilyList = {
                "Source Han Sans CN Medium", "Noto Sans", "Segoe UI Variable", "Segoe UI",
                "San Francisco", "Open Sans", "Microsoft YaHei UI", "SimHei", "STHeiti",
                "Segoe UI Symbol", "mui-i18n-compat"};

        @Config.LangKey("modernui.config.text.fontRegistrationList")
        @Config.Comment({
                "A list of additional font files (or directories) to register, for instance: C:/Fonts",
                "Registered font families can be used in firstFontFamily and fallbackFontFamilyList by name.",
                "Font files in the 'resourcepacks' and 'config/ModernUI/fonts' directories are registered too.",
                "For TrueType/OpenType collections, only the first font family will be registered."})
        public String[] fontRegistrationList = {};

        @Config.LangKey("modernui.config.text.colorEmoji")
        @Config.Comment({
                "Render emoji sequences with Google Noto Color Emoji images.",
                "See Unicode emoji specification for details on how this affects text layout."})
        public boolean colorEmoji = true;

        @Config.LangKey("modernui.config.text.baseFontSize")
        @Config.Comment("Control base font size, in GUI scaled pixels. The default and vanilla value is 8.")
        @Config.RangeDouble(min = 6.5, max = 9.5)
        public double baseFontSize = 8;

        @Config.LangKey("modernui.config.text.baselineShift")
        @Config.Comment({
                "Control vertical baseline for vanilla text layout, in GUI scaled pixels.",
                "The vanilla default value is 7."})
        @Config.RangeDouble(min = 4, max = 10)
        public double baselineShift = 7;

        @Config.LangKey("modernui.config.text.shadowOffset")
        @Config.Comment("Control the text shadow offset for vanilla text rendering, in GUI scaled pixels.")
        @Config.RangeDouble(min = 0.2, max = 2)
        public double shadowOffset = 0.8;

        @Config.LangKey("modernui.config.text.antiAliasing")
        @Config.Comment("Enable anti-aliasing for text.")
        public boolean antiAliasing = true;

        @Config.LangKey("modernui.config.text.autoHinting")
        @Config.Comment({
                "Align glyph advances to the pixel grid (font hinting).",
                "Enable if on low-res monitor; disable for linear texts."})
        public boolean autoHinting = true;

        @Config.LangKey("modernui.config.text.cacheLifespan")
        @Config.Comment("Set the recycle time of layout cache in seconds, using least recently used algorithm.")
        @Config.RangeInt(min = 2, max = 15)
        public int cacheLifespan = 6;

        @Config.LangKey("modernui.config.text.defaultFontBehavior")
        @Config.Comment({
                "Controls whether Minecraft resource-pack bitmap fonts (ascii.png / unicode_page_*.png) are kept.",
                "ONLY_INCLUDE uses regex rules from defaultFontRuleSet."})
        public DefaultFontBehavior defaultFontBehavior = DefaultFontBehavior.IGNORE_ALL;

        @Config.LangKey("modernui.config.text.defaultFontRuleSet")
        @Config.Comment({
                "Regex rules used when defaultFontBehavior is ONLY_INCLUDE.",
                "Matches bitmap texture paths (e.g. textures/font/ascii.png, unicode_page_e0) or code points (U+E000)."})
        public String[] defaultFontRuleSet = {};

        @Config.LangKey("modernui.config.text.bitmapOffset")
        @Config.Comment("Horizontal offset in GUI pixels for resource-pack bitmap glyphs.")
        @Config.RangeDouble(min = -2.0, max = 2.0)
        public double bitmapOffset = 0.5;

        @Config.LangKey("modernui.config.text.allowShadow")
        @Config.Comment("Allow text renderer to drop shadow; disable to improve performance.")
        public boolean allowShadow = true;

        @Config.LangKey("modernui.config.text.computeDeviceFontSize")
        @Config.Comment("Rasterize uniformly scaled 2D GUI text at its exact device pixel size for sharp scaled labels.")
        public boolean computeDeviceFontSize = true;
    }

    /**
     * Pushes the config values into runtime handlers. Called on load and on change.
     */
    public static void apply() {
        final Screen s = SCREEN;
        BlurHandler.sBackgroundDuration = s.animationDuration;
        BlurHandler.sBlurEffect = s.blurEffect;
        BlurHandler.sBlurWithBackground = s.blurWithBackground;
        BlurHandler.sBlurRadius = s.blurRadius;
        parseColors(s.backgroundColor, 0x99000000, BlurHandler.sBackgroundColor);
        BlurHandler.INSTANCE.loadBlacklist(s.blurBlacklist);
        BlurHandler.sFramerateInactive = s.framerateInactive;
        BlurHandler.sFramerateMinimized = Math.min(s.framerateMinimized, s.framerateInactive);
        BlurHandler.sMasterVolumeInactive = (float) s.masterVolumeInactive;
        BlurHandler.sMasterVolumeMinimized = (float) Math.min(s.masterVolumeMinimized, s.masterVolumeInactive);
        ClientEventHandler.sInventoryPause = s.inventoryPause;
        boolean guiScaleRuleChanged = GuiScaleSlider.sUseNewGuiScale != s.useNewGuiScale;
        GuiScaleSlider.sUseNewGuiScale = s.useNewGuiScale;
        if (guiScaleRuleChanged) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.currentScreen != null && mc.displayWidth > 0 && mc.displayHeight > 0) {
                ScaledResolution res = new ScaledResolution(mc);
                mc.currentScreen.setWorldAndResolution(mc, res.getScaledWidth(), res.getScaledHeight());
            }
        }
        WindowModeHandler.sWindowMode = s.windowMode != null ? s.windowMode : WindowModeHandler.WindowMode.NORMAL;
        WindowModeHandler.applyIfChanged();

        final Tooltip t = TOOLTIP;
        TooltipRenderer.sTooltip = t.enable;
        TooltipRenderer.sRoundedShapes = t.roundedShape;
        TooltipRenderer.sCenterTitle = t.centerTitle;
        TooltipRenderer.sTitleBreak = t.titleBreak;
        TooltipRenderer.sExactPositioning = t.exactPositioning;
        parseColors(t.colorFill, 0xD4000000, TooltipRenderer.sFillColor);
        parseColors(t.colorStroke, 0xF0AADCF0, TooltipRenderer.sStrokeColor);
        TooltipRenderer.sBorderColorCycle = t.borderCycleTime;
        TooltipRenderer.sBorderWidth = (float) t.borderWidth;
        TooltipRenderer.sCornerRadius = (float) t.cornerRadius;
        TooltipRenderer.sShadowRadius = (float) t.shadowRadius;
        TooltipRenderer.sShadowAlpha = (float) t.shadowOpacity;
        TooltipRenderer.sAdaptiveColors = t.adaptiveColors;
        TooltipRenderer.sArrowScrollFactor = Math.max(0, Math.min(t.arrowScrollFactor, 180));
        AppleSkinIntegration.sEnabled = t.appleSkinIntegration;
        AppleSkinIntegration.syncEventBusHook();

        final General g = GENERAL;
        ClientEventHandler.sDing = g.ding;
        ClientEventHandler.sDingSound = g.dingSound != null ? g.dingSound.trim() : "";
        ClientEventHandler.sDingVolume = (float) Math.max(0.0, Math.min(g.dingVolume, 1.0));
        ClientEventHandler.sZoom = g.zoom;
        ClientEventHandler.sSmoothScrolling = g.smoothScrolling;
        ClientEventHandler.sTextFieldUndo = g.textFieldUndo;
        ClientEventHandler.sGuiScaleSlider = g.guiScaleSlider;
        ClientEventHandler.sEmojiShortcodes = g.emojiShortcodes;

        final Text x = TEXT;
        TextLayoutEngine.sEnabled = x.enable;
        TextLayoutEngine.sFirstFontFamily = x.firstFontFamily;
        TextLayoutEngine.sFallbackFontFamilyList = x.fallbackFontFamilyList.clone();
        TextLayoutEngine.sFontRegistrationList = x.fontRegistrationList.clone();
        TextLayoutEngine.sEmoji = x.colorEmoji;
        TextLayoutEngine.sBaseFontSize = (float) x.baseFontSize;
        TextLayoutEngine.sBaselineOffset = (float) x.baselineShift;
        TextLayoutEngine.sShadowOffset = (float) x.shadowOffset;
        TextLayoutEngine.sAntiAliasing = x.antiAliasing;
        TextLayoutEngine.sAutoHinting = x.autoHinting;
        TextLayoutEngine.sCacheLifespan = x.cacheLifespan;
        int fontBehavior = x.defaultFontBehavior != null
                ? x.defaultFontBehavior.value
                : VanillaBitmapFont.BEHAVIOR_IGNORE_ALL;
        TextLayoutEngine.sDefaultFontBehavior = fontBehavior;
        TextLayoutEngine.sDefaultFontRuleSet = x.defaultFontRuleSet != null ? x.defaultFontRuleSet.clone() : new String[0];
        TextLayoutEngine.sBitmapOffset = (float) x.bitmapOffset;
        TextLayoutEngine.sAllowShadow = x.allowShadow;
        TextLayoutEngine.sComputeDeviceFontSize = x.computeDeviceFontSize;
        TextLayoutEngine.INSTANCE.updateBitmapRuleSet(TextLayoutEngine.sDefaultFontRuleSet);
        // only reload fonts when text config changed
        String signature = x.enable + "|" + x.firstFontFamily + "|" + String.join(",", x.fallbackFontFamilyList) +
                "|" + String.join(",", x.fontRegistrationList) + "|" + x.colorEmoji + "|" + x.baseFontSize +
                "|" + x.baselineShift + "|" + x.shadowOffset + "|" + x.antiAliasing + "|" + x.autoHinting +
                "|" + fontBehavior + "|" + String.join(",", TextLayoutEngine.sDefaultFontRuleSet) + "|" + x.bitmapOffset;
        if (!signature.equals(sLastTextSignature)) {
            sLastTextSignature = signature;
            TextLayoutEngine.INSTANCE.markDirty();
        }
        // fonts used by the Modern UI framework (Cleanroom)
        String fonts = x.firstFontFamily + "|" + String.join(",", x.fallbackFontFamilyList) +
                "|" + String.join(",", x.fontRegistrationList) + "|" + x.colorEmoji;
        if (!fonts.equals(sLastFontSignature)) {
            boolean initial = sLastFontSignature == null;
            sLastFontSignature = fonts;
            Runnable listener = ModernUI.sOnFontsChanged;
            if (!initial && listener != null) {
                listener.run();
            }
        }
        Runnable onApplied = ModernUI.sOnConfigApplied;
        if (onApplied != null) {
            onApplied.run();
        }
    }

    /**
     * Parses one to four colors, the remaining corners repeat the last valid value.
     */
    static void parseColors(String[] values, int fallback, int[] dst) {
        int color = fallback;
        int n = 0;
        if (values != null) {
            for (String value : values) {
                if (n == dst.length) {
                    break;
                }
                try {
                    color = parseColor(value);
                    dst[n++] = color;
                } catch (RuntimeException e) {
                    ModernUI.LOGGER.warn(ModernUI.MARKER, "Wrong color format: {}", value);
                }
            }
        }
        for (; n < dst.length; n++) {
            dst[n] = color;
        }
    }

    /**
     * Parses {@code #RRGGBB}, {@code #AARRGGBB} or {@code 0xAARRGGBB}.
     */
    public static int parseColor(String s) {
        s = s.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x")) {
            s = s.substring(2);
        }
        if (s.isEmpty() || s.length() > 8) {
            throw new NumberFormatException(s);
        }
        int color = (int) Long.parseLong(s, 16);
        if (s.length() <= 6) {
            color |= 0xFF000000;
        }
        return color;
    }
}
