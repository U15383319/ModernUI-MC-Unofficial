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

package icyllis.modernui.mc.lwjgl3ify;

import icyllis.modernui.R;
import icyllis.modernui.core.Core;
import icyllis.modernui.core.Handler;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.text.LineBreakConfig;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.text.ModernFontAtlas;
import icyllis.modernui.mc.text.ModernTextEngine;
import icyllis.modernui.mc.text.TextLayoutEngine;
import icyllis.modernui.mc.text.VanillaBitmapFont;
import icyllis.modernui.resources.ResourceId;
import icyllis.modernui.resources.Resources;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewConfiguration;
import net.minecraftforge.common.config.Configuration;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.File;
import java.util.Arrays;
import java.util.Locale;

/**
 * LWJGL3ify-only framework configuration (View system, Material 3 theme, SDF text engine, developer options),
 * stored at {@code config/ModernUI/framework.cfg}.
 */
public final class ModernUIFrameworkConfig {

    public static final String CAT_VIEW = "view";
    public static final String CAT_DEVELOPER = "developer";
    public static final String CAT_TEXT_ENGINE = "text_engine";

    public static final ViewConfig VIEW = new ViewConfig();
    public static final DeveloperConfig DEVELOPER = new DeveloperConfig();
    public static final TextEngineConfig TEXT = new TextEngineConfig();

    public static final ViewConfig DEFAULT_VIEW = new ViewConfig();
    public static final DeveloperConfig DEFAULT_DEVELOPER = new DeveloperConfig();
    public static final TextEngineConfig DEFAULT_TEXT = new TextEngineConfig();

    private static Configuration sConfig;
    private static volatile String[] sLastTheme;

    private ModernUIFrameworkConfig() {
    }

    public static final class ViewConfig {
        public String[] theme = {
                R.style.Theme_Material3_Dark.toString(),
                R.style.ThemeOverlay_Material3_Dark_Rust.toString()
        };
        public boolean forceRtl = false;
        public double fontScale = 1.0;
        public boolean linearMetrics = true;
        public int scrollbarSize = ViewConfiguration.SCROLL_BAR_SIZE;
        public int touchSlop = ViewConfiguration.TOUCH_SLOP;
        public int hoverSlop = ViewConfiguration.TOUCH_SLOP;
        public int minScrollbarTouchTarget = ViewConfiguration.MIN_SCROLLBAR_TOUCH_TARGET;
        public int minimumFlingVelocity = ViewConfiguration.MINIMUM_FLING_VELOCITY;
        public int maximumFlingVelocity = ViewConfiguration.MAXIMUM_FLING_VELOCITY;
        public double scrollFriction = ViewConfiguration.SCROLL_FRICTION;
        public int overscrollDistance = ViewConfiguration.OVERSCROLL_DISTANCE;
        public int overflingDistance = ViewConfiguration.OVERFLING_DISTANCE;
        public double verticalScrollFactor = ViewConfiguration.VERTICAL_SCROLL_FACTOR;
        public double horizontalScrollFactor = ViewConfiguration.HORIZONTAL_SCROLL_FACTOR;
        public int hoverTooltipShowTimeout = ViewConfiguration.HOVER_TOOLTIP_SHOW_TIMEOUT;
        public int hoverTooltipHideTimeout = ViewConfiguration.HOVER_TOOLTIP_HIDE_TIMEOUT;
        public boolean uiSounds = true;
    }

    public static final class DeveloperConfig {
        public boolean developerMode = false;
    }

    public enum TextDirectionOption {
        FIRST_STRONG(View.TEXT_DIRECTION_FIRST_STRONG),
        ANY_RTL(View.TEXT_DIRECTION_ANY_RTL),
        LTR(View.TEXT_DIRECTION_LTR),
        RTL(View.TEXT_DIRECTION_RTL),
        LOCALE(View.TEXT_DIRECTION_LOCALE),
        FIRST_STRONG_LTR(View.TEXT_DIRECTION_FIRST_STRONG_LTR),
        FIRST_STRONG_RTL(View.TEXT_DIRECTION_FIRST_STRONG_RTL);

        public final int value;

        TextDirectionOption(int value) {
            this.value = value;
        }
    }

    public enum LineBreakStyleOption {
        AUTO(LineBreakConfig.LINE_BREAK_STYLE_NONE),
        LOOSE(LineBreakConfig.LINE_BREAK_STYLE_LOOSE),
        NORMAL(LineBreakConfig.LINE_BREAK_STYLE_NORMAL),
        STRICT(LineBreakConfig.LINE_BREAK_STYLE_STRICT);

        public final int value;

        LineBreakStyleOption(int value) {
            this.value = value;
        }
    }

    public enum LineBreakWordStyleOption {
        AUTO(LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE),
        PHRASE(LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE);

        public final int value;

        LineBreakWordStyleOption(int value) {
            this.value = value;
        }
    }

    public static final class TextEngineConfig {
        public boolean allowSdfTextIn2D = true;
        public boolean useTextShadersInWorld = true;
        public int minPixelDensityForSdf = 4;
        public boolean fixedResolution = false;
        public boolean linearSamplingA8Atlas = false;
        public TextDirectionOption textDirection = TextDirectionOption.FIRST_STRONG;
        public LineBreakStyleOption lineBreakStyle = LineBreakStyleOption.AUTO;
        public LineBreakWordStyleOption lineBreakWordStyle = LineBreakWordStyleOption.AUTO;
        public double outlineOffset = 0.5;
    }

    @Nullable
    public static Configuration getConfiguration() {
        return sConfig;
    }

    public static void init(@Nonnull File configDir) {
        File dir = new File(configDir, ModernUI.NAME_CPT);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File file = new File(dir, "framework.cfg");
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
        cfg.setCategoryComment(CAT_VIEW, "Modern UI View & Theme Config");
        cfg.setCategoryLanguageKey(CAT_VIEW, "modernui.center.category.view");
        VIEW.theme = cfg.getStringList("theme", CAT_VIEW, DEFAULT_VIEW.theme,
                "Global theme and overlay resource IDs.",
                null, "modernui.center.system.theme");
        VIEW.forceRtl = cfg.getBoolean("forceRtl", CAT_VIEW, DEFAULT_VIEW.forceRtl,
                "Force layout direction to RTL, otherwise use the current Locale setting.",
                "modernui.center.system.forceRtlLayout");
        VIEW.fontScale = cfg.getFloat("fontScale", CAT_VIEW, (float) DEFAULT_VIEW.fontScale, 0.5f, 2.0f,
                "The global font scale used with sp units.",
                "modernui.center.system.globalFontScale");
        VIEW.linearMetrics = cfg.getBoolean("linearMetrics", CAT_VIEW, DEFAULT_VIEW.linearMetrics,
                "When enabled, framework text layout uses fractional metrics with no font hinting.",
                "modernui.center.font.linearMetrics");
        VIEW.scrollbarSize = cfg.getInt("scrollbarSize", CAT_VIEW, DEFAULT_VIEW.scrollbarSize, 0, 1024,
                "Default scrollbar size in dips.",
                "modernui.center.view.scrollbarSize");
        VIEW.touchSlop = cfg.getInt("touchSlop", CAT_VIEW, DEFAULT_VIEW.touchSlop, 0, 1024,
                "Distance a touch can wander before scrolling starts, in dips.",
                "modernui.center.view.touchSlop");
        VIEW.hoverSlop = cfg.getInt("hoverSlop", CAT_VIEW, DEFAULT_VIEW.hoverSlop, 0, 1024,
                "Distance a hover can wander while still considered stationary, in dips.",
                "modernui.center.view.hoverSlop");
        VIEW.minScrollbarTouchTarget = cfg.getInt("minScrollbarTouchTarget", CAT_VIEW,
                DEFAULT_VIEW.minScrollbarTouchTarget, 0, 1024,
                "Minimum size of the touch target for a scrollbar in dips.",
                "modernui.center.view.minScrollbarTouchTarget");
        VIEW.minimumFlingVelocity = cfg.getInt("minimumFlingVelocity", CAT_VIEW,
                DEFAULT_VIEW.minimumFlingVelocity, 0, 32767,
                "Minimum velocity to initiate a fling in dips per second.",
                "modernui.center.view.minimumFlingVelocity");
        VIEW.maximumFlingVelocity = cfg.getInt("maximumFlingVelocity", CAT_VIEW,
                DEFAULT_VIEW.maximumFlingVelocity, 0, 32767,
                "Maximum velocity to initiate a fling in dips per second.",
                "modernui.center.view.maximumFlingVelocity");
        VIEW.scrollFriction = cfg.getFloat("scrollFriction", CAT_VIEW,
                (float) DEFAULT_VIEW.scrollFriction, 0.001f, 7.389f,
                "The coefficient of friction applied to flings/scrolls.",
                "modernui.center.view.scrollFriction");
        VIEW.overscrollDistance = cfg.getInt("overscrollDistance", CAT_VIEW,
                DEFAULT_VIEW.overscrollDistance, 0, 1024,
                "Max distance in dips to overscroll for edge effects.",
                "modernui.center.view.overscrollDistance");
        VIEW.overflingDistance = cfg.getInt("overflingDistance", CAT_VIEW,
                DEFAULT_VIEW.overflingDistance, 0, 1024,
                "Max distance in dips to overfling for edge effects.",
                "modernui.center.view.overflingDistance");
        VIEW.verticalScrollFactor = cfg.getFloat("verticalScrollFactor", CAT_VIEW,
                (float) DEFAULT_VIEW.verticalScrollFactor, 0.0f, 1024.0f,
                "Amount to scroll in response to a vertical scroll event, in dips per axis value.",
                "modernui.center.view.verticalScrollFactor");
        VIEW.horizontalScrollFactor = cfg.getFloat("horizontalScrollFactor", CAT_VIEW,
                (float) DEFAULT_VIEW.horizontalScrollFactor, 0.0f, 1024.0f,
                "Amount to scroll in response to a horizontal scroll event, in dips per axis value.",
                "modernui.center.view.horizontalScrollFactor");
        VIEW.hoverTooltipShowTimeout = cfg.getInt("hoverTooltipShowTimeout", CAT_VIEW,
                DEFAULT_VIEW.hoverTooltipShowTimeout, 0, 1200,
                "Duration in milliseconds before a hover event causes a tooltip to be shown.",
                "modernui.center.view.hoverTooltipShowTimeout");
        VIEW.hoverTooltipHideTimeout = cfg.getInt("hoverTooltipHideTimeout", CAT_VIEW,
                DEFAULT_VIEW.hoverTooltipHideTimeout, 3000, 120000,
                "Duration in milliseconds before mouse inactivity causes a tooltip to be hidden.",
                "modernui.center.view.hoverTooltipHideTimeout");
        VIEW.uiSounds = cfg.getBoolean("uiSounds", CAT_VIEW, DEFAULT_VIEW.uiSounds,
                "Play UI click sound effects for Modern UI framework controls.",
                "modernui.center.view.uiSounds");

        cfg.setCategoryComment(CAT_DEVELOPER, "Developer Options");
        cfg.setCategoryLanguageKey(CAT_DEVELOPER, "modernui.center.system.developerMode");
        DEVELOPER.developerMode = cfg.getBoolean("developerMode", CAT_DEVELOPER, DEFAULT_DEVELOPER.developerMode,
                "Enable developer mode (debug shortcuts Ctrl+Shift+Y/P/N/F/O/T/G/M and extra options).",
                "modernui.center.system.developerMode");

        cfg.setCategoryComment(CAT_TEXT_ENGINE,
                "LWJGL3ify Modern Text Engine (SDF, BitmapFont, ICU4J Bidi & LineBreak)");
        cfg.setCategoryLanguageKey(CAT_TEXT_ENGINE, "modernui.center.category.text");
        TEXT.allowSdfTextIn2D = cfg.getBoolean("allowSdfTextIn2D", CAT_TEXT_ENGINE, DEFAULT_TEXT.allowSdfTextIn2D,
                "Allow using SDF text shaders for scaled or rotated 2D text.",
                "modernui.center.text.allowSdfTextIn2D");
        TEXT.useTextShadersInWorld = cfg.getBoolean("useTextShadersInWorld", CAT_TEXT_ENGINE,
                DEFAULT_TEXT.useTextShadersInWorld,
                "Use SDF text shaders in 3D world rendering (signs, nameplates, floating text).",
                "modernui.center.text.useTextShadersInWorld");
        TEXT.minPixelDensityForSdf = cfg.getInt("minPixelDensityForSdf", CAT_TEXT_ENGINE,
                DEFAULT_TEXT.minPixelDensityForSdf, 2, 8,
                "Minimum pixel density (GUI scale) used when rasterizing glyphs for SDF shaders.",
                "modernui.center.text.minPixelDensityForSdf");
        TEXT.fixedResolution = cfg.getBoolean("fixedResolution", CAT_TEXT_ENGINE, DEFAULT_TEXT.fixedResolution,
                "Fix text engine resolution level to 2x regardless of GUI scale.",
                "modernui.center.text.fixedResolution");
        TEXT.linearSamplingA8Atlas = cfg.getBoolean("linearSamplingA8Atlas", CAT_TEXT_ENGINE,
                DEFAULT_TEXT.linearSamplingA8Atlas,
                "Enable bilinear filtering on the A8 direct-mask glyph atlas.",
                "modernui.center.text.linearSampling");
        String td = cfg.getString("textDirection", CAT_TEXT_ENGINE, DEFAULT_TEXT.textDirection.name(),
                "Base bidirectional text direction heuristic.",
                enumNames(TextDirectionOption.values()), "modernui.center.text.textDirection");
        TEXT.textDirection = parseEnum(TextDirectionOption.class, td, DEFAULT_TEXT.textDirection);
        String lb = cfg.getString("lineBreakStyle", CAT_TEXT_ENGINE, DEFAULT_TEXT.lineBreakStyle.name(),
                "Unicode line break strictness (CSS line-break).",
                enumNames(LineBreakStyleOption.values()), "modernui.center.text.lineBreakStyle");
        TEXT.lineBreakStyle = parseEnum(LineBreakStyleOption.class, lb, DEFAULT_TEXT.lineBreakStyle);
        String lw = cfg.getString("lineBreakWordStyle", CAT_TEXT_ENGINE, DEFAULT_TEXT.lineBreakWordStyle.name(),
                "Unicode line break word style (phrase breaking for Japanese/Korean).",
                enumNames(LineBreakWordStyleOption.values()), "modernui.center.text.lineBreakWordStyle");
        TEXT.lineBreakWordStyle = parseEnum(LineBreakWordStyleOption.class, lw, DEFAULT_TEXT.lineBreakWordStyle);
        TEXT.outlineOffset = cfg.getFloat("outlineOffset", CAT_TEXT_ENGINE,
                (float) DEFAULT_TEXT.outlineOffset, 0.2f, 2.0f,
                "Fallback outline offset in GUI pixels when SDF stroke shader is unavailable.",
                "modernui.center.text.outlineOffset");
    }

    private static void writeToConfiguration() {
        Configuration cfg = sConfig;
        if (cfg == null) {
            return;
        }
        cfg.get(CAT_VIEW, "theme", DEFAULT_VIEW.theme).set(VIEW.theme != null ? VIEW.theme : DEFAULT_VIEW.theme);
        cfg.get(CAT_VIEW, "forceRtl", DEFAULT_VIEW.forceRtl).set(VIEW.forceRtl);
        cfg.get(CAT_VIEW, "fontScale", DEFAULT_VIEW.fontScale).set(VIEW.fontScale);
        cfg.get(CAT_VIEW, "linearMetrics", DEFAULT_VIEW.linearMetrics).set(VIEW.linearMetrics);
        cfg.get(CAT_VIEW, "scrollbarSize", DEFAULT_VIEW.scrollbarSize).set(VIEW.scrollbarSize);
        cfg.get(CAT_VIEW, "touchSlop", DEFAULT_VIEW.touchSlop).set(VIEW.touchSlop);
        cfg.get(CAT_VIEW, "hoverSlop", DEFAULT_VIEW.hoverSlop).set(VIEW.hoverSlop);
        cfg.get(CAT_VIEW, "minScrollbarTouchTarget", DEFAULT_VIEW.minScrollbarTouchTarget)
                .set(VIEW.minScrollbarTouchTarget);
        cfg.get(CAT_VIEW, "minimumFlingVelocity", DEFAULT_VIEW.minimumFlingVelocity)
                .set(VIEW.minimumFlingVelocity);
        cfg.get(CAT_VIEW, "maximumFlingVelocity", DEFAULT_VIEW.maximumFlingVelocity)
                .set(VIEW.maximumFlingVelocity);
        cfg.get(CAT_VIEW, "scrollFriction", DEFAULT_VIEW.scrollFriction).set(VIEW.scrollFriction);
        cfg.get(CAT_VIEW, "overscrollDistance", DEFAULT_VIEW.overscrollDistance).set(VIEW.overscrollDistance);
        cfg.get(CAT_VIEW, "overflingDistance", DEFAULT_VIEW.overflingDistance).set(VIEW.overflingDistance);
        cfg.get(CAT_VIEW, "verticalScrollFactor", DEFAULT_VIEW.verticalScrollFactor).set(VIEW.verticalScrollFactor);
        cfg.get(CAT_VIEW, "horizontalScrollFactor", DEFAULT_VIEW.horizontalScrollFactor)
                .set(VIEW.horizontalScrollFactor);
        cfg.get(CAT_VIEW, "hoverTooltipShowTimeout", DEFAULT_VIEW.hoverTooltipShowTimeout)
                .set(VIEW.hoverTooltipShowTimeout);
        cfg.get(CAT_VIEW, "hoverTooltipHideTimeout", DEFAULT_VIEW.hoverTooltipHideTimeout)
                .set(VIEW.hoverTooltipHideTimeout);
        cfg.get(CAT_VIEW, "uiSounds", DEFAULT_VIEW.uiSounds).set(VIEW.uiSounds);

        cfg.get(CAT_DEVELOPER, "developerMode", DEFAULT_DEVELOPER.developerMode).set(DEVELOPER.developerMode);

        cfg.get(CAT_TEXT_ENGINE, "allowSdfTextIn2D", DEFAULT_TEXT.allowSdfTextIn2D).set(TEXT.allowSdfTextIn2D);
        cfg.get(CAT_TEXT_ENGINE, "useTextShadersInWorld", DEFAULT_TEXT.useTextShadersInWorld)
                .set(TEXT.useTextShadersInWorld);
        cfg.get(CAT_TEXT_ENGINE, "minPixelDensityForSdf", DEFAULT_TEXT.minPixelDensityForSdf)
                .set(TEXT.minPixelDensityForSdf);
        cfg.get(CAT_TEXT_ENGINE, "fixedResolution", DEFAULT_TEXT.fixedResolution).set(TEXT.fixedResolution);
        cfg.get(CAT_TEXT_ENGINE, "linearSamplingA8Atlas", DEFAULT_TEXT.linearSamplingA8Atlas)
                .set(TEXT.linearSamplingA8Atlas);
        cfg.get(CAT_TEXT_ENGINE, "textDirection", DEFAULT_TEXT.textDirection.name())
                .set(TEXT.textDirection != null ? TEXT.textDirection.name() : DEFAULT_TEXT.textDirection.name());
        cfg.get(CAT_TEXT_ENGINE, "lineBreakStyle", DEFAULT_TEXT.lineBreakStyle.name())
                .set(TEXT.lineBreakStyle != null ? TEXT.lineBreakStyle.name() : DEFAULT_TEXT.lineBreakStyle.name());
        cfg.get(CAT_TEXT_ENGINE, "lineBreakWordStyle", DEFAULT_TEXT.lineBreakWordStyle.name())
                .set(TEXT.lineBreakWordStyle != null
                        ? TEXT.lineBreakWordStyle.name() : DEFAULT_TEXT.lineBreakWordStyle.name());
        cfg.get(CAT_TEXT_ENGINE, "outlineOffset", DEFAULT_TEXT.outlineOffset).set(TEXT.outlineOffset);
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

    public static boolean isDeveloperMode() {
        return DEVELOPER.developerMode;
    }

    public static void apply() {
        applyTextConfig();
        final ViewConfig v = VIEW;
        Handler handler = Core.getUiHandlerAsync();
        if (handler == null) {
            return;
        }
        final String[] themeSnapshot = v.theme != null ? v.theme.clone() : DEFAULT_VIEW.theme.clone();
        final boolean forceRtl = v.forceRtl;
        final float fontScale = (float) Math.max(0.5, Math.min(2.0, v.fontScale));
        final boolean linearMetrics = v.linearMetrics;
        final int scrollbarSize = v.scrollbarSize;
        final int touchSlop = v.touchSlop;
        final int hoverSlop = v.hoverSlop;
        final int minScrollbarTouchTarget = v.minScrollbarTouchTarget;
        final int minimumFlingVelocity = v.minimumFlingVelocity;
        final int maximumFlingVelocity = v.maximumFlingVelocity;
        final float scrollFriction = (float) v.scrollFriction;
        final int overscrollDistance = v.overscrollDistance;
        final int overflingDistance = v.overflingDistance;
        final float verticalScrollFactor = (float) v.verticalScrollFactor;
        final float horizontalScrollFactor = (float) v.horizontalScrollFactor;
        final int hoverTooltipShowTimeout = v.hoverTooltipShowTimeout;
        final int hoverTooltipHideTimeout = v.hoverTooltipHideTimeout;

        handler.post(() -> {
            applyThemeOnUiThread(themeSnapshot, false);
            UIManager manager = UIManager.getInstanceOrNull();
            if (manager != null) {
                manager.updateLayoutDir(forceRtl);
                manager.setFontScale(fontScale);
            }
            var ctx = icyllis.modernui.ModernUI.getInstance();
            if (ctx != null) {
                Resources res = ctx.getResources();
                DisplayMetrics metrics = new DisplayMetrics();
                metrics.setTo(res.getDisplayMetrics());
                metrics.scaledDensity = fontScale * metrics.density;
                res.updateConfiguration(res.getConfiguration(), metrics);
            }
            boolean resetCache = false;
            if (ViewConfiguration.sScrollBarSize != scrollbarSize) {
                ViewConfiguration.sScrollBarSize = scrollbarSize;
                resetCache = true;
            }
            if (ViewConfiguration.sTouchSlop != touchSlop) {
                ViewConfiguration.sTouchSlop = touchSlop;
                resetCache = true;
            }
            if (ViewConfiguration.sHoverSlop != hoverSlop) {
                ViewConfiguration.sHoverSlop = hoverSlop;
                resetCache = true;
            }
            if (ViewConfiguration.sMinScrollbarTouchTarget != minScrollbarTouchTarget) {
                ViewConfiguration.sMinScrollbarTouchTarget = minScrollbarTouchTarget;
                resetCache = true;
            }
            if (ViewConfiguration.sMinimumFlingVelocity != minimumFlingVelocity) {
                ViewConfiguration.sMinimumFlingVelocity = minimumFlingVelocity;
                resetCache = true;
            }
            if (ViewConfiguration.sMaximumFlingVelocity != maximumFlingVelocity) {
                ViewConfiguration.sMaximumFlingVelocity = maximumFlingVelocity;
                resetCache = true;
            }
            ViewConfiguration.sScrollFriction = scrollFriction;
            if (ViewConfiguration.sOverscrollDistance != overscrollDistance) {
                ViewConfiguration.sOverscrollDistance = overscrollDistance;
                resetCache = true;
            }
            if (ViewConfiguration.sOverflingDistance != overflingDistance) {
                ViewConfiguration.sOverflingDistance = overflingDistance;
                resetCache = true;
            }
            if (ViewConfiguration.sHorizontalScrollFactor != horizontalScrollFactor) {
                ViewConfiguration.sHorizontalScrollFactor = horizontalScrollFactor;
                resetCache = true;
            }
            if (ViewConfiguration.sVerticalScrollFactor != verticalScrollFactor) {
                ViewConfiguration.sVerticalScrollFactor = verticalScrollFactor;
                resetCache = true;
            }
            ViewConfiguration.sHoverTooltipShowTimeout = hoverTooltipShowTimeout;
            ViewConfiguration.sHoverTooltipHideTimeout = hoverTooltipHideTimeout;
            if (resetCache) {
                ViewConfiguration.resetCache();
            }
            if (linearMetrics) {
                Paint.sDefaultFlags |= Paint.LINEAR_TEXT_FLAG;
            } else {
                Paint.sDefaultFlags &= ~Paint.LINEAR_TEXT_FLAG;
            }
        });
    }

    public static void applyTextConfig() {
        final TextEngineConfig t = TEXT;
        final ModernUIConfig.Text commonText = ModernUIConfig.TEXT;
        int newBehavior = commonText.defaultFontBehavior != null ? commonText.defaultFontBehavior.value
                : VanillaBitmapFont.BEHAVIOR_IGNORE_ALL;
        int newDir = t.textDirection != null ? t.textDirection.value : View.TEXT_DIRECTION_FIRST_STRONG;
        int newLb = t.lineBreakStyle != null ? t.lineBreakStyle.value : LineBreakConfig.LINE_BREAK_STYLE_NONE;
        int newLw = t.lineBreakWordStyle != null ? t.lineBreakWordStyle.value : LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE;
        boolean layoutChanged = ModernTextEngine.sDefaultFontBehavior != newBehavior
                || ModernTextEngine.sTextDirection != newDir
                || ModernTextEngine.sFixedResolution != t.fixedResolution
                || ModernTextEngine.sLineBreakStyle != newLb
                || ModernTextEngine.sLineBreakWordStyle != newLw;

        ModernTextEngine.sAllowShadow = commonText.allowShadow;
        ModernTextEngine.sComputeDeviceFontSize = commonText.computeDeviceFontSize;
        ModernTextEngine.sAllowSdfTextIn2D = t.allowSdfTextIn2D;
        ModernTextEngine.sUseTextShadersInWorld = t.useTextShadersInWorld;
        ModernTextEngine.sMinPixelDensityForSdf = Math.max(2, Math.min(8, t.minPixelDensityForSdf));
        ModernTextEngine.sFixedResolution = t.fixedResolution;
        ModernTextEngine.sDefaultFontBehavior = newBehavior;
        ModernTextEngine.sTextDirection = newDir;
        ModernTextEngine.sLineBreakStyle = newLb;
        ModernTextEngine.sLineBreakWordStyle = newLw;
        ModernTextEngine.sBitmapOffset = (float) commonText.bitmapOffset;
        ModernTextEngine.sOutlineOffset = (float) t.outlineOffset;
        ModernFontAtlas.sLinearSamplingA8Atlas = t.linearSamplingA8Atlas;
        ModernTextEngine.getInstance().updateBitmapRuleSet(TextLayoutEngine.sDefaultFontRuleSet);

        if (layoutChanged) {
            ModernTextEngine.getInstance().clearCacheOnly();
        }
    }

    public static void applyThemeOnUiThread(@Nonnull String[] newTheme, boolean force) {
        var ctx = icyllis.modernui.ModernUI.getInstance();
        if (ctx == null || newTheme.length == 0) {
            return;
        }
        if (!force && Arrays.equals(newTheme, sLastTheme)) {
            return;
        }
        sLastTheme = newTheme.clone();
        try {
            ctx.setTheme(ResourceId.parse(newTheme[0]));
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Invalid theme {}, restoring to default", newTheme[0], e);
            ctx.setTheme(R.style.Theme_Material3_Dark);
        }
        if (ctx.getTheme().getTheme().length == 0) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Cannot find theme {}, restoring to default", newTheme[0]);
            ctx.setTheme(R.style.Theme_Material3_Dark);
        }
        for (int i = 1; i < newTheme.length; i++) {
            try {
                boolean ok = ctx.getTheme().applyStyle(ResourceId.parse(newTheme[i]), true);
                if (!ok) {
                    ModernUI.LOGGER.warn(ModernUI.MARKER, "Cannot find theme overlay {}", newTheme[i]);
                }
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Invalid theme overlay {}", newTheme[i], e);
            }
        }
    }
}
