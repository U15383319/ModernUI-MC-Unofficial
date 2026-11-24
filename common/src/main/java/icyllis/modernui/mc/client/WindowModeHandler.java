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
import java.util.Locale;

/**
 * Window modes for LWJGL 2. LWJGL 2 can't change window decorations at runtime, but
 * {@link Display#setDisplayMode} recreates the window, which reads the
 * {@code org.lwjgl.opengl.Window.undecorated} system property again.
 */
public final class WindowModeHandler {

    private static final String UNDECORATED_PROPERTY = "org.lwjgl.opengl.Window.undecorated";

    public enum WindowMode {
        NORMAL,
        FULLSCREEN,
        FULLSCREEN_BORDERLESS,
        MAXIMIZED_BORDERLESS,
        WINDOWED,
        WINDOWED_BORDERLESS;

        @Nonnull
        public String getDisplayName() {
            return I18n.format("modernui.windowMode." + name().toLowerCase(Locale.ROOT));
        }
    }

    // config value
    public static volatile WindowMode sWindowMode = WindowMode.NORMAL;

    // true after the game is loaded
    private static boolean sReady;
    private static WindowMode sApplied = WindowMode.NORMAL;
    private static boolean sUndecorated;
    // true when calling vanilla toggleFullscreen() internally
    private static boolean sInternalToggle;

    // the last bounds of a decorated window
    private static int sWindowedWidth = 854;
    private static int sWindowedHeight = 480;
    private static int sWindowedX = -1;
    private static int sWindowedY = -1;

    private WindowModeHandler() {
    }

    /**
     * Called when the main menu is opened for the first time.
     */
    public static void onGameLoaded() {
        sReady = true;
        applyIfChanged();
    }

    /**
     * Applies the window mode if it was changed, on the main thread.
     */
    public static void applyIfChanged() {
        if (!sReady) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.isCallingFromMinecraftThread()) {
            mc.addScheduledTask(WindowModeHandler::applyIfChanged);
            return;
        }
        if (sApplied != sWindowMode) {
            apply(sWindowMode);
        }
    }

    public static boolean isUndecorated() {
        return sUndecorated;
    }

    public static void apply(@Nonnull WindowMode mode) {
        final Minecraft mc = Minecraft.getMinecraft();
        rememberWindowedBounds(mc);
        try {
            switch (mode) {
                case NORMAL:
                    // do nothing, but restore decorations if we removed them
                    if (sUndecorated && !mc.isFullScreen()) {
                        setWindow(mc, false, sWindowedWidth, sWindowedHeight, sWindowedX, sWindowedY);
                    }
                    break;
                case FULLSCREEN:
                    if (sUndecorated) {
                        setWindow(mc, false, sWindowedWidth, sWindowedHeight, sWindowedX, sWindowedY);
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
                    setWindow(mc, false, sWindowedWidth, sWindowedHeight, sWindowedX, sWindowedY);
                    break;
                case WINDOWED_BORDERLESS:
                    leaveFullscreen(mc);
                    setWindow(mc, true, sWindowedWidth, sWindowedHeight, sWindowedX, sWindowedY);
                    break;
            }
            ModernUI.LOGGER.info(ModernUI.MARKER, "Applied window mode {}: {}x{} at ({}, {}), undecorated: {}",
                    mode, Display.getWidth(), Display.getHeight(), Display.getX(), Display.getY(), sUndecorated);
        } catch (Exception e) {
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to apply window mode {}", mode, e);
        }
        sApplied = mode;
    }

    /**
     * Called at the head of vanilla {@code Minecraft.toggleFullscreen()} (F11 and the video settings button).
     *
     * @return true to cancel the vanilla behavior
     */
    public static boolean onToggleFullscreen() {
        if (sInternalToggle || !sReady) {
            return false;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        WindowMode mode = sWindowMode;
        if (mode == WindowMode.FULLSCREEN_BORDERLESS || mode == WindowMode.MAXIMIZED_BORDERLESS) {
            // toggle between the borderless mode and a decorated window
            if (sUndecorated && !mc.isFullScreen()) {
                try {
                    setWindow(mc, false, sWindowedWidth, sWindowedHeight, sWindowedX, sWindowedY);
                } catch (Exception e) {
                    ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to restore window", e);
                }
                sApplied = WindowMode.WINDOWED;
            } else {
                apply(mode);
            }
            return true;
        }
        if (sUndecorated) {
            // the exclusive fullscreen and the window after it should be decorated
            System.setProperty(UNDECORATED_PROPERTY, "false");
            sUndecorated = false;
            Display.setResizable(true);
        }
        return false;
    }

    private static void toggleVanillaFullscreen(Minecraft mc) {
        sInternalToggle = true;
        try {
            mc.toggleFullscreen();
        } finally {
            sInternalToggle = false;
        }
    }

    private static void leaveFullscreen(Minecraft mc) {
        if (mc.isFullScreen()) {
            toggleVanillaFullscreen(mc);
        }
    }

    private static void rememberWindowedBounds(Minecraft mc) {
        if (!mc.isFullScreen() && !sUndecorated && Display.isCreated()) {
            sWindowedWidth = Display.getWidth();
            sWindowedHeight = Display.getHeight();
            sWindowedX = Display.getX();
            sWindowedY = Display.getY();
        }
    }

    @Nonnull
    private static Rectangle getWorkArea() {
        try {
            // the desktop without taskbar
            return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        } catch (Throwable t) {
            DisplayMode desktop = Display.getDesktopDisplayMode();
            return new Rectangle(0, 0, desktop.getWidth(), desktop.getHeight());
        }
    }

    private static void setWindow(Minecraft mc, boolean undecorated, int width, int height, int x, int y)
            throws Exception {
        System.setProperty(UNDECORATED_PROPERTY, Boolean.toString(undecorated));
        if (undecorated != sUndecorated || Display.getWidth() != width || Display.getHeight() != height) {
            // recreates the window
            Display.setDisplayMode(new DisplayMode(width, height));
        }
        sUndecorated = undecorated;
        Display.setResizable(!undecorated);
        // -1 means centered
        Display.setLocation(x, y);
        mc.resize(Display.getWidth(), Display.getHeight());
    }
}
