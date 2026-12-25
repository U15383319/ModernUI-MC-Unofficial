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

import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.IrisApiIntegration;
import icyllis.modernui.mc.client.OptiFineIntegration;
import icyllis.modernui.mc.client.ui.CenterScreen;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * Constants and lifecycle shared by all loaders (Forge and Cleanroom). The {@code @Mod} class
 * of each loader calls these methods.
 */
public final class ModernUI {

    public static final String ID = "modernui";
    public static final String NAME_CPT = "ModernUI";

    public static final Logger LOGGER = LogManager.getLogger(NAME_CPT);
    public static final Marker MARKER = MarkerManager.getMarker("Core");

    /**
     * Called on the main thread when the font config (families, registration, color emoji)
     * is changed. Used by the framework fonts on Cleanroom; null otherwise.
     */
    @Nullable
    public static volatile Runnable sOnFontsChanged;

    /**
     * Called on the main thread when {@link ModernUIConfig#apply()} runs.
     * Used by Cleanroom to apply framework-only config values; null otherwise.
     */
    @Nullable
    public static volatile Runnable sOnConfigApplied;

    /**
     * Creates the settings center made of Modern UI framework views, from the previous screen.
     * Only available on Cleanroom, where the framework can run; null otherwise.
     */
    @Nullable
    public static volatile Function<GuiScreen, GuiScreen> sFrameworkSettingsFactory;

    /**
     * Creates the settings center: the framework version if available, otherwise the native one.
     */
    @Nonnull
    public static GuiScreen createSettingsScreen(@Nullable GuiScreen previous) {
        Function<GuiScreen, GuiScreen> factory = sFrameworkSettingsFactory;
        if (factory != null && !ModernUIConfig.GENERAL.nativeSettings) {
            return factory.apply(previous);
        }
        return new CenterScreen(previous);
    }

    /**
     * Returns whether a shader pack is currently active via OptiFine or an Iris-compatible shader mod.
     */
    public static boolean areShadersEnabled() {
        if (OptiFineIntegration.isOptiFineLoaded() && OptiFineIntegration.isShaderPackLoaded()) {
            return true;
        }
        if (IrisApiIntegration.isIrisApiLoaded()) {
            return IrisApiIntegration.isShaderPackInUse();
        }
        return false;
    }

    private ModernUI() {
    }

    /**
     * Called in pre-initialization.
     */
    public static void onPreInit() {
        ModernUIConfig.apply();
    }

    /**
     * Called in initialization.
     *
     * @param loader the name of the loader, for logging
     */
    public static void onInit(String loader) {
        ClientEventHandler.init();
        if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                    .registerReloadListener(manager -> TextLayoutEngine.INSTANCE.onResourceReload());
        }
        LOGGER.info(MARKER, "Modern UI (1.12.2 retro port, {}) initialized", loader);
    }

    /**
     * Called when the config is changed in the Forge config GUI.
     */
    public static void onConfigChanged(String modId) {
        if (ID.equals(modId)) {
            ConfigManager.sync(ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
        }
    }
}
