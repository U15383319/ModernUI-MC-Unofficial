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

import icyllis.modernui.annotation.MainThread;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.annotation.UiThread;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.view.KeyEvent;
import net.minecraft.client.Minecraft;

import javax.annotation.Nonnull;

/**
 * Callback of a screen. Methods will be invoked from different threads.
 * Make your main {@link Fragment} subclass implement this interface,
 * or pass an explicit callback to {@link MuiModApi#createScreen}.
 *
 * @see SimpleScreen
 * @see MenuScreen
 */
public interface ScreenCallback {

    /**
     * Determine whether the key event is considered as a back key.
     * A back key will perform back stack operation and close the screen.
     *
     * @param keyCode the GLFW key code, like {@link KeyEvent#KEY_ESCAPE}
     * @param event   the key event (its scan code holds the LWJGL2 key code on 1.12.2)
     * @return whether the key event is considered as a back key
     */
    @UiThread
    default boolean isBackKey(int keyCode, @Nonnull KeyEvent event) {
        if (keyCode == KeyEvent.KEY_ESCAPE) {
            return true;
        }
        int invKey = Minecraft.getMinecraft().gameSettings.keyBindInventory.getKeyCode();
        return invKey > 0 && event.getScanCode() == invKey;
    }

    /**
     * Should the screen be closed by the user. Otherwise, it can only be closed programmatically.
     */
    @MainThread
    default boolean shouldClose() {
        return true;
    }

    /**
     * Determine whether the screen should pause the game in single-player.
     * Default is true for {@link SimpleScreen} (when callback is null), false for {@link MenuScreen}.
     */
    @MainThread
    default boolean isPauseScreen() {
        return false;
    }

    /**
     * Determine whether the screen should draw a default background.
     */
    @RenderThread
    default boolean hasDefaultBackground() {
        return true;
    }

    /**
     * Determine whether the screen should blur the game scene when opened.
     */
    @RenderThread
    default boolean shouldBlurBackground() {
        return true;
    }
}
