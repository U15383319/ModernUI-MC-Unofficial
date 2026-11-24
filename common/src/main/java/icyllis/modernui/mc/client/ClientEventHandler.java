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
import icyllis.modernui.mc.client.ui.CenterScreen;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.SoundEvents;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import javax.annotation.Nonnull;

/**
 * Handles game client events from Forge event bus.
 */
public final class ClientEventHandler {

    public static final String KEY_CATEGORY = "key.categories.modernui";

    public static final KeyBinding OPEN_CONFIG_KEY = new KeyBinding(
            "key.modernui.openCenter", KeyConflictContext.UNIVERSAL, KeyModifier.CONTROL,
            Keyboard.KEY_K, KEY_CATEGORY);
    public static final KeyBinding ZOOM_KEY = new KeyBinding(
            "key.modernui.zoom", KeyConflictContext.IN_GAME, KeyModifier.NONE,
            Keyboard.KEY_C, KEY_CATEGORY);

    // config values
    public static volatile boolean sDing;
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
        INSTANCE.mHasOptiFine = FMLClientHandler.instance().hasOptifine();
        INSTANCE.mFrameTimeMillis = Minecraft.getSystemTime();
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        DevSelfTest.registerIfEnabled();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiOpen(@Nonnull GuiOpenEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (!mFirstScreenOpened && event.getGui() instanceof GuiMainMenu) {
            mFirstScreenOpened = true;
            WindowModeHandler.onGameLoaded();
            if (sDing) {
                Minecraft.getMinecraft().getSoundHandler().playSound(
                        PositionedSoundRecord.getMasterRecord(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f));
            }
        }
        BlurHandler.INSTANCE.blur(event.getGui());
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
            BlurHandler.INSTANCE.onClientTick();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderTooltip(@Nonnull RenderTooltipEvent.Pre event) {
        if (TooltipRenderer.sTooltip && !event.isCanceled()) {
            TooltipRenderer.INSTANCE.drawTooltip(event);
        }
    }

    @SubscribeEvent
    public void onKeyInput(@Nonnull InputEvent.KeyInputEvent event) {
        if (OPEN_CONFIG_KEY.isPressed()) {
            final Minecraft mc = Minecraft.getMinecraft();
            if (mc.currentScreen == null) {
                // Ctrl+Shift+K opens the framework demo when the framework is available (Cleanroom)
                if (GuiScreen.isShiftKeyDown() && ModernUI.sFrameworkScreenFactory != null) {
                    mc.displayGuiScreen(ModernUI.sFrameworkScreenFactory.apply(null));
                } else {
                    mc.displayGuiScreen(new CenterScreen(null));
                }
            }
        }
    }

    @SubscribeEvent
    public void onChangeFov(@Nonnull EntityViewRenderEvent.FOVModifier event) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        boolean zoomActive = false;
        if (sZoom && !mHasOptiFine && minecraft.currentScreen == null) {
            zoomActive = ZOOM_KEY.isKeyDown();
        }
        if (zoomActive) {
            if (!mZoomMode) {
                mZoomMode = true;
                mZoomSmoothCamera = minecraft.gameSettings.smoothCamera;
                minecraft.gameSettings.smoothCamera = true;
            }
            event.setFOV(event.getFOV() * 0.25f);
        } else if (mZoomMode) {
            mZoomMode = false;
            minecraft.gameSettings.smoothCamera = mZoomSmoothCamera;
        }
    }
}
