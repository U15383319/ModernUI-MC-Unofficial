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

import icyllis.modernui.mc.client.WindowModeHandler;
import icyllis.modernui.mc.client.WindowModeHandler.WindowMode;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.system.MemoryStack;

import javax.annotation.Nonnull;
import java.nio.IntBuffer;

/**
 * Window modes with SDL 3. LWJGL3ify runs Minecraft on LWJGL 3 with an SDL window,
 * which is the current OpenGL window on the render thread.
 */
@Lwjgl3Aware
final class SdlWindowBackend implements WindowModeHandler.Backend {

    // the last bounds of a normal (decorated, not maximized) window
    private boolean mHasWindowedBounds;
    private int mWindowedX;
    private int mWindowedY;
    private int mWindowedWidth;
    private int mWindowedHeight;

    @Override
    public boolean isSupported(@Nonnull WindowMode mode) {
        return true;
    }

    private static long window() {
        return SDLVideo.SDL_GL_GetCurrentWindow();
    }

    private static boolean hasFlag(long window, long flag) {
        return (SDLVideo.SDL_GetWindowFlags(window) & flag) != 0;
    }

    @Override
    public boolean isUndecorated() {
        long window = window();
        return window != 0 && hasFlag(window, SDLVideo.SDL_WINDOW_BORDERLESS);
    }

    @Override
    public void requestAttention() {
        long window = window();
        if (window != 0 && !hasFlag(window, SDLVideo.SDL_WINDOW_INPUT_FOCUS)) {
            SDLVideo.SDL_FlashWindow(window, SDLVideo.SDL_FLASH_UNTIL_FOCUSED);
        }
    }

    @Override
    public void apply(@Nonnull Minecraft mc, @Nonnull WindowMode mode) {
        final long window = window();
        if (window == 0) {
            return;
        }
        rememberWindowedBounds(mc, window);
        switch (mode) {
            case NORMAL:
                // do nothing, but restore decorations if we removed them
                if (isUndecorated() && !mc.isFullScreen()) {
                    restoreWindowed(mc);
                }
                break;
            case FULLSCREEN:
                if (isUndecorated()) {
                    restoreWindowed(mc);
                }
                if (!mc.isFullScreen()) {
                    WindowModeHandler.toggleVanillaFullscreen(mc);
                }
                break;
            case FULLSCREEN_BORDERLESS:
                WindowModeHandler.leaveFullscreen(mc);
                setBorderlessBounds(window, false);
                break;
            case MAXIMIZED:
                WindowModeHandler.leaveFullscreen(mc);
                SDLVideo.SDL_RestoreWindow(window);
                SDLVideo.SDL_SetWindowBordered(window, true);
                SDLVideo.SDL_SetWindowResizable(window, true);
                SDLVideo.SDL_MaximizeWindow(window);
                break;
            case MAXIMIZED_BORDERLESS:
                WindowModeHandler.leaveFullscreen(mc);
                // the usable bounds exclude the taskbar
                setBorderlessBounds(window, true);
                break;
            case WINDOWED:
                WindowModeHandler.leaveFullscreen(mc);
                restoreWindowed(mc);
                break;
            case WINDOWED_BORDERLESS:
                WindowModeHandler.leaveFullscreen(mc);
                SDLVideo.SDL_RestoreWindow(window);
                SDLVideo.SDL_SetWindowBordered(window, false);
                SDLVideo.SDL_SetWindowResizable(window, false);
                restoreBounds(window);
                break;
        }
        SDLVideo.SDL_SyncWindow(window);
    }

    /**
     * Makes the window borderless and covers the display that contains it.
     *
     * @param usable true to exclude the taskbar
     */
    private static void setBorderlessBounds(long window, boolean usable) {
        SDLVideo.SDL_RestoreWindow(window);
        SDLVideo.SDL_SetWindowBordered(window, false);
        SDLVideo.SDL_SetWindowResizable(window, false);
        int display = SDLVideo.SDL_GetDisplayForWindow(window);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            SDL_Rect bounds = SDL_Rect.calloc(stack);
            boolean ok = usable
                    ? SDLVideo.SDL_GetDisplayUsableBounds(display, bounds)
                    : SDLVideo.SDL_GetDisplayBounds(display, bounds);
            if (ok && bounds.w() > 0 && bounds.h() > 0) {
                SDLVideo.SDL_SetWindowPosition(window, bounds.x(), bounds.y());
                SDLVideo.SDL_SetWindowSize(window, bounds.w(), bounds.h());
            } else {
                SDLVideo.SDL_MaximizeWindow(window);
            }
        }
    }

    @Override
    public void restoreWindowed(@Nonnull Minecraft mc) {
        final long window = window();
        if (window == 0) {
            return;
        }
        SDLVideo.SDL_RestoreWindow(window);
        SDLVideo.SDL_SetWindowBordered(window, true);
        SDLVideo.SDL_SetWindowResizable(window, true);
        restoreBounds(window);
        SDLVideo.SDL_SyncWindow(window);
    }

    @Override
    public void beforeVanillaFullscreen(@Nonnull Minecraft mc) {
        long window = window();
        if (window != 0 && isUndecorated()) {
            // the exclusive fullscreen and the window after it should be decorated
            SDLVideo.SDL_SetWindowBordered(window, true);
            SDLVideo.SDL_SetWindowResizable(window, true);
        }
    }

    private void rememberWindowedBounds(Minecraft mc, long window) {
        if (!mc.isFullScreen() && !hasFlag(window, SDLVideo.SDL_WINDOW_BORDERLESS) &&
                !hasFlag(window, SDLVideo.SDL_WINDOW_MAXIMIZED) && !hasFlag(window, SDLVideo.SDL_WINDOW_FULLSCREEN)) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer a = stack.mallocInt(1);
                IntBuffer b = stack.mallocInt(1);
                SDLVideo.SDL_GetWindowPosition(window, a, b);
                mWindowedX = a.get(0);
                mWindowedY = b.get(0);
                SDLVideo.SDL_GetWindowSize(window, a, b);
                mWindowedWidth = a.get(0);
                mWindowedHeight = b.get(0);
                mHasWindowedBounds = true;
            }
        }
    }

    private void restoreBounds(long window) {
        if (mHasWindowedBounds) {
            SDLVideo.SDL_SetWindowSize(window, mWindowedWidth, mWindowedHeight);
            SDLVideo.SDL_SetWindowPosition(window, mWindowedX, mWindowedY);
        }
    }
}
