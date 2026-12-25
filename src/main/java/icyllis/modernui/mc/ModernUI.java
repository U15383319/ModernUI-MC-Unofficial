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

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.IrisApiIntegration;
import icyllis.modernui.mc.client.OptiFineIntegration;
import icyllis.modernui.mc.client.ui.CenterScreen;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IReloadableResourceManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * Modern UI: Rewind entry point for Minecraft 1.7.10 (Forge / LWJGL3ify).
 */
@Mod(
        modid = ModernUI.ID,
        name = ModernUI.NAME,
        version = Tags.VERSION,
        acceptedMinecraftVersions = "[1.7.10]",
        acceptableRemoteVersions = "*",
        guiFactory = "icyllis.modernui.mc.client.ModernUIGuiFactory")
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

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        ModernUIConfig.init(event.getModConfigurationDirectory());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        ClientEventHandler.init();
        if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                    .registerReloadListener(manager -> TextLayoutEngine.INSTANCE.onResourceReload());
        }
        LOGGER.info(MARKER, "Modern UI (1.7.10 retro port) initialized");
    }

    @SideOnly(Side.CLIENT)
    public static void onConfigChanged(String modId) {
        if (ID.equals(modId)) {
            ModernUIConfig.reloadFromConfiguration();
        }
    }
}
