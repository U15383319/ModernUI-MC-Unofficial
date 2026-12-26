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
import net.minecraftforge.common.config.Configuration;

import javax.annotation.Nullable;
import java.io.File;
import java.util.Locale;

/**
 * Modern UI client config for Minecraft 1.7.10, stored at {@code config/ModernUI/client.cfg}.
 */
public final class ModernUIConfig {

    public static final String CAT_SCREEN = "screen";
    public static final String CAT_TOOLTIP = "tooltip";
    public static final String CAT_GENERAL = "general";
    public static final String CAT_TEXT = "text";

    public static final Screen SCREEN = new Screen();
    public static final Tooltip TOOLTIP = new Tooltip();
    public static final General GENERAL = new General();
    public static final Text TEXT = new Text();

    private static Configuration sConfig;
    private static String sLastTextSignature;
    private static String sLastFontSignature;

    private ModernUIConfig() {
    }

    public static final class Screen {
        public int animationDuration = 200;
        public String[] backgroundColor = {"#99000000"};
        public boolean blurEffect = true;
        public boolean blurWithBackground = true;
        public int blurRadius = 7;
        public String[] blurBlacklist = {"net.minecraft.client.gui.GuiChat"};
        public WindowModeHandler.WindowMode windowMode = WindowModeHandler.WindowMode.NORMAL;
        public boolean useNewGuiScale = true;
        public boolean inventoryPause = false;
        public int framerateInactive = 30;
        public int framerateMinimized = 0;
        public double masterVolumeInactive = 0.5;
        public double masterVolumeMinimized = 0.25;
    }

    public static final class Tooltip {
        public boolean enable = true;
        public boolean roundedShape = true;
        public boolean centerTitle = true;
        public boolean titleBreak = true;
        public boolean exactPositioning = true;
        public String[] colorFill = {"#D4000000"};
        public String[] colorStroke = {"#F0AADCF0", "#F0FFC3F7", "#F0BFF2B2", "#F0D27F3D"};
        public int borderCycleTime = 1000;
        public double borderWidth = 4 / 3.0;
        public double cornerRadius = 3;
        public double shadowRadius = 10;
        public double shadowOpacity = 0.35;
        public boolean adaptiveColors = true;
        public int arrowScrollFactor = 60;
        public boolean appleSkinIntegration = true;
    }

    public static final class General {
        public boolean ding = true;
        public String dingSound = "";
        public double dingVolume = 0.25;
        public boolean zoom = true;
        public boolean smoothScrolling = true;
        public boolean textFieldUndo = true;
        public boolean guiScaleSlider = true;
        public boolean emojiShortcodes = true;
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
        public boolean enable = true;
        public String firstFontFamily = "Inter Frozen Medium";
        public String[] fallbackFontFamilyList = {
                "Source Han Sans CN Medium", "Noto Sans", "Segoe UI Variable", "Segoe UI",
                "San Francisco", "Open Sans", "Microsoft YaHei UI", "SimHei", "STHeiti",
                "Segoe UI Symbol", "mui-i18n-compat"};
        public String[] fontRegistrationList = {};
        public boolean colorEmoji = true;
        public double baseFontSize = 8;
        public double baselineShift = 7;
        public double shadowOffset = 0.8;
        public boolean antiAliasing = true;
        public boolean autoHinting = true;
        public int cacheLifespan = 6;
        public DefaultFontBehavior defaultFontBehavior = DefaultFontBehavior.IGNORE_ALL;
        public String[] defaultFontRuleSet = {};
        public double bitmapOffset = 0.5;
        public boolean allowShadow = true;
        public boolean computeDeviceFontSize = true;
    }

    @Nullable
    public static Configuration getConfiguration() {
        return sConfig;
    }

    public static void init(File configDir) {
        File dir = new File(configDir, ModernUI.NAME_CPT);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File file = new File(dir, "client.cfg");
        sConfig = new Configuration(file, true);
        sConfig.load();
        readFromConfiguration();
        if (sConfig.hasChanged()) {
            sConfig.save();
        }
        apply();
    }

    public static void reloadFromConfiguration() {
        if (sConfig == null) {
            return;
        }
        readFromConfiguration();
        if (sConfig.hasChanged()) {
            sConfig.save();
        }
        apply();
    }

    public static void save() {
        if (sConfig == null) {
            return;
        }
        writeToConfiguration();
        sConfig.save();
    }

    private static void readFromConfiguration() {
        Configuration cfg = sConfig;
        if (cfg == null) {
            return;
        }
        cfg.setCategoryComment(CAT_SCREEN, "Screen Config");
        cfg.setCategoryLanguageKey(CAT_SCREEN, "modernui.config.screen");
        SCREEN.animationDuration = cfg.getInt("animationDuration", CAT_SCREEN, 200, 0, 800,
                "The duration of GUI background color and blur radius animation in milliseconds. (0 = OFF)",
                "modernui.config.screen.animationDuration");
        SCREEN.backgroundColor = cfg.getStringList("backgroundColor", CAT_SCREEN, new String[]{"#99000000"},
                "The GUI background color in #RRGGBB or #AARRGGBB format (1-4 corners).",
                null, "modernui.config.screen.backgroundColor");
        SCREEN.blurEffect = cfg.getBoolean("blurEffect", CAT_SCREEN, true,
                "Add blur effect to GUI background when opened.",
                "modernui.config.screen.blurEffect");
        SCREEN.blurWithBackground = cfg.getBoolean("blurWithBackground", CAT_SCREEN, true,
                "Blur effect only applies for GUI screens with a background.",
                "modernui.config.screen.blurWithBackground");
        SCREEN.blurRadius = cfg.getInt("blurRadius", CAT_SCREEN, 7, 2, 18,
                "The strength for two-pass gaussian convolution blur effect.",
                "modernui.config.screen.blurRadius");
        SCREEN.blurBlacklist = cfg.getStringList("blurBlacklist", CAT_SCREEN,
                new String[]{"net.minecraft.client.gui.GuiChat"},
                "A list of GUI screen superclasses that won't activate blur effect when opened.",
                null, "modernui.config.screen.blurBlacklist");
        String[] windowModes = enumNames(WindowModeHandler.WindowMode.values());
        String wm = cfg.getString("windowMode", CAT_SCREEN, WindowModeHandler.WindowMode.NORMAL.name(),
                "Control the window mode, normal mode does nothing.",
                windowModes, "modernui.config.screen.windowMode");
        SCREEN.windowMode = parseEnum(WindowModeHandler.WindowMode.class, wm, WindowModeHandler.WindowMode.NORMAL);
        SCREEN.useNewGuiScale = cfg.getBoolean("useNewGuiScale", CAT_SCREEN, true,
                "Use Modern UI's responsive Auto GUI scale calculation.",
                "modernui.config.screen.useNewGuiScale");
        SCREEN.inventoryPause = cfg.getBoolean("inventoryPause", CAT_SCREEN, false,
                "(Beta) Pause the game when inventory opened in singleplayer.",
                "modernui.config.screen.inventoryPause");
        SCREEN.framerateInactive = cfg.getInt("framerateInactive", CAT_SCREEN, 30, 0, 255,
                "Framerate limit on window inactive (out of focus or minimized), 0 = no change.",
                "modernui.config.screen.framerateInactive");
        SCREEN.framerateMinimized = cfg.getInt("framerateMinimized", CAT_SCREEN, 0, 0, 255,
                "Framerate limit on window minimized, 0 = same as framerate inactive.",
                "modernui.config.screen.framerateMinimized");
        SCREEN.masterVolumeInactive = cfg.getFloat("masterVolumeInactive", CAT_SCREEN, 0.5f, 0.0f, 1.0f,
                "Master volume multiplier on window inactive, 1 = no change.",
                "modernui.config.screen.masterVolumeInactive");
        SCREEN.masterVolumeMinimized = cfg.getFloat("masterVolumeMinimized", CAT_SCREEN, 0.25f, 0.0f, 1.0f,
                "Master volume multiplier on window minimized.",
                "modernui.config.screen.masterVolumeMinimized");

        cfg.setCategoryComment(CAT_TOOLTIP, "Tooltip Config");
        cfg.setCategoryLanguageKey(CAT_TOOLTIP, "modernui.config.tooltip");
        TOOLTIP.enable = cfg.getBoolean("enable", CAT_TOOLTIP, true,
                "Whether to enable Modern UI tooltip style, or back to vanilla style.",
                "modernui.config.tooltip.enable");
        TOOLTIP.roundedShape = cfg.getBoolean("roundedShape", CAT_TOOLTIP, true,
                "Whether to use rounded tooltip shapes, or vanilla rectangle style.",
                "modernui.config.tooltip.roundedShape");
        TOOLTIP.centerTitle = cfg.getBoolean("centerTitle", CAT_TOOLTIP, true,
                "True to center the tooltip title if rendering an item's tooltip.",
                "modernui.config.tooltip.centerTitle");
        TOOLTIP.titleBreak = cfg.getBoolean("titleBreak", CAT_TOOLTIP, true,
                "True to add a title break below the tooltip title line.",
                "modernui.config.tooltip.titleBreak");
        TOOLTIP.exactPositioning = cfg.getBoolean("exactPositioning", CAT_TOOLTIP, true,
                "True to exactly position tooltip to pixel grid, smoother movement.",
                "modernui.config.tooltip.exactPositioning");
        TOOLTIP.colorFill = cfg.getStringList("colorFill", CAT_TOOLTIP, new String[]{"#D4000000"},
                "The tooltip FILL color in #RRGGBB or #AARRGGBB format (1-4 corners).",
                null, "modernui.config.tooltip.colorFill");
        TOOLTIP.colorStroke = cfg.getStringList("colorStroke", CAT_TOOLTIP,
                new String[]{"#F0AADCF0", "#F0FFC3F7", "#F0BFF2B2", "#F0D27F3D"},
                "The tooltip STROKE color in #RRGGBB or #AARRGGBB format (1-4 corners).",
                null, "modernui.config.tooltip.colorStroke");
        TOOLTIP.borderCycleTime = cfg.getInt("borderCycleTime", CAT_TOOLTIP, 1000, 0, 5000,
                "The cycle time of tooltip border color in milliseconds. (0 = OFF)",
                "modernui.config.tooltip.borderCycleTime");
        TOOLTIP.borderWidth = cfg.getFloat("borderWidth", CAT_TOOLTIP, (float) (4 / 3.0), 0.5f, 2.5f,
                "The width of tooltip border, if rounded, in GUI scaled pixels.",
                "modernui.config.tooltip.borderWidth");
        TOOLTIP.cornerRadius = cfg.getFloat("cornerRadius", CAT_TOOLTIP, 3.0f, 0.0f, 8.0f,
                "The corner radius of tooltip border, if rounded, in GUI scaled pixels.",
                "modernui.config.tooltip.cornerRadius");
        TOOLTIP.shadowRadius = cfg.getFloat("shadowRadius", CAT_TOOLTIP, 10.0f, 0.0f, 32.0f,
                "The shadow radius of tooltip, if rounded, in GUI scaled pixels.",
                "modernui.config.tooltip.shadowRadius");
        TOOLTIP.shadowOpacity = cfg.getFloat("shadowOpacity", CAT_TOOLTIP, 0.35f, 0.0f, 1.0f,
                "The shadow opacity of tooltip, if rounded.",
                "modernui.config.tooltip.shadowOpacity");
        TOOLTIP.adaptiveColors = cfg.getBoolean("adaptiveColors", CAT_TOOLTIP, true,
                "When true, tooltip border colors adapt to item's name and rarity.",
                "modernui.config.tooltip.adaptiveColors");
        TOOLTIP.arrowScrollFactor = cfg.getInt("arrowScrollFactor", CAT_TOOLTIP, 60, 0, 180,
                "Amount to scroll a tall tooltip when pressing Up/Down arrow keys. (0 = OFF)",
                "modernui.config.tooltip.arrowScrollFactor");
        TOOLTIP.appleSkinIntegration = cfg.getBoolean("appleSkinIntegration", CAT_TOOLTIP, true,
                "Render AppleCore/AppleSkin food hunger and saturation icons inside Modern UI tooltips.",
                "modernui.config.tooltip.appleSkinIntegration");

        cfg.setCategoryComment(CAT_GENERAL, "General Config");
        cfg.setCategoryLanguageKey(CAT_GENERAL, "modernui.config.general");
        GENERAL.ding = cfg.getBoolean("ding", CAT_GENERAL, true,
                "Play a sound effect when the game finishes loading.",
                "modernui.config.general.ding");
        GENERAL.dingSound = cfg.getString("dingSound", CAT_GENERAL, "",
                "Custom sound name to play when loaded (empty = random.orb).",
                "modernui.config.general.dingSound");
        GENERAL.dingVolume = cfg.getFloat("dingVolume", CAT_GENERAL, 0.25f, 0.0f, 1.0f,
                "Volume of the ding sound effect when the game finishes loading.",
                "modernui.config.general.dingVolume");
        GENERAL.zoom = cfg.getBoolean("zoom", CAT_GENERAL, true,
                "Press 'C' key (by default) to zoom 4x, auto-disabled when OptiFine/Angelica zoom is active.",
                "modernui.config.general.zoom");
        GENERAL.smoothScrolling = cfg.getBoolean("smoothScrolling", CAT_GENERAL, true,
                "Enable smooth scrolling in vanilla selection lists and Forge scrolling lists.",
                "modernui.config.general.smoothScrolling");
        GENERAL.textFieldUndo = cfg.getBoolean("textFieldUndo", CAT_GENERAL, true,
                "Enable undo (Ctrl+Z) and redo (Ctrl+Y, Ctrl+Shift+Z) in all text fields.",
                "modernui.config.general.textFieldUndo");
        GENERAL.guiScaleSlider = cfg.getBoolean("guiScaleSlider", CAT_GENERAL, true,
                "Change the GUI scale option in video settings to a slider.",
                "modernui.config.general.guiScaleSlider");
        GENERAL.emojiShortcodes = cfg.getBoolean("emojiShortcodes", CAT_GENERAL, true,
                "Allow Slack or Discord shortcodes (e.g. :smile:) to be replaced by emoji while typing in chat.",
                "modernui.config.general.emojiShortcodes");
        GENERAL.nativeSettings = cfg.getBoolean("nativeSettings", CAT_GENERAL, false,
                "Use the lightweight built-in Classic Settings Center instead of the Material 3 framework UI.",
                "modernui.config.general.nativeSettings");

        cfg.setCategoryComment(CAT_TEXT, "Text Engine Config");
        cfg.setCategoryLanguageKey(CAT_TEXT, "modernui.config.text");
        TEXT.enable = cfg.getBoolean("enable", CAT_TEXT, true,
                "Enable Modern UI text engine, replacing Minecraft's bitmap font with TrueType fonts.",
                "modernui.config.text.enable");
        TEXT.firstFontFamily = cfg.getString("firstFontFamily", CAT_TEXT, "Inter Frozen Medium",
                "The first font family to use.",
                "modernui.config.text.firstFontFamily");
        TEXT.fallbackFontFamilyList = cfg.getStringList("fallbackFontFamilyList", CAT_TEXT,
                new String[]{
                        "Source Han Sans CN Medium", "Noto Sans", "Segoe UI Variable", "Segoe UI",
                        "San Francisco", "Open Sans", "Microsoft YaHei UI", "SimHei", "STHeiti",
                        "Segoe UI Symbol", "mui-i18n-compat"},
                "Ordered fallback font families.",
                null, "modernui.config.text.fallbackFontFamilyList");
        TEXT.fontRegistrationList = cfg.getStringList("fontRegistrationList", CAT_TEXT, new String[0],
                "Additional font files or directories to register.",
                null, "modernui.config.text.fontRegistrationList");
        TEXT.colorEmoji = cfg.getBoolean("colorEmoji", CAT_TEXT, true,
                "Render emoji sequences with Google Noto Color Emoji images.",
                "modernui.config.text.colorEmoji");
        TEXT.baseFontSize = cfg.getFloat("baseFontSize", CAT_TEXT, 8.0f, 6.5f, 9.5f,
                "Control base font size, in GUI scaled pixels.",
                "modernui.config.text.baseFontSize");
        TEXT.baselineShift = cfg.getFloat("baselineShift", CAT_TEXT, 7.0f, 4.0f, 10.0f,
                "Control vertical baseline for vanilla text layout, in GUI scaled pixels.",
                "modernui.config.text.baselineShift");
        TEXT.shadowOffset = cfg.getFloat("shadowOffset", CAT_TEXT, 0.8f, 0.2f, 2.0f,
                "Control the text shadow offset for vanilla text rendering, in GUI scaled pixels.",
                "modernui.config.text.shadowOffset");
        TEXT.antiAliasing = cfg.getBoolean("antiAliasing", CAT_TEXT, true,
                "Enable anti-aliasing for text.",
                "modernui.config.text.antiAliasing");
        TEXT.autoHinting = cfg.getBoolean("autoHinting", CAT_TEXT, true,
                "Align glyph advances to the pixel grid (font hinting).",
                "modernui.config.text.autoHinting");
        TEXT.cacheLifespan = cfg.getInt("cacheLifespan", CAT_TEXT, 6, 2, 15,
                "Set the recycle time of layout cache in seconds.",
                "modernui.config.text.cacheLifespan");
        String[] behaviors = enumNames(DefaultFontBehavior.values());
        String dfb = cfg.getString("defaultFontBehavior", CAT_TEXT, DefaultFontBehavior.IGNORE_ALL.name(),
                "Controls whether Minecraft resource-pack bitmap fonts are kept.",
                behaviors, "modernui.config.text.defaultFontBehavior");
        TEXT.defaultFontBehavior = parseEnum(DefaultFontBehavior.class, dfb, DefaultFontBehavior.IGNORE_ALL);
        TEXT.defaultFontRuleSet = cfg.getStringList("defaultFontRuleSet", CAT_TEXT, new String[0],
                "Regex rules used when defaultFontBehavior is ONLY_INCLUDE.",
                null, "modernui.config.text.defaultFontRuleSet");
        TEXT.bitmapOffset = cfg.getFloat("bitmapOffset", CAT_TEXT, 0.5f, -2.0f, 2.0f,
                "Horizontal offset in GUI pixels for resource-pack bitmap glyphs.",
                "modernui.config.text.bitmapOffset");
        TEXT.allowShadow = cfg.getBoolean("allowShadow", CAT_TEXT, true,
                "Allow text renderer to drop shadow; disable to improve performance.",
                "modernui.config.text.allowShadow");
        TEXT.computeDeviceFontSize = cfg.getBoolean("computeDeviceFontSize", CAT_TEXT, true,
                "Rasterize uniformly scaled 2D GUI text at its exact device pixel size.",
                "modernui.config.text.computeDeviceFontSize");
    }

    private static void writeToConfiguration() {
        Configuration cfg = sConfig;
        if (cfg == null) {
            return;
        }
        cfg.get(CAT_SCREEN, "animationDuration", 200).set(SCREEN.animationDuration);
        cfg.get(CAT_SCREEN, "backgroundColor", new String[]{"#99000000"}).set(SCREEN.backgroundColor);
        cfg.get(CAT_SCREEN, "blurEffect", true).set(SCREEN.blurEffect);
        cfg.get(CAT_SCREEN, "blurWithBackground", true).set(SCREEN.blurWithBackground);
        cfg.get(CAT_SCREEN, "blurRadius", 7).set(SCREEN.blurRadius);
        cfg.get(CAT_SCREEN, "blurBlacklist", new String[]{"net.minecraft.client.gui.GuiChat"}).set(SCREEN.blurBlacklist);
        cfg.get(CAT_SCREEN, "windowMode", WindowModeHandler.WindowMode.NORMAL.name())
                .set(SCREEN.windowMode != null ? SCREEN.windowMode.name() : WindowModeHandler.WindowMode.NORMAL.name());
        cfg.get(CAT_SCREEN, "useNewGuiScale", true).set(SCREEN.useNewGuiScale);
        cfg.get(CAT_SCREEN, "inventoryPause", false).set(SCREEN.inventoryPause);
        cfg.get(CAT_SCREEN, "framerateInactive", 30).set(SCREEN.framerateInactive);
        cfg.get(CAT_SCREEN, "framerateMinimized", 0).set(SCREEN.framerateMinimized);
        cfg.get(CAT_SCREEN, "masterVolumeInactive", 0.5).set(SCREEN.masterVolumeInactive);
        cfg.get(CAT_SCREEN, "masterVolumeMinimized", 0.25).set(SCREEN.masterVolumeMinimized);

        cfg.get(CAT_TOOLTIP, "enable", true).set(TOOLTIP.enable);
        cfg.get(CAT_TOOLTIP, "roundedShape", true).set(TOOLTIP.roundedShape);
        cfg.get(CAT_TOOLTIP, "centerTitle", true).set(TOOLTIP.centerTitle);
        cfg.get(CAT_TOOLTIP, "titleBreak", true).set(TOOLTIP.titleBreak);
        cfg.get(CAT_TOOLTIP, "exactPositioning", true).set(TOOLTIP.exactPositioning);
        cfg.get(CAT_TOOLTIP, "colorFill", new String[]{"#D4000000"}).set(TOOLTIP.colorFill);
        cfg.get(CAT_TOOLTIP, "colorStroke", new String[]{"#F0AADCF0", "#F0FFC3F7", "#F0BFF2B2", "#F0D27F3D"})
                .set(TOOLTIP.colorStroke);
        cfg.get(CAT_TOOLTIP, "borderCycleTime", 1000).set(TOOLTIP.borderCycleTime);
        cfg.get(CAT_TOOLTIP, "borderWidth", 4 / 3.0).set(TOOLTIP.borderWidth);
        cfg.get(CAT_TOOLTIP, "cornerRadius", 3.0).set(TOOLTIP.cornerRadius);
        cfg.get(CAT_TOOLTIP, "shadowRadius", 10.0).set(TOOLTIP.shadowRadius);
        cfg.get(CAT_TOOLTIP, "shadowOpacity", 0.35).set(TOOLTIP.shadowOpacity);
        cfg.get(CAT_TOOLTIP, "adaptiveColors", true).set(TOOLTIP.adaptiveColors);
        cfg.get(CAT_TOOLTIP, "arrowScrollFactor", 60).set(TOOLTIP.arrowScrollFactor);
        cfg.get(CAT_TOOLTIP, "appleSkinIntegration", true).set(TOOLTIP.appleSkinIntegration);

        cfg.get(CAT_GENERAL, "ding", true).set(GENERAL.ding);
        cfg.get(CAT_GENERAL, "dingSound", "").set(GENERAL.dingSound != null ? GENERAL.dingSound : "");
        cfg.get(CAT_GENERAL, "dingVolume", 0.25).set(GENERAL.dingVolume);
        cfg.get(CAT_GENERAL, "zoom", true).set(GENERAL.zoom);
        cfg.get(CAT_GENERAL, "smoothScrolling", true).set(GENERAL.smoothScrolling);
        cfg.get(CAT_GENERAL, "textFieldUndo", true).set(GENERAL.textFieldUndo);
        cfg.get(CAT_GENERAL, "guiScaleSlider", true).set(GENERAL.guiScaleSlider);
        cfg.get(CAT_GENERAL, "emojiShortcodes", true).set(GENERAL.emojiShortcodes);
        cfg.get(CAT_GENERAL, "nativeSettings", false).set(GENERAL.nativeSettings);

        cfg.get(CAT_TEXT, "enable", true).set(TEXT.enable);
        cfg.get(CAT_TEXT, "firstFontFamily", "Inter Frozen Medium").set(TEXT.firstFontFamily);
        cfg.get(CAT_TEXT, "fallbackFontFamilyList", new String[0]).set(TEXT.fallbackFontFamilyList);
        cfg.get(CAT_TEXT, "fontRegistrationList", new String[0]).set(TEXT.fontRegistrationList);
        cfg.get(CAT_TEXT, "colorEmoji", true).set(TEXT.colorEmoji);
        cfg.get(CAT_TEXT, "baseFontSize", 8.0).set(TEXT.baseFontSize);
        cfg.get(CAT_TEXT, "baselineShift", 7.0).set(TEXT.baselineShift);
        cfg.get(CAT_TEXT, "shadowOffset", 0.8).set(TEXT.shadowOffset);
        cfg.get(CAT_TEXT, "antiAliasing", true).set(TEXT.antiAliasing);
        cfg.get(CAT_TEXT, "autoHinting", true).set(TEXT.autoHinting);
        cfg.get(CAT_TEXT, "cacheLifespan", 6).set(TEXT.cacheLifespan);
        cfg.get(CAT_TEXT, "defaultFontBehavior", DefaultFontBehavior.IGNORE_ALL.name())
                .set(TEXT.defaultFontBehavior != null
                        ? TEXT.defaultFontBehavior.name() : DefaultFontBehavior.IGNORE_ALL.name());
        cfg.get(CAT_TEXT, "defaultFontRuleSet", new String[0]).set(TEXT.defaultFontRuleSet);
        cfg.get(CAT_TEXT, "bitmapOffset", 0.5).set(TEXT.bitmapOffset);
        cfg.get(CAT_TEXT, "allowShadow", true).set(TEXT.allowShadow);
        cfg.get(CAT_TEXT, "computeDeviceFontSize", true).set(TEXT.computeDeviceFontSize);
    }

    private static String[] enumNames(Enum<?>[] values) {
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].name();
        }
        return names;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> cls, String raw, E fallback) {
        if (raw != null) {
            try {
                return Enum.valueOf(cls, raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return fallback;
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
                ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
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

        String signature = x.enable + "|" + x.firstFontFamily + "|" + String.join(",", x.fallbackFontFamilyList) +
                "|" + String.join(",", x.fontRegistrationList) + "|" + x.colorEmoji + "|" + x.baseFontSize +
                "|" + x.baselineShift + "|" + x.shadowOffset + "|" + x.antiAliasing + "|" + x.autoHinting +
                "|" + fontBehavior + "|" + String.join(",", TextLayoutEngine.sDefaultFontRuleSet) + "|" + x.bitmapOffset;
        if (!signature.equals(sLastTextSignature)) {
            sLastTextSignature = signature;
            TextLayoutEngine.INSTANCE.markDirty();
        }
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
