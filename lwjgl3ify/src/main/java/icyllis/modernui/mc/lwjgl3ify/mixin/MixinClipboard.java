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
package icyllis.modernui.mc.lwjgl3ify.mixin;

import icyllis.modernui.core.Clipboard;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.lwjgl3ify.MainThreadExecutor;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import javax.annotation.Nullable;
import java.util.concurrent.TimeUnit;

/**
 * Uses the game clipboard (SDL on LWJGL3ify 3.x) instead of GLFW. Views call it on the UI thread,
 * and the clipboard is accessed on the main thread.
 */
@Mixin(value = Clipboard.class, remap = false)
public abstract class MixinClipboard {

    /**
     * @author Retro Modern UI
     * @reason Uses the game clipboard
     */
    @Nullable
    @Overwrite
    public static String getText() {
        if (MainThreadExecutor.isMainThread()) {
            return GuiScreen.getClipboardString();
        }
        try {
            return MainThreadExecutor.call(GuiScreen::getClipboardString).get(1, TimeUnit.SECONDS);
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to get clipboard text", e);
            return null;
        }
    }

    /**
     * @author Retro Modern UI
     * @reason Uses the game clipboard
     */
    @Overwrite
    public static void setText(CharSequence text) {
        final String s = text.toString();
        if (MainThreadExecutor.isMainThread()) {
            GuiScreen.setClipboardString(s);
        } else {
            MainThreadExecutor.post(() -> GuiScreen.setClipboardString(s));
        }
    }
}
