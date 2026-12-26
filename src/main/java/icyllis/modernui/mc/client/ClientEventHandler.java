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

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

import javax.annotation.Nonnull;

/**
 * Handles game client events from both Forge and FML event buses in Minecraft 1.7.10.
 */
public final class ClientEventHandler {

    public static final String KEY_CATEGORY = "key.categories.modernui";

    public static final KeyBinding OPEN_CONFIG_KEY = new KeyBinding(
            "key.modernui.openCenter", Keyboard.KEY_K, KEY_CATEGORY);
    public static final KeyBinding ZOOM_KEY = new KeyBinding(
            "key.modernui.zoom", Keyboard.KEY_C, KEY_CATEGORY);

    public static volatile boolean sDing;
    public static volatile String sDingSound = "";
    public static volatile float sDingVolume = 0.25f;
    public static volatile boolean sZoom;
    public static volatile boolean sInventoryPause;
    public static volatile boolean sSmoothScrolling;
    public static volatile boolean sTextFieldUndo;
    public static volatile boolean sGuiScaleSlider;
    public static volatile boolean sEmojiShortcodes;

    private static final ClientEventHandler INSTANCE = new ClientEventHandler();

    private boolean mFirstScreenOpened;
    private long mFrameTimeMillis;
    private boolean mZoomMode;
    private boolean mZoomSmoothCamera;
    private boolean mHasOptiFine;

    private ClientEventHandler() {
    }

    public static void init() {
        ClientRegistry.registerKeyBinding(OPEN_CONFIG_KEY);
        ClientRegistry.registerKeyBinding(ZOOM_KEY);
        INSTANCE.mHasOptiFine = OptiFineIntegration.isOptiFineLoaded();
        IrisApiIntegration.isAngelicaLoaded();
        INSTANCE.mFrameTimeMillis = Minecraft.getSystemTime();
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        FMLCommonHandler.instance().bus().register(INSTANCE);
        if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager())
                    .registerReloadListener(manager -> TextLayoutEngine.INSTANCE.onResourceReload());
        }
        DevSelfTest.registerIfEnabled();
    }

    private static final class SimpleMasterSound extends PositionedSound {
        SimpleMasterSound(ResourceLocation location, float volume, float pitch) {
            super(location);
            this.volume = volume;
            this.field_147663_c = pitch;
            this.xPosF = 0.0f;
            this.yPosF = 0.0f;
            this.zPosF = 0.0f;
            this.repeat = false;
            this.field_147665_h = 0;
            this.field_147666_i = ISound.AttenuationType.NONE;
        }
    }

    public static void playDingSound() {
        final float volume = sDingVolume;
        if (volume <= 0.0f) {
            return;
        }
        ResourceLocation loc = new ResourceLocation("random.orb");
        String configured = sDingSound;
        if (configured != null && !configured.isEmpty()) {
            try {
                loc = new ResourceLocation(configured);
            } catch (Throwable t) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Invalid ding sound '{}'", configured, t);
            }
        }
        try {
            Minecraft.getMinecraft().getSoundHandler().playSound(new SimpleMasterSound(loc, volume, 1.0f));
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to play ding sound '{}'", loc, t);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiOpen(@Nonnull GuiOpenEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (!mFirstScreenOpened && event.gui instanceof GuiMainMenu) {
            mFirstScreenOpened = true;
            AppleSkinIntegration.syncEventBusHook();
            WindowModeHandler.onGameLoaded();
            if (mHasOptiFine && TextLayoutEngine.sEnabled) {
                OptiFineIntegration.setFastRender(false);
            }
            if (sDing && !DevSelfTest.isActive()) {
                WindowModeHandler.requestAttention();
                playDingSound();
            }
        }
        BlurHandler.INSTANCE.blur(event.gui);
    }

    @SubscribeEvent
    public void onRenderTick(@Nonnull TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            final long lastFrameTime = mFrameTimeMillis;
            mFrameTimeMillis = Minecraft.getSystemTime();
            final long deltaMillis = mFrameTimeMillis - lastFrameTime;
            BlurHandler.INSTANCE.onRenderTick();
            if (TextLayoutEngine.sEnabled) {
                TextLayoutEngine.INSTANCE.onRenderTick();
            }
            if (TooltipRenderer.sTooltip) {
                TooltipRenderer.INSTANCE.mLayoutRTL =
                        Minecraft.getMinecraft().getLanguageManager().isCurrentLanguageBidirectional();
                TooltipRenderer.INSTANCE.update(deltaMillis, mFrameTimeMillis);
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(@Nonnull TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            WindowModeHandler.onClientTick();
            BlurHandler.INSTANCE.onClientTick();
        }
    }

    @SubscribeEvent
    public void onKeyInput(@Nonnull InputEvent.KeyInputEvent event) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null && OPEN_CONFIG_KEY.isPressed()) {
            // Default K requires Ctrl+K; custom bindings work directly
            if (OPEN_CONFIG_KEY.getKeyCode() != Keyboard.KEY_K || GuiScreen.isCtrlKeyDown()) {
                mc.displayGuiScreen(ModernUI.createSettingsScreen(null));
            }
        }
    }

    @SubscribeEvent
    public void onConfigChanged(@Nonnull ConfigChangedEvent.OnConfigChangedEvent event) {
        ModernUI.onConfigChanged(event.modID);
    }

    @SubscribeEvent
    public void onChangeFov(@Nonnull FOVUpdateEvent event) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        boolean zoomActive = false;
        if (sZoom && !mHasOptiFine && !IrisApiIntegration.isAngelicaZoomEnabled()
                && minecraft.currentScreen == null) {
            zoomActive = ZOOM_KEY.getIsKeyPressed();
        }
        if (zoomActive) {
            if (!mZoomMode) {
                mZoomMode = true;
                mZoomSmoothCamera = minecraft.gameSettings.smoothCamera;
                minecraft.gameSettings.smoothCamera = true;
            }
            event.newfov *= 0.25f;
        } else if (mZoomMode) {
            mZoomMode = false;
            minecraft.gameSettings.smoothCamera = mZoomSmoothCamera;
        }
    }
}
