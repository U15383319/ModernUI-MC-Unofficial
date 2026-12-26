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

package icyllis.modernui.mc.client;

import icyllis.modernui.mc.ModernUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;

import javax.annotation.Nonnull;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Window modes handler for Minecraft 1.7.10 (LWJGL 2 and LWJGL3ify compatible).
 */
public final class WindowModeHandler {

    public enum WindowMode {
        NORMAL,
        FULLSCREEN,
        FULLSCREEN_BORDERLESS,
        MAXIMIZED,
        MAXIMIZED_BORDERLESS,
        WINDOWED,
        WINDOWED_BORDERLESS;

        @Nonnull
        public String getDisplayName() {
            return I18n.format("modernui.windowMode." + name().toLowerCase(Locale.ROOT));
        }
    }

    public interface Backend {

        boolean isSupported(@Nonnull WindowMode mode);

        void apply(@Nonnull Minecraft mc, @Nonnull WindowMode mode) throws Exception;

        void restoreWindowed(@Nonnull Minecraft mc) throws Exception;

        void beforeVanillaFullscreen(@Nonnull Minecraft mc);

        boolean isUndecorated();

        default void requestAttention() {
        }
    }

    public static volatile WindowMode sWindowMode = WindowMode.NORMAL;

    private static Backend sBackend = new Lwjgl2Backend();

    private static boolean sReady;
    private static WindowMode sApplied = WindowMode.NORMAL;
    private static boolean sInternalToggle;
    private static volatile boolean sPendingApply;

    private WindowModeHandler() {
    }

    public static void setBackend(@Nonnull Backend backend) {
        sBackend = backend;
    }

    @Nonnull
    public static WindowMode[] getSupportedModes() {
        List<WindowMode> modes = new ArrayList<>();
        for (WindowMode mode : WindowMode.values()) {
            if (sBackend.isSupported(mode)) {
                modes.add(mode);
            }
        }
        return modes.toArray(new WindowMode[0]);
    }

    public static void onGameLoaded() {
        sReady = true;
        applyIfChanged();
    }

    public static void onClientTick() {
        if (sPendingApply && sReady) {
            sPendingApply = false;
            if (sApplied != sWindowMode) {
                apply(sWindowMode);
            }
        }
    }

    public static void applyIfChanged() {
        if (!sReady) {
            return;
        }
        if (sApplied != sWindowMode) {
            sPendingApply = true;
        }
    }

    public static boolean isUndecorated() {
        return sBackend.isUndecorated();
    }

    public static void requestAttention() {
        try {
            sBackend.requestAttention();
        } catch (Throwable t) {
            ModernUI.LOGGER.debug(ModernUI.MARKER, "Failed to request window attention", t);
        }
    }

    public static void apply(@Nonnull WindowMode mode) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!sBackend.isSupported(mode)) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Window mode {} is not supported, use normal", mode);
            mode = WindowMode.NORMAL;
        }
        try {
            sBackend.apply(mc, mode);
            ModernUI.LOGGER.info(ModernUI.MARKER, "Applied window mode {}: {}x{} at ({}, {}), undecorated: {}",
                    mode, Display.getWidth(), Display.getHeight(), Display.getX(), Display.getY(),
                    sBackend.isUndecorated());
        } catch (Exception e) {
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to apply window mode {}", mode, e);
        }
        sApplied = mode;
    }

    public static boolean onToggleFullscreen() {
        if (sInternalToggle || !sReady) {
            return false;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        WindowMode mode = sWindowMode;
        if (mode == WindowMode.FULLSCREEN_BORDERLESS || mode == WindowMode.MAXIMIZED_BORDERLESS) {
            if (sApplied == mode && !mc.isFullScreen()) {
                try {
                    sBackend.restoreWindowed(mc);
                } catch (Exception e) {
                    ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to restore window", e);
                }
                sApplied = WindowMode.WINDOWED;
            } else {
                apply(mode);
            }
            return true;
        }
        sBackend.beforeVanillaFullscreen(mc);
        return false;
    }

    public static void toggleVanillaFullscreen(@Nonnull Minecraft mc) {
        sInternalToggle = true;
        try {
            mc.toggleFullscreen();
        } finally {
            sInternalToggle = false;
        }
    }

    public static void leaveFullscreen(@Nonnull Minecraft mc) {
        if (mc.isFullScreen()) {
            toggleVanillaFullscreen(mc);
        }
    }

    private static final class Lwjgl2Backend implements Backend {

        private static final String UNDECORATED_PROPERTY = "org.lwjgl.opengl.Window.undecorated";

        private boolean mUndecorated;
        private int mWindowedWidth = 854;
        private int mWindowedHeight = 480;
        private int mWindowedX = -1;
        private int mWindowedY = -1;

        @Override
        public boolean isSupported(@Nonnull WindowMode mode) {
            return mode != WindowMode.MAXIMIZED;
        }

        @Override
        public boolean isUndecorated() {
            return mUndecorated;
        }

        @Override
        public void apply(@Nonnull Minecraft mc, @Nonnull WindowMode mode) throws Exception {
            rememberWindowedBounds(mc);
            switch (mode) {
                case NORMAL:
                    if (mUndecorated && !mc.isFullScreen()) {
                        restoreWindowed(mc);
                    }
                    break;
                case FULLSCREEN:
                    if (mUndecorated) {
                        restoreWindowed(mc);
                    }
                    if (!mc.isFullScreen()) {
                        toggleVanillaFullscreen(mc);
                    }
                    break;
                case FULLSCREEN_BORDERLESS: {
                    leaveFullscreen(mc);
                    DisplayMode desktop = Display.getDesktopDisplayMode();
                    setWindow(mc, true, desktop.getWidth(), desktop.getHeight(), 0, 0);
                    break;
                }
                case MAXIMIZED_BORDERLESS: {
                    leaveFullscreen(mc);
                    Rectangle area = getWorkArea();
                    setWindow(mc, true, area.width, area.height, area.x, area.y);
                    break;
                }
                case WINDOWED:
                    leaveFullscreen(mc);
                    restoreWindowed(mc);
                    break;
                case WINDOWED_BORDERLESS:
                    leaveFullscreen(mc);
                    setWindow(mc, true, mWindowedWidth, mWindowedHeight, mWindowedX, mWindowedY);
                    break;
                default:
                    break;
            }
        }

        @Override
        public void restoreWindowed(@Nonnull Minecraft mc) throws Exception {
            setWindow(mc, false, mWindowedWidth, mWindowedHeight, mWindowedX, mWindowedY);
        }

        @Override
        public void beforeVanillaFullscreen(@Nonnull Minecraft mc) {
            if (mUndecorated) {
                System.setProperty(UNDECORATED_PROPERTY, "false");
                mUndecorated = false;
                Display.setResizable(true);
            }
        }

        private void rememberWindowedBounds(Minecraft mc) {
            if (!mc.isFullScreen() && !mUndecorated && Display.isCreated()) {
                mWindowedWidth = Display.getWidth();
                mWindowedHeight = Display.getHeight();
                mWindowedX = Display.getX();
                mWindowedY = Display.getY();
            }
        }

        @Nonnull
        private static Rectangle getWorkArea() {
            try {
                return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            } catch (Throwable t) {
                DisplayMode desktop = Display.getDesktopDisplayMode();
                return new Rectangle(0, 0, desktop.getWidth(), desktop.getHeight());
            }
        }

        private void setWindow(Minecraft mc, boolean undecorated, int width, int height, int x, int y)
                throws Exception {
            System.setProperty(UNDECORATED_PROPERTY, Boolean.toString(undecorated));
            if (undecorated != mUndecorated || Display.getWidth() != width || Display.getHeight() != height) {
                DisplayMode mode = DisplayMode.class
                        .getConstructor(int.class, int.class)
                        .newInstance(width, height);
                Display.setDisplayMode(mode);
            }
            mUndecorated = undecorated;
            Display.setResizable(!undecorated);
            Display.setLocation(x, y);
            mc.resize(Display.getWidth(), Display.getHeight());
        }
    }
}
