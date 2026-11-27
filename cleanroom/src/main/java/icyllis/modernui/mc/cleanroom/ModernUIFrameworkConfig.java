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

package icyllis.modernui.mc.cleanroom;

import icyllis.modernui.R;
import icyllis.modernui.core.Core;
import icyllis.modernui.core.Handler;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.resources.ResourceId;
import icyllis.modernui.resources.Resources;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.ViewConfiguration;
import net.minecraftforge.common.config.Config;

import javax.annotation.Nonnull;
import java.util.Arrays;

/**
 * Cleanroom-only framework configuration (View system, Material 3 theme, developer options),
 * stored at {@code config/ModernUI/framework.cfg}.
 */
@Config(modid = ModernUI.ID, name = ModernUI.NAME_CPT + "/framework")
@Config.LangKey("modernui.config.framework")
public final class ModernUIFrameworkConfig {

    @Config.Name("view")
    @Config.LangKey("modernui.center.category.view")
    @Config.Comment("Modern UI View & Theme Config")
    public static final ViewConfig VIEW = new ViewConfig();

    @Config.Name("developer")
    @Config.LangKey("modernui.center.system.developerMode")
    @Config.Comment("Developer Options")
    public static final DeveloperConfig DEVELOPER = new DeveloperConfig();

    public static final ViewConfig DEFAULT_VIEW = new ViewConfig();
    public static final DeveloperConfig DEFAULT_DEVELOPER = new DeveloperConfig();

    private static volatile String[] sLastTheme;

    private ModernUIFrameworkConfig() {
    }

    public static final class ViewConfig {

        @Config.LangKey("modernui.center.system.theme")
        @Config.Comment("Global theme and overlay resource IDs.")
        public String[] theme = {
                R.style.Theme_Material3_Dark.toString(),
                R.style.ThemeOverlay_Material3_Dark_Rust.toString()
        };

        @Config.LangKey("modernui.center.system.forceRtlLayout")
        @Config.Comment("Force layout direction to RTL, otherwise use the current Locale setting.")
        public boolean forceRtl = false;

        @Config.LangKey("modernui.center.system.globalFontScale")
        @Config.Comment("The global font scale used with sp units.")
        @Config.RangeDouble(min = 0.5, max = 2.0)
        public double fontScale = 1.0;

        @Config.LangKey("modernui.center.font.linearMetrics")
        @Config.Comment({
                "When enabled, framework text layout uses fractional metrics with no font hinting.",
                "When disabled, integer metrics with full font hinting are used."})
        public boolean linearMetrics = true;

        @Config.LangKey("modernui.center.view.scrollbarSize")
        @Config.Comment("Default scrollbar size in dips.")
        @Config.RangeInt(min = 0, max = 1024)
        public int scrollbarSize = ViewConfiguration.SCROLL_BAR_SIZE;

        @Config.LangKey("modernui.center.view.touchSlop")
        @Config.Comment("Distance a touch can wander before scrolling starts, in dips.")
        @Config.RangeInt(min = 0, max = 1024)
        public int touchSlop = ViewConfiguration.TOUCH_SLOP;

        @Config.LangKey("modernui.center.view.hoverSlop")
        @Config.Comment("Distance a hover can wander while still considered stationary, in dips.")
        @Config.RangeInt(min = 0, max = 1024)
        public int hoverSlop = ViewConfiguration.TOUCH_SLOP;

        @Config.LangKey("modernui.center.view.minScrollbarTouchTarget")
        @Config.Comment("Minimum size of the touch target for a scrollbar in dips.")
        @Config.RangeInt(min = 0, max = 1024)
        public int minScrollbarTouchTarget = ViewConfiguration.MIN_SCROLLBAR_TOUCH_TARGET;

        @Config.LangKey("modernui.center.view.minimumFlingVelocity")
        @Config.Comment("Minimum velocity to initiate a fling in dips per second.")
        @Config.RangeInt(min = 0, max = 32767)
        public int minimumFlingVelocity = ViewConfiguration.MINIMUM_FLING_VELOCITY;

        @Config.LangKey("modernui.center.view.maximumFlingVelocity")
        @Config.Comment("Maximum velocity to initiate a fling in dips per second.")
        @Config.RangeInt(min = 0, max = 32767)
        public int maximumFlingVelocity = ViewConfiguration.MAXIMUM_FLING_VELOCITY;

        @Config.LangKey("modernui.center.view.scrollFriction")
        @Config.Comment("The coefficient of friction applied to flings/scrolls.")
        @Config.RangeDouble(min = 0.001, max = 7.389)
        public double scrollFriction = ViewConfiguration.SCROLL_FRICTION;

        @Config.LangKey("modernui.center.view.overscrollDistance")
        @Config.Comment("Max distance in dips to overscroll for edge effects.")
        @Config.RangeInt(min = 0, max = 1024)
        public int overscrollDistance = ViewConfiguration.OVERSCROLL_DISTANCE;

        @Config.LangKey("modernui.center.view.overflingDistance")
        @Config.Comment("Max distance in dips to overfling for edge effects.")
        @Config.RangeInt(min = 0, max = 1024)
        public int overflingDistance = ViewConfiguration.OVERFLING_DISTANCE;

        @Config.LangKey("modernui.center.view.verticalScrollFactor")
        @Config.Comment("Amount to scroll in response to a vertical scroll event, in dips per axis value.")
        @Config.RangeDouble(min = 0, max = 1024)
        public double verticalScrollFactor = ViewConfiguration.VERTICAL_SCROLL_FACTOR;

        @Config.LangKey("modernui.center.view.horizontalScrollFactor")
        @Config.Comment("Amount to scroll in response to a horizontal scroll event, in dips per axis value.")
        @Config.RangeDouble(min = 0, max = 1024)
        public double horizontalScrollFactor = ViewConfiguration.HORIZONTAL_SCROLL_FACTOR;

        @Config.LangKey("modernui.center.view.hoverTooltipShowTimeout")
        @Config.Comment("Duration in milliseconds before a hover event causes a tooltip to be shown.")
        @Config.RangeInt(min = 0, max = 1200)
        public int hoverTooltipShowTimeout = ViewConfiguration.HOVER_TOOLTIP_SHOW_TIMEOUT;

        @Config.LangKey("modernui.center.view.hoverTooltipHideTimeout")
        @Config.Comment("Duration in milliseconds before mouse inactivity causes a tooltip to be hidden.")
        @Config.RangeInt(min = 3000, max = 120000)
        public int hoverTooltipHideTimeout = ViewConfiguration.HOVER_TOOLTIP_HIDE_TIMEOUT;

        @Config.LangKey("modernui.center.view.uiSounds")
        @Config.Comment("Play UI click sound effects for Modern UI framework controls.")
        public boolean uiSounds = true;
    }

    public static final class DeveloperConfig {

        @Config.LangKey("modernui.center.system.developerMode")
        @Config.Comment("Enable developer mode (debug shortcuts Ctrl+Shift+Y/P/N/F/O and extra options).")
        public boolean developerMode = false;
    }

    public static boolean isDeveloperMode() {
        return DEVELOPER.developerMode;
    }

    public static void apply() {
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
