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

import icyllis.modernui.core.Core;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

/**
 * The framework uses GLFW for initialization and its clock, but Cleanroom uses SDL and has no GLFW.
 * The window and the OpenGL context are already created by the game, so only the main thread is needed.
 */
@Mixin(value = Core.class, remap = false)
public abstract class MixinCore {

    @Shadow
    private static volatile Thread sMainThread;

    /**
     * @author Retro Modern UI
     * @reason Specifies the main thread without GLFW
     */
    @Overwrite
    public static void initialize() {
        synchronized (Core.class) {
            if (sMainThread == null) {
                sMainThread = Thread.currentThread();
            }
        }
    }

    /**
     * @author Retro Modern UI
     * @reason No GLFW to terminate
     */
    @Overwrite
    public static void terminate() {
    }

    /**
     * @author Retro Modern UI
     * @reason Uses the JVM monotonic clock instead of GLFW
     */
    @Overwrite
    public static long timeNanos() {
        return System.nanoTime();
    }

    /**
     * @author Retro Modern UI
     * @reason Uses the JVM monotonic clock instead of GLFW
     */
    @Overwrite
    public static long timeMillis() {
        return System.nanoTime() / 1000000L;
    }
}
