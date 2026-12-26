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

package icyllis.modernui.mc.lwjgl3ify;

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.mc.MuiScreen;
import icyllis.modernui.mc.ResourcesStore;
import icyllis.modernui.mc.SimpleScreen;
import icyllis.modernui.mc.StillAlive;
import icyllis.modernui.mc.Tags;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.WindowModeHandler;
import icyllis.modernui.mc.lwjgl3ify.ui.FrameworkFonts;
import icyllis.modernui.mc.lwjgl3ify.ui.FrameworkSelfTest;
import icyllis.modernui.mc.lwjgl3ify.ui.KeyMapper;
import icyllis.modernui.mc.text.ModernTextEngine;
import icyllis.modernui.mc.text.TextLayoutEngine;
import icyllis.modernui.mc.ui.CenterFragment2;
import icyllis.modernui.util.DataSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

import javax.annotation.Nullable;

/**
 * The mod entry for LWJGL3ify 3.x (Minecraft 1.7.10 on modern Java 21/25 and LWJGL 3 / SDL 3).
 */
@Mod(
        modid = ModernUI.ID,
        name = ModernUI.NAME,
        version = Tags.VERSION,
        acceptedMinecraftVersions = "[1.7.10]",
        acceptableRemoteVersions = "*",
        guiFactory = "icyllis.modernui.mc.client.ModernUIGuiFactory",
        dependencies = "required-after:unimixins;required-after:lwjgl3ify")
public final class ModernUILwjgl3ify {

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        MainThreadExecutor.initMainThread();
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);

        WindowModeHandler.setBackend(new SdlWindowBackend());
        ModernTextEngine textEngine = ModernTextEngine.getInstance();
        TextLayoutEngine.sBackend = textEngine;
        MuiModApi.addOnDebugDumpListener(textEngine);

        ModernUI.onPreInit(event.getModConfigurationDirectory());
        ModernUIFrameworkConfig.init(event.getModConfigurationDirectory());
        ModernUIFrameworkConfig.applyTextConfig();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        ModernUI.onInit("LWJGL3ify");
        if (UIManager.initialize()) {
            ModernUI.sFrameworkSettingsFactory = ModernUILwjgl3ify::createCenterScreen;
            ModernUI.sOnConfigApplied = ModernUIFrameworkConfig::apply;
            ModernUI.sOnGuiKeyInput = this::onGuiKeyboardInput;
            BlurHandler.sShouldBlurScreen = screen -> {
                if (screen instanceof MuiScreen mui && mui.getCallback() != null) {
                    return mui.getCallback().shouldBlurBackground();
                }
                return true;
            };

            Runnable loadFonts = () -> FrameworkFonts.reload().thenAccept(typeface -> {
                UIManager manager = UIManager.getInstanceOrNull();
                if (manager != null) {
                    manager.refreshTypeface(typeface);
                }
            });
            loadFonts.run();
            ModernUI.sOnFontsChanged = loadFonts;

            if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager rm) {
                rm.registerReloadListener(ResourcesStore.getInstance());
                rm.registerReloadListener(manager -> ModernTextEngine.getInstance().onResourceReload());
            }
            Runtime.getRuntime().addShutdownHook(new Thread(UIManager::destroy, "ModernUI-Shutdown"));
        }
        FrameworkSelfTest.registerIfEnabled();
    }

    private static GuiScreen createCenterScreen(@Nullable GuiScreen previous) {
        var fragment = new CenterFragment2();
        if (previous != null) {
            var args = new DataSet();
            args.putBoolean("navigateToPreferences", true);
            fragment.setArguments(args);
        }
        return MuiModApi.get().createScreen(fragment, null, previous, null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiOpen(GuiOpenEvent event) {
        if (!event.isCanceled()) {
            MuiModApi.dispatchOnScreenChange(Minecraft.getMinecraft().currentScreen, event.gui);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            MainThreadExecutor.drain();
            StillAlive.tick();
        } else {
            ModernTextEngine.getInstance().onRenderTickEnd();
        }
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager != null) {
            if (event.phase == TickEvent.Phase.START) {
                manager.onRenderTickStart();
            } else {
                manager.onRenderTickEnd();
            }
        }
    }

    private void onGuiKeyboardInput(GuiScreen screen) {
        if (screen instanceof MuiScreen) {
            return;
        }
        int key = Keyboard.getEventKey();
        if (key == Keyboard.KEY_NONE) {
            return;
        }
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager != null) {
            manager.onPreKeyInput(KeyMapper.toGlfw(key), key,
                    Keyboard.getEventKeyState(), Keyboard.isRepeatEvent(), SimpleScreen.getModifiers());
        }
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (Minecraft.getMinecraft().currentScreen != null) {
            return;
        }
        int key = Keyboard.getEventKey();
        if (key == Keyboard.KEY_NONE) {
            return;
        }
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager != null) {
            manager.onPreKeyInput(KeyMapper.toGlfw(key), key,
                    Keyboard.getEventKeyState(), Keyboard.isRepeatEvent(), SimpleScreen.getModifiers());
        }
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (ModernUI.ID.equals(event.modID)) {
            ModernUI.onConfigChanged(event.modID);
            ModernUIFrameworkConfig.reloadFromConfiguration();
        }
    }
}
