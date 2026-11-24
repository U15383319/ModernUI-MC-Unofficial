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

package icyllis.modernui.mc.cleanroom;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.cleanroom.ui.FrameworkFonts;
import icyllis.modernui.mc.cleanroom.ui.FrameworkSelfTest;
import icyllis.modernui.mc.cleanroom.ui.FrameworkSettings;
import icyllis.modernui.mc.cleanroom.ui.UIManager;
import icyllis.modernui.mc.client.WindowModeHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The mod entry for Cleanroom (Minecraft 1.12.2 on modern Java and LWJGL 3).
 */
@Mod(modid = ModernUI.ID,
        name = "@{MOD_NAME}",
        version = "@{MOD_VERSION}",
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.12.2]",
        guiFactory = "icyllis.modernui.mc.client.ModernUIGuiFactory")
public final class ModernUICleanroom {

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        // Cleanroom runs on LWJGL 3 with SDL, use SDL for window modes
        WindowModeHandler.setBackend(new SdlWindowBackend());
        ModernUI.onPreInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ModernUI.onInit("Cleanroom");
        // the Modern UI framework needs Java 17+ and LWJGL 3, which Cleanroom provides
        if (UIManager.initialize()) {
            ModernUI.sFrameworkSettingsFactory = FrameworkSettings::create;
            // fonts and emoji of framework views, reloaded when the font config changes
            Runnable loadFonts = () -> FrameworkFonts.reload().thenAccept(typeface -> {
                UIManager manager = UIManager.getInstance();
                if (manager != null) {
                    manager.refreshTypeface(typeface);
                }
            });
            loadFonts.run();
            ModernUI.sOnFontsChanged = loadFonts;
        }
        FrameworkSelfTest.registerIfEnabled();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        UIManager manager = UIManager.getInstance();
        if (manager != null) {
            if (event.phase == TickEvent.Phase.START) {
                manager.onRenderTickStart();
            } else {
                manager.onRenderTickEnd();
            }
        }
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        ModernUI.onConfigChanged(event.getModID());
    }
}
