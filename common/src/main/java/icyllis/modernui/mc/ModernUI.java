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

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.IrisApiIntegration;
import icyllis.modernui.mc.client.OptiFineIntegration;
import icyllis.modernui.mc.client.ui.CenterScreen;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.File;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Shared client-side core for Modern UI: Rewind on Minecraft 1.7.10 (Forge & LWJGL3ify).
 */
public final class ModernUI {

    public static final String ID = "modernui";
    public static final String NAME = "Modern UI: Rewind";
    public static final String NAME_CPT = "ModernUI";

    public static final Logger LOGGER = LogManager.getLogger(NAME_CPT);
    public static final Marker MARKER = MarkerManager.getMarker("Core");

    @Nullable
    public static volatile Runnable sOnFontsChanged;

    @Nullable
    public static volatile Runnable sOnConfigApplied;

    @Nullable
    public static volatile Function<GuiScreen, GuiScreen> sFrameworkSettingsFactory;

    @Nullable
    public static volatile Consumer<GuiScreen> sOnGuiKeyInput;

    private ModernUI() {
    }

    @SideOnly(Side.CLIENT)
    @Nonnull
    public static GuiScreen createSettingsScreen(@Nullable GuiScreen previous) {
        Function<GuiScreen, GuiScreen> factory = sFrameworkSettingsFactory;
        if (factory != null && !ModernUIConfig.GENERAL.nativeSettings) {
            return factory.apply(previous);
        }
        return new CenterScreen(previous);
    }

    @SideOnly(Side.CLIENT)
    public static boolean areShadersEnabled() {
        if (OptiFineIntegration.isOptiFineLoaded() && OptiFineIntegration.isShaderPackLoaded()) {
            return true;
        }
        if (IrisApiIntegration.isIrisApiLoaded()) {
            return IrisApiIntegration.isShaderPackInUse();
        }
        return false;
    }

    @SideOnly(Side.CLIENT)
    public static void onPreInit(@Nonnull File configDir) {
        ModernUIConfig.init(configDir);
    }

    @SideOnly(Side.CLIENT)
    public static void onInit(@Nonnull String edition) {
        ClientEventHandler.init();
        LOGGER.info(MARKER, "Modern UI (1.7.10 {}) initialized", edition);
    }

    @SideOnly(Side.CLIENT)
    public static void onConfigChanged(String modId) {
        if (ID.equals(modId)) {
            ModernUIConfig.reloadFromConfiguration();
        }
    }
}
