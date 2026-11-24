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

package icyllis.modernui.mc.cleanroom.ui;

import icyllis.modernui.graphics.Rect;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.client.music.MusicPlayer;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.GuiModList;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * Development only. Enabled by {@code -Dmodernui.dev.frameworkTest=true}: opens the settings center
 * made of framework views, clicks, drags and types into options, goes through all tabs, plays music,
 * saves screenshots, restores the config and quits. Runs muted and doesn't need the window focus.
 */
public final class FrameworkSelfTest {

    private record Step(BooleanSupplier condition, Runnable action) {
    }

    private static final char NO_CHAR = 0;

    private static final String BLUR_EFFECT = "modernui.config.screen.blurEffect";
    private static final String BLUR_RADIUS = "modernui.config.screen.blurRadius:slider";
    private static final String DURATION = "modernui.config.screen.animationDuration";

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<Step> mSteps = new ArrayList<>();
    private int mStep;
    private int mTicks;
    private String mPendingCapture;

    private final boolean mPauseOnLostFocus;
    private final float mMasterVolume;

    // the config values changed by the test
    private final boolean mSavedBlurEffect;
    private final int mSavedBlurRadius;
    private final int mSavedDuration;

    // global visible rects of views, from the UI thread
    private final Map<String, Rect> mRects = new ConcurrentHashMap<>();

    public static void registerIfEnabled() {
        if (Boolean.getBoolean("modernui.dev.frameworkTest")) {
            ModernUI.LOGGER.info(UIManager.MARKER, "Framework self test enabled");
            MinecraftForge.EVENT_BUS.register(new FrameworkSelfTest());
        }
    }

    private FrameworkSelfTest() {
        final GameSettings options = mc.gameSettings;
        mPauseOnLostFocus = options.pauseOnLostFocus;
        mMasterVolume = options.getSoundLevel(SoundCategory.MASTER);
        options.pauseOnLostFocus = false;
        options.setSoundLevel(SoundCategory.MASTER, 0);
        mSavedBlurEffect = ModernUIConfig.SCREEN.blurEffect;
        mSavedBlurRadius = ModernUIConfig.SCREEN.blurRadius;
        mSavedDuration = ModernUIConfig.SCREEN.animationDuration;

        // the mod list loads GuiScrollingList, which Modern UI patches for smooth scrolling
        wait(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 40,
                () -> mc.displayGuiScreen(new GuiModList(mc.currentScreen)));
        wait(() -> mTicks > 20, () -> {
            log("mod list opened: " + mc.currentScreen.getClass().getSimpleName());
            try {
                // Cleanroom may replace the Forge mod list, load the patched class directly
                Class.forName("net.minecraftforge.fml.client.GuiScrollingList");
                log("GuiScrollingList patched and loaded");
            } catch (Throwable t) {
                ModernUI.LOGGER.error(UIManager.MARKER, "Framework test: failed to load GuiScrollingList", t);
            }
            mc.displayGuiScreen(new GuiMainMenu());
        });

        // the settings center
        wait(() -> mTicks > 10, () -> {
            mc.displayGuiScreen(ModernUI.createSettingsScreen(mc.currentScreen));
            log("settings screen: " + mc.currentScreen.getClass().getSimpleName());
        });
        wait(() -> mTicks > 40, () -> {
            mPendingCapture = "settings";
            query(BLUR_EFFECT, BLUR_RADIUS, DURATION, "tab:1", "tab:2", "tab:3", "tab:4");
        });
        wait(() -> mTicks > 5 && mRects.containsKey("tab:4"), () -> {
            log("rects: " + mRects);
            click(mRects.get(BLUR_EFFECT));
        });
        wait(() -> mTicks > 10, () -> {
            log("blur effect after clicking the switch: " + mSavedBlurEffect + " -> " +
                    ModernUIConfig.SCREEN.blurEffect);
            // drag the blur radius slider, starting away from the thumb, beyond the touch slop
            Rect r = mRects.get(BLUR_RADIUS);
            screen().injectMouse(r.left + r.width() * 0.3f, r.exactCenterY(), 0, true);
        });
        wait(() -> mTicks > 1, () -> moveTo(BLUR_RADIUS, 0.5f));
        wait(() -> mTicks > 1, () -> moveTo(BLUR_RADIUS, 0.8f));
        wait(() -> mTicks > 1, () -> {
            Rect r = mRects.get(BLUR_RADIUS);
            screen().injectMouse(r.left + r.width() * 0.8f, r.exactCenterY(), 0, false);
        });
        wait(() -> mTicks > 10, () -> {
            log("blur radius after dragging: " + mSavedBlurRadius + " -> " + ModernUIConfig.SCREEN.blurRadius);
            // type a number, Esc clears the focus, which commits it
            click(mRects.get(DURATION));
        });
        wait(() -> mTicks > 5, () -> {
            screen().injectKey(Keyboard.KEY_A, NO_CHAR, KeyEvent.META_CTRL_ON);
            for (char c : "300".toCharArray()) {
                screen().injectKey(Keyboard.KEY_NONE, c);
            }
        });
        wait(() -> mTicks > 5, () -> screen().injectKey(Keyboard.KEY_ESCAPE, NO_CHAR));
        wait(() -> mTicks > 10, () -> {
            log("animation duration after typing: " + mSavedDuration + " -> " +
                    ModernUIConfig.SCREEN.animationDuration + ", screen: " +
                    mc.currentScreen.getClass().getSimpleName());
            // hover the title of a row, its tooltip should show
            Rect r = mRects.get(BLUR_EFFECT);
            screen().injectMouse(r.left - r.width() * 4, r.exactCenterY(), -1, false);
        });
        wait(() -> mTicks > 40, () -> mPendingCapture = "settings_tooltip");
        for (int i = 1; i <= 4; i++) {
            final int tab = i;
            wait(() -> mTicks > 5, () -> click(mRects.get("tab:" + tab)));
            wait(() -> mTicks > 20, () -> mPendingCapture = "settings_tab" + tab);
        }
        // music
        wait(() -> mTicks > 5, () -> query("music:play", "music:progress"));
        wait(() -> mTicks > 5 && mRects.containsKey("music:play"), () -> click(mRects.get("music:play")));
        wait(() -> mTicks > 60, () -> {
            MusicPlayer player = MusicPlayer.INSTANCE;
            log("music after clicking play: track " +
                    (player.getTrack() == null ? null : player.getTrack().getName()) +
                    ", playing " + player.isPlaying() + ", time " + player.getTime());
            mPendingCapture = "settings_music_playing";
        });
        wait(() -> mTicks > 5, () -> click(mRects.get("music:play")));
        wait(() -> mTicks > 10, () -> log("music after clicking pause: playing " + MusicPlayer.INSTANCE.isPlaying()));
        // close, the config should be saved
        wait(() -> mTicks > 5, () -> screen().injectKey(Keyboard.KEY_ESCAPE, NO_CHAR));
        wait(() -> mTicks > 20, () -> {
            log("screen after Esc: " + (mc.currentScreen == null ? null : mc.currentScreen.getClass().getSimpleName()) +
                    ", saved: " + readConfig("animationDuration") + ", " + readConfig("blurRadius") +
                    ", " + readConfig("blurEffect"));
            ModernUIConfig.SCREEN.blurEffect = mSavedBlurEffect;
            ModernUIConfig.SCREEN.blurRadius = mSavedBlurRadius;
            ModernUIConfig.SCREEN.animationDuration = mSavedDuration;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
            log("restored config: " + readConfig("animationDuration") + ", " + readConfig("blurRadius") +
                    ", " + readConfig("blurEffect"));
        });
        // fonts and emoji of framework text
        wait(() -> mTicks > 5, () -> {
            log("framework typeface: " + FrameworkFonts.getFamilyNames());
            mc.displayGuiScreen(new MuiScreen(mc.currentScreen, FrameworkSelfTest::createTextSample));
        });
        wait(() -> mTicks > 40, () -> mPendingCapture = "text");
        wait(() -> mTicks > 5, () -> {
            // the typeface is reloaded without color emoji, and applied to the shown views
            ModernUIConfig.TEXT.colorEmoji = false;
            ModernUIConfig.apply();
        });
        wait(() -> mTicks > 40, () -> {
            log("framework typeface without color emoji: " + FrameworkFonts.getFamilyNames());
            mPendingCapture = "text_no_emoji";
        });
        wait(() -> mTicks > 5, () -> {
            ModernUIConfig.TEXT.colorEmoji = true;
            ModernUIConfig.apply();
        });
        wait(() -> mTicks > 40, () -> {
            log("framework typeface restored: " + FrameworkFonts.getFamilyNames());
            mc.displayGuiScreen(((MuiScreen) mc.currentScreen).getPreviousScreen());
        });
        wait(() -> mTicks > 10, () -> {
            log("finished");
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.gameSettings.saveOptions();
            mc.shutdown();
        });
    }

    private static View createTextSample(icyllis.modernui.core.Context context) {
        icyllis.modernui.widget.LinearLayout layout = new icyllis.modernui.widget.LinearLayout(context);
        layout.setOrientation(icyllis.modernui.widget.LinearLayout.VERTICAL);
        int pad = layout.dp(24);
        layout.setPadding(pad, pad, pad, pad);
        String[] lines = {
                "Modern UI 框架字体与 Emoji",
                "Hello 你好 こんにちは 안녕하세요 " +
                        "مرحبا",
                "😀 👍🏽 ❤️ 🎉 " +
                        "👨‍👩‍👧 🇨🇳 #️⃣",
                "❤ without VS16, © ® 123 #",
        };
        float[] sizes = {24, 18, 28, 18};
        for (int i = 0; i < lines.length; i++) {
            icyllis.modernui.widget.TextView text = new icyllis.modernui.widget.TextView(context);
            text.setText(lines[i]);
            text.setTextSize(sizes[i]);
            text.setTextColor(0xFFFFFFFF);
            layout.addView(text);
        }
        return layout;
    }

    private void wait(BooleanSupplier condition, Runnable action) {
        mSteps.add(new Step(condition, action));
    }

    private static void log(String msg) {
        ModernUI.LOGGER.info(UIManager.MARKER, "Framework test: {}", msg);
    }

    private MuiScreen screen() {
        return (MuiScreen) mc.currentScreen;
    }

    private void click(Rect r) {
        MuiScreen screen = screen();
        screen.injectMouse(r.exactCenterX(), r.exactCenterY(), 0, true);
        screen.injectMouse(r.exactCenterX(), r.exactCenterY(), 0, false);
    }

    private void moveTo(String key, float fraction) {
        Rect r = mRects.get(key);
        screen().injectMouse(r.left + r.width() * fraction, r.exactCenterY(), -1, false);
    }

    private void query(String... keys) {
        UIManager manager = UIManager.getInstance();
        if (manager == null) {
            return;
        }
        manager.post(() -> {
            for (String key : keys) {
                View v = FrameworkSettings.sTestViews.get(key);
                if (v != null) {
                    Rect r = new Rect();
                    v.getGlobalVisibleRect(r);
                    mRects.put(key, r);
                }
            }
        });
    }

    private String readConfig(String name) {
        try {
            File file = new File(mc.gameDir, "config/ModernUI/client.cfg");
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                line = line.trim();
                if (line.contains(":" + name + "=")) {
                    return line;
                }
            }
        } catch (Exception e) {
            return e.toString();
        }
        return name + " not found";
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mStep >= mSteps.size()) {
            return;
        }
        if (UIManager.getInstance() == null) {
            log("failed, the framework is not available");
            mStep = mSteps.size();
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.shutdown();
            return;
        }
        mTicks++;
        Step step = mSteps.get(mStep);
        if (step.condition().getAsBoolean()) {
            mStep++;
            mTicks = 0;
            try {
                step.action().run();
            } catch (Throwable t) {
                ModernUI.LOGGER.error(UIManager.MARKER, "Framework test step {} failed", mStep, t);
            }
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && mPendingCapture != null) {
            String name = mPendingCapture;
            mPendingCapture = null;
            ScreenShotHelper.saveScreenshot(mc.gameDir, "modernui_framework_" + name + ".png",
                    mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            log("captured " + name);
        }
    }
}
