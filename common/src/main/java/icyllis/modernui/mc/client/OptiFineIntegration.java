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
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.fml.client.FMLClientHandler;

import java.lang.reflect.Field;

/**
 * Safe runtime reflection bridge for OptiFine on Minecraft 1.12.2.
 * Supports both newer {@code net.optifine.shaders.Shaders} and legacy 1.12.2 {@code shadersmod.client.Shaders}.
 */
public final class OptiFineIntegration {

    private static volatile boolean sInitialized;
    private static boolean sHasOptiFine;
    private static Field sFastRenderField;
    private static Field sShaderPackLoadedField;

    private OptiFineIntegration() {
    }

    private static void init() {
        if (sInitialized) {
            return;
        }
        synchronized (OptiFineIntegration.class) {
            if (sInitialized) {
                return;
            }
            boolean hasOf = false;
            try {
                hasOf = FMLClientHandler.instance().hasOptifine();
            } catch (Throwable ignored) {
            }
            if (!hasOf) {
                try {
                    Class.forName("optifine.OptiFineTweaker", false, OptiFineIntegration.class.getClassLoader());
                    hasOf = true;
                } catch (Throwable ignored) {
                }
            }
            sHasOptiFine = hasOf;
            if (hasOf) {
                try {
                    Field f = GameSettings.class.getDeclaredField("ofFastRender");
                    f.setAccessible(true);
                    sFastRenderField = f;
                } catch (Throwable ignored) {
                }
                sShaderPackLoadedField = findShaderPackLoadedField("net.optifine.shaders.Shaders");
                if (sShaderPackLoadedField == null) {
                    sShaderPackLoadedField = findShaderPackLoadedField("shadersmod.client.Shaders");
                }
                ModernUI.LOGGER.info(ModernUI.MARKER,
                        "OptiFine detected (fastRender={}, shaders={})",
                        sFastRenderField != null, sShaderPackLoadedField != null);
            }
            sInitialized = true;
        }
    }

    private static Field findShaderPackLoadedField(String className) {
        try {
            Class<?> clazz = Class.forName(className, false, OptiFineIntegration.class.getClassLoader());
            Field f = clazz.getDeclaredField("shaderPackLoaded");
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Returns whether OptiFine is installed in this client instance.
     */
    public static boolean isOptiFineLoaded() {
        init();
        return sHasOptiFine;
    }

    /**
     * Returns whether an OptiFine shader pack is currently active.
     */
    public static boolean isShaderPackLoaded() {
        init();
        Field f = sShaderPackLoadedField;
        if (f != null) {
            try {
                return f.getBoolean(null);
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    /**
     * Toggles OptiFine's Fast Render option if present.
     *
     * @return true if the value was changed
     */
    public static boolean setFastRender(boolean fastRender) {
        init();
        Field f = sFastRenderField;
        if (f == null) {
            return false;
        }
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.gameSettings != null) {
                boolean current = f.getBoolean(mc.gameSettings);
                if (current != fastRender) {
                    f.setBoolean(mc.gameSettings, fastRender);
                    mc.gameSettings.saveOptions();
                    ModernUI.LOGGER.info(ModernUI.MARKER,
                            "Changed OptiFine Fast Render: {} -> {}", current, fastRender);
                    return true;
                }
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to update OptiFine Fast Render", t);
        }
        return false;
    }
}
