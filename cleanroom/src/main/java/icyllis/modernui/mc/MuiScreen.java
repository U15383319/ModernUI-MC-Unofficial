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

import icyllis.modernui.annotation.UiThread;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.fragment.OnBackPressedDispatcher;
import net.minecraft.client.gui.GuiScreen;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Common interface between {@link MenuScreen} and {@link SimpleScreen}.
 */
public interface MuiScreen {

    /**
     * @return this as {@link GuiScreen}
     */
    @Nonnull
    GuiScreen self();

    /**
     * @return the main fragment
     */
    @Nonnull
    Fragment getFragment();

    /**
     * @return a callback describing the screen properties, or null to use defaults
     */
    @Nullable
    ScreenCallback getCallback();

    /**
     * Returns the previous screen associated with this screen.
     * If non-null, {@link #onBackPressed()} returns back to that screen.
     * Always null for menu screens.
     */
    @Nullable
    GuiScreen getPreviousScreen();

    /**
     * @return true for {@link MenuScreen}, false for {@link SimpleScreen}
     */
    boolean isMenuScreen();

    /**
     * Call {@link OnBackPressedDispatcher#onBackPressed()} programmatically.
     */
    @UiThread
    void onBackPressed();
}
