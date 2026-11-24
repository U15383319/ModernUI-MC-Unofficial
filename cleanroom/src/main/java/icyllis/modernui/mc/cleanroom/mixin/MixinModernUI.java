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
package icyllis.modernui.mc.cleanroom.mixin;

import icyllis.modernui.ModernUI;
import icyllis.modernui.fragment.Fragment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import java.util.function.LongConsumer;

/**
 * These methods create and destroy a standalone GLFW window, they are never used in Minecraft.
 * Without GLFW on Cleanroom, the class could not even be verified, so remove their GLFW calls.
 */
@Mixin(value = ModernUI.class, remap = false)
public abstract class MixinModernUI {

    /**
     * @author Retro Modern UI
     * @reason No standalone window in Minecraft
     */
    @Overwrite
    public void run(Fragment fragment, LongConsumer windowCallback) {
        throw new UnsupportedOperationException("Modern UI runs in Minecraft");
    }

    /**
     * @author Retro Modern UI
     * @reason No standalone window in Minecraft
     */
    @Overwrite
    private void findHighestGLVersion() {
        throw new UnsupportedOperationException("Modern UI runs in Minecraft");
    }

    /**
     * @author Retro Modern UI
     * @reason No standalone window in Minecraft
     */
    @Overwrite
    public void close() {
    }
}
