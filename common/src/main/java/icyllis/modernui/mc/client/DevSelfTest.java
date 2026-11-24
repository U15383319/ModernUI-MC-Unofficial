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
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.client.ui.CenterScreen;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;

import icyllis.modernui.mc.client.music.MusicPlayer;
import net.minecraft.util.ResourceLocation;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.SoundCategory;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiOptionsRowList;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Development only. Enabled by {@code -Dmodernui.dev.selfTest=true}: creates a flat test world,
 * goes through a list of scenes (menus, chat, tooltips, world text, debug screen, GUI scales),
 * saves screenshots to {@code screenshots/} and then quits the game.
 */
public final class DevSelfTest {

    /**
     * A step runs its action once its condition is met, then the next step starts.
     */
    private static final class Step {

        final BooleanSupplier condition;
        final Runnable action;

        Step(BooleanSupplier condition, Runnable action) {
            this.condition = condition;
            this.action = action;
        }
    }

    private final List<Step> mSteps = new ArrayList<>();
    private int mStep;
    private int mTicks;
    private String mPendingCapture;
    private boolean mDrawTooltips;

    private boolean mSavedBlurEffect;
    private int mSavedBlurRadius;
    private String[] mSavedBackgroundColor;
    private WindowModeHandler.WindowMode mSavedWindowMode;

    private boolean mPauseOnLostFocus;
    private float mMasterVolume = 1;

    public static void registerIfEnabled() {
        if (Boolean.getBoolean("modernui.dev.selfTest")) {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Modern UI self test enabled");
            DevSelfTest test = new DevSelfTest();
            // run in background: don't open the pause menu when the window is not focused, and be silent,
            // the original options are restored before quitting
            final GameSettings options = Minecraft.getMinecraft().gameSettings;
            test.mPauseOnLostFocus = options.pauseOnLostFocus;
            test.mMasterVolume = options.getSoundLevel(SoundCategory.MASTER);
            options.pauseOnLostFocus = false;
            options.setSoundLevel(SoundCategory.MASTER, 0);
            MinecraftForge.EVENT_BUS.register(test);
        }
    }

    private DevSelfTest() {
        final Minecraft mc = Minecraft.getMinecraft();
        // main menu
        step(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 40, () -> {
            prepareMusicFiles();
            capture("menu");
        });
        // the settings center over the main menu, there's no world to blur
        step(this::idle, () -> mc.displayGuiScreen(new CenterScreen(mc.currentScreen)));
        step(() -> mTicks > 20, () -> capture("center_menu"));
        step(this::idle, () -> typeKeys("", Keyboard.KEY_ESCAPE));
        step(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 5, () -> {
        });
        step(this::idle, () -> {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: launching test world");
            mc.launchIntegratedServer("modernui_selftest", "Modern UI Self Test",
                    new WorldSettings(1234L, GameType.SURVIVAL, false, false, WorldType.FLAT));
        });
        // chat
        step(() -> mc.player != null && mc.world != null && mc.currentScreen == null && mTicks > 60,
                this::printChat);
        step(() -> mTicks > 10, () -> capture("hud"));
        // emoji shortcodes while typing in chat, then backspace should delete the whole flag
        step(this::idle, () -> mc.displayGuiScreen(new GuiChat()));
        step(() -> mTicks > 5, () -> {
            typeKeys("Hi :smile: :thumbsup: :heart: :tada:");
            logChatInput("after typing");
        });
        step(() -> mTicks > 5, () -> capture("chat_input"));
        step(this::idle, () -> {
            // the last emoji is a surrogate pair, one backspace should delete it entirely
            typeKeys("", Keyboard.KEY_BACK);
            logChatInput("after backspace");
        });
        step(() -> mTicks > 5, () -> capture("chat_input_backspace"));
        step(this::idle, () -> mc.displayGuiScreen(null));
        // tooltips
        step(this::idle, () -> {
            mDrawTooltips = true;
            mc.displayGuiScreen(new GuiInventory(mc.player));
        });
        // wait for the fade-in animation
        step(() -> mTicks > 30, () -> capture("inventory"));
        step(this::idle, () -> {
            mDrawTooltips = false;
            mc.displayGuiScreen(new GuiIngameMenu());
        });
        step(() -> mTicks > 30, () -> capture("pause"));
        // video settings with the GUI scale slider
        step(this::idle, () -> mc.displayGuiScreen(new GuiVideoSettings(new GuiIngameMenu(), mc.gameSettings)));
        step(() -> mTicks > 30, () -> capture("video"));
        // drag the slider to GUI scale 1, the screen should re-layout
        step(this::idle, () -> dragGuiScaleSlider(1));
        step(() -> mTicks > 10, () -> capture("video_scale1"));
        step(this::idle, () -> {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: GUI scale after dragging: {}",
                    mc.gameSettings.guiScale);
            mc.gameSettings.guiScale = 0;
        });
        // the settings center
        step(this::idle, () -> {
            final ModernUIConfig.Screen s = ModernUIConfig.SCREEN;
            mSavedBlurEffect = s.blurEffect;
            mSavedBlurRadius = s.blurRadius;
            mSavedBackgroundColor = s.backgroundColor.clone();
            mc.displayGuiScreen(new CenterScreen(null));
        });
        step(() -> mTicks > 20, () -> capture("center_screen"));
        step(this::idle, () -> {
            // option 3 of the screen tab is the blur effect switch
            float[] b = center().getOptionBoundsForTest(3);
            boolean before = ModernUIConfig.SCREEN.blurEffect;
            mouse("click", (int) ((b[0] + b[2]) / 2), (int) ((b[1] + b[3]) / 2));
            mouse("release", (int) ((b[0] + b[2]) / 2), (int) ((b[1] + b[3]) / 2));
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: blur effect switch {} -> {}",
                    before, ModernUIConfig.SCREEN.blurEffect);
            // option 5 is blur radius (2..18), drag from 25% to 75%
            b = center().getOptionBoundsForTest(5);
            int cy = (int) ((b[1] + b[3]) / 2);
            mouse("click", (int) (b[4] + (b[5] - b[4]) * 0.25f), cy);
            mouse("drag", (int) (b[4] + (b[5] - b[4]) * 0.75f), cy);
            mouse("release", (int) (b[4] + (b[5] - b[4]) * 0.75f), cy);
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: blur radius after dragging: {}",
                    ModernUIConfig.SCREEN.blurRadius);
            // option 2 is background color, type a new color
            b = center().getOptionBoundsForTest(2);
            mouse("click", (int) (b[6] + 4), (int) ((b[1] + b[3]) / 2));
            for (int i = 0; i < 20; i++) {
                typeKeys("", Keyboard.KEY_BACK);
                typeKeys("", Keyboard.KEY_DELETE);
            }
            typeKeys("#60102040, #90000000");
            typeKeys("", Keyboard.KEY_RETURN);
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: background color after typing: {}",
                    String.join(", ", ModernUIConfig.SCREEN.backgroundColor));
        });
        step(() -> mTicks > 10, () -> capture("center_screen_changed"));
        step(this::idle, () -> center().selectTabForTest(1));
        step(() -> mTicks > 10, () -> capture("center_tooltip"));
        step(this::idle, () -> center().selectTabForTest(2));
        step(() -> mTicks > 10, () -> capture("center_text"));
        step(this::idle, () -> center().selectTabForTest(3));
        step(() -> mTicks > 10, () -> capture("center_general"));
        // music player, the playlist is sorted: selftest_menu1.ogg, selftest_sweep.wav
        step(this::idle, () -> center().selectTabForTest(4));
        step(() -> mTicks > 10, () -> {
            float[] c = center().getMusicControlsForTest();
            if (c != null) {
                // play
                mouse("click", (int) c[0], (int) c[1]);
                mouse("release", (int) c[0], (int) c[1]);
            }
        });
        step(() -> mTicks > 60, () -> {
            logMusic("after playing 3 seconds");
            capture("music_playing");
        });
        step(this::idle, () -> {
            float[] c = center().getMusicControlsForTest();
            if (c != null) {
                // seek to 50%
                int x = (int) (c[2] + (c[3] - c[2]) * 0.5f);
                mouse("click", x, (int) c[4]);
                mouse("release", x, (int) c[4]);
            }
        });
        step(() -> mTicks > 20, () -> logMusic("after seeking to 50%"));
        step(this::idle, () -> {
            float[] c = center().getMusicControlsForTest();
            if (c != null) {
                // next track
                mouse("click", (int) c[0] + 32, (int) c[1]);
                mouse("release", (int) c[0] + 32, (int) c[1]);
            }
        });
        step(() -> mTicks > 40, () -> {
            logMusic("after next track");
            capture("music_wav");
        });
        step(this::idle, () -> {
            float[] c = center().getMusicControlsForTest();
            if (c != null) {
                // pause
                mouse("click", (int) c[0], (int) c[1]);
                mouse("release", (int) c[0], (int) c[1]);
            }
        });
        step(() -> mTicks > 10, () -> {
            logMusic("after pause");
            MusicPlayer.INSTANCE.stop();
        });
        step(this::idle, () -> {
            // close with escape, the config should be saved
            typeKeys("", Keyboard.KEY_ESCAPE);
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: screen after escape: {}, saved config: {}",
                    mc.currentScreen, readConfigLine("blurRadius"));
            // restore
            final ModernUIConfig.Screen s = ModernUIConfig.SCREEN;
            s.blurEffect = mSavedBlurEffect;
            s.blurRadius = mSavedBlurRadius;
            s.backgroundColor = mSavedBackgroundColor;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: restored config: {}", readConfigLine("blurRadius"));
        });
        // world text
        step(this::idle, () -> {
            mc.displayGuiScreen(null);
            setupWorldText();
        });
        step(() -> mTicks > 40, () -> capture("world"));
        // the same scene with vanilla font renderer, for comparison
        step(this::idle, () -> TextLayoutEngine.sEnabled = false);
        step(() -> mTicks > 2, () -> capture("world_vanilla"));
        step(this::idle, () -> TextLayoutEngine.sEnabled = true);
        // debug screen, the strings change every frame
        step(this::idle, () -> mc.gameSettings.showDebugInfo = true);
        step(() -> mTicks > 20, () -> capture("debug"));
        // higher resolution, GUI scale 4
        step(this::idle, () -> {
            mc.gameSettings.showDebugInfo = false;
            resizeWindow(1920, 1080);
            mc.gameSettings.guiScale = 4;
        });
        step(() -> mTicks > 20, () -> capture("world_scale4"));
        // GUI scale 1
        step(this::idle, () -> mc.gameSettings.guiScale = 1);
        step(() -> mTicks > 20, () -> capture("world_scale1"));
        // window modes, the window is checked from outside during each "checking window" pause
        step(this::idle, () -> {
            mc.gameSettings.guiScale = 0;
            resizeWindow(854, 480);
            mSavedWindowMode = ModernUIConfig.SCREEN.windowMode;
            mc.displayGuiScreen(new CenterScreen(null));
        });
        step(() -> mTicks > 10, () -> {
            // option 8 of the screen tab is window mode, open the dropdown
            float[] b = center().getOptionBoundsForTest(8);
            mouse("click", (int) (b[6] + 10), (int) ((b[1] + b[3]) / 2));
        });
        step(() -> mTicks > 5, () -> capture("center_dropdown"));
        step(this::idle, () -> {
            // choose windowed borderless
            float[] item = center().getPopupItemCenterForTest(
                    java.util.Arrays.asList(WindowModeHandler.getSupportedModes())
                            .indexOf(WindowModeHandler.WindowMode.WINDOWED_BORDERLESS));
            if (item != null) {
                mouse("click", (int) item[0], (int) item[1]);
            }
            logWindow("WINDOWED_BORDERLESS");
        });
        step(() -> mTicks > 60, () -> {
            ModernUIConfig.SCREEN.windowMode = WindowModeHandler.WindowMode.FULLSCREEN_BORDERLESS;
            ModernUIConfig.apply();
            logWindow("FULLSCREEN_BORDERLESS");
        });
        step(() -> mTicks > 60, () -> capture("fullscreen_borderless"));
        step(this::idle, () -> {
            // F11 should go back to a decorated window
            mc.toggleFullscreen();
            logWindow("F11");
        });
        step(() -> mTicks > 60, () -> {
            // decorated maximized, only supported with SDL (Cleanroom)
            if (java.util.Arrays.asList(WindowModeHandler.getSupportedModes())
                    .contains(WindowModeHandler.WindowMode.MAXIMIZED)) {
                ModernUIConfig.SCREEN.windowMode = WindowModeHandler.WindowMode.MAXIMIZED;
                ModernUIConfig.apply();
                logWindow("MAXIMIZED");
            }
        });
        step(() -> mTicks > 60, () -> {
            ModernUIConfig.SCREEN.windowMode = mSavedWindowMode;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
            mc.displayGuiScreen(null);
            logWindow("restored " + mSavedWindowMode);
        });
        step(() -> mTicks > 10, () -> {
        });
        step(this::idle, () -> {
            mc.gameSettings.guiScale = 0;
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.gameSettings.saveOptions();
            ModernUI.LOGGER.info(ModernUI.MARKER,
                    "Self test: finished, layout cache: {}, glyph atlases: {}, shutting down",
                    TextLayoutEngine.INSTANCE.getCacheSize(), TextLayoutEngine.INSTANCE.getAtlasCount());
            mc.shutdown();
        });
    }

    private void step(BooleanSupplier condition, Runnable action) {
        mSteps.add(new Step(condition, action));
    }

    private boolean idle() {
        return mPendingCapture == null;
    }

    private void capture(String name) {
        mPendingCapture = "modernui_selftest_" + name + ".png";
    }

    private void printChat() {
        GuiNewChat chat = Minecraft.getMinecraft().ingameGUI.getChatGUI();
        chat.printChatMessage(new TextComponentString(
                "§aGreen §lBold§r §nUnderline§r §mStrike§r " +
                        "§oItalic§r §cRed §kObfuscated§r End"));
        chat.printChatMessage(new TextComponentString(
                "中文测试 Chinese, 日本語, " +
                        "العربية Arabic, " +
                        "Àéîõü Αβγ Жизнь"));
        chat.printChatMessage(new TextComponentString(
                "The quick brown fox jumps over the lazy dog. 0123456789 " +
                        "This line is long enough to be wrapped by the chat width, " +
                        "so we can check the line breaking of the text engine."));
        chat.printChatMessage(new TextComponentString(
                "§e中文换行测试：这是一段没有空格" +
                        "的中文句子，它应该在字与字之间" +
                        "换行，并且逗号、句号不会出现在" +
                        "行首。Mixed 中英文 text 混排也应该正常" +
                        "断行。"));
        // smile, thumbs up with skin tone, family (ZWJ), flag of China, heart with VS16, heart without VS16,
        // keycap #, digit 1, copyright with VS16, copyright without VS16, emoji with color code
        chat.printChatMessage(new TextComponentString("Emoji: " +
                cps(0x1F600) + " " + cps(0x1F44D, 0x1F3FD) + " " +
                cps(0x1F468, 0x200D, 0x1F469, 0x200D, 0x1F467) + " " + cps(0x1F1E8, 0x1F1F3) + " " +
                cps(0x2764, 0xFE0F) + " " + cps(0x2764) + " " + cps(0x23, 0xFE0F, 0x20E3) + " 1 " +
                cps(0xA9, 0xFE0F) + " " + cps(0xA9) + " §c" + cps(0x1F525) + "Red§r end"));
        StringBuilder many = new StringBuilder("§bMany emoji:");
        for (int i = 0; i < 40; i++) {
            many.append(cps(0x1F600 + i));
        }
        chat.printChatMessage(new TextComponentString(many.toString()));
    }

    /**
     * Copies a vanilla music track and generates a WAV sweep into the music folder.
     */
    private static void prepareMusicFiles() {
        File folder = MusicPlayer.getMusicFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            return;
        }
        File ogg = new File(folder, "selftest_menu1.ogg");
        if (!ogg.exists()) {
            try (InputStream in = Minecraft.getMinecraft().getResourceManager()
                    .getResource(new ResourceLocation("sounds/music/menu/menu1.ogg")).getInputStream()) {
                Files.copy(in, ogg.toPath());
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to copy music", e);
            }
        }
        File wav = new File(folder, "selftest_sweep.wav");
        if (!wav.exists()) {
            // 5 seconds, 200 Hz to 4000 Hz sine sweep, 44.1 kHz mono 16-bit
            int rate = 44100;
            int frames = rate * 5;
            byte[] data = new byte[frames * 2];
            double phase = 0;
            for (int i = 0; i < frames; i++) {
                double f = 200 + (4000 - 200) * i / (double) frames;
                phase += 2 * Math.PI * f / rate;
                int s = (int) (Math.sin(phase) * 0.5 * 32767);
                data[i * 2] = (byte) s;
                data[i * 2 + 1] = (byte) (s >> 8);
            }
            AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
            try (AudioInputStream stream = new AudioInputStream(new ByteArrayInputStream(data), format, frames)) {
                AudioSystem.write(stream, AudioFileFormat.Type.WAVE, wav);
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to write wav", e);
            }
        }
    }

    private static void logMusic(String when) {
        MusicPlayer player = MusicPlayer.INSTANCE;
        File track = player.getTrack();
        ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: music {}: track {}, playing {}, time {}/{}, error {}",
                when, track != null ? track.getName() : null, player.isPlaying(),
                String.format("%.2f", player.getTime()), String.format("%.2f", player.getLength()),
                player.getError());
    }

    private static void logWindow(String when) {
        ModernUI.LOGGER.info(ModernUI.MARKER,
                "Self test: checking window {}: display {}x{} at ({}, {}), minecraft {}x{}, fullscreen: {}, " +
                        "undecorated: {}, desktop {}x{}",
                when, Display.getWidth(), Display.getHeight(), Display.getX(), Display.getY(),
                Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight,
                Minecraft.getMinecraft().isFullScreen(), WindowModeHandler.isUndecorated(),
                Display.getDesktopDisplayMode().getWidth(), Display.getDesktopDisplayMode().getHeight());
    }

    private static CenterScreen center() {
        return (CenterScreen) Minecraft.getMinecraft().currentScreen;
    }

    /**
     * Sends a mouse event to the current screen through its protected methods, without moving the cursor.
     */
    private static void mouse(String action, int x, int y) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null) {
            return;
        }
        try {
            switch (action) {
                case "click":
                    ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_73864_a",
                            void.class, int.class, int.class, int.class).invoke(mc.currentScreen, x, y, 0);
                    break;
                case "drag":
                    ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_146273_a",
                            void.class, int.class, int.class, int.class, long.class)
                            .invoke(mc.currentScreen, x, y, 0, 100L);
                    break;
                default:
                    ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_146286_b",
                            void.class, int.class, int.class, int.class).invoke(mc.currentScreen, x, y, 0);
                    break;
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to send mouse event", e);
        }
    }

    private static String readConfigLine(String key) {
        File file = new File(Minecraft.getMinecraft().gameDir, "config/ModernUI/client.cfg");
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                if (line.contains(key)) {
                    return line.trim();
                }
            }
        } catch (Exception e) {
            return e.toString();
        }
        return "<missing>";
    }

    private static String cps(int... codePoints) {
        return new String(codePoints, 0, codePoints.length);
    }

    /**
     * Logs the chat input text as code points.
     */
    private static void logChatInput(String when) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiChat)) {
            return;
        }
        try {
            for (Field field : GuiChat.class.getDeclaredFields()) {
                if (field.getType() == GuiTextField.class) {
                    field.setAccessible(true);
                    String text = ((GuiTextField) field.get(mc.currentScreen)).getText();
                    StringBuilder sb = new StringBuilder();
                    text.codePoints().forEach(cp -> sb.append(cp < 0x80 ? String.valueOf((char) cp)
                            : String.format("<U+%04X>", cp)));
                    ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: chat input {}: {}", when, sb);
                }
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to read chat input", e);
        }
    }

    /**
     * Types text into the current screen through its keyTyped method, like a player.
     */
    private static void typeKeys(String text, int... extraKeyCodes) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null) {
            return;
        }
        try {
            Method keyTyped = ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_73869_a",
                    void.class, char.class, int.class);
            for (int i = 0; i < text.length(); i++) {
                keyTyped.invoke(mc.currentScreen, text.charAt(i), 0);
            }
            for (int keyCode : extraKeyCodes) {
                keyTyped.invoke(mc.currentScreen, (char) 0, keyCode);
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to type keys", e);
        }
    }

    /**
     * Places two signs and an armor stand with a name tag in front of the player.
     */
    private static void setupWorldText() {
        final Minecraft mc = Minecraft.getMinecraft();
        final IntegratedServer server = mc.getIntegratedServer();
        if (server == null || mc.player == null) {
            return;
        }
        final BlockPos feet = new BlockPos(mc.player);
        // look south (+Z), slightly down
        mc.player.rotationYaw = 0;
        mc.player.rotationPitch = 12;
        mc.player.prevRotationYaw = 0;
        mc.player.prevRotationPitch = 12;
        server.addScheduledTask(() -> {
            WorldServer world = server.getWorld(0);
            // rotation 8 means the text faces north, towards the player
            IBlockState sign = Blocks.STANDING_SIGN.getDefaultState()
                    .withProperty(BlockStandingSign.ROTATION, 8);
            placeSign(world, feet.add(-1, 0, 3), sign,
                    "§lModern UI", "§cRed §9Blue", "§nUnderline§r §oItalic",
                    "1.12.2 Retro");
            placeSign(world, feet.add(1, 0, 3), sign,
                    "中文告示牌", "日本語テスト",
                    "العربية", "Жизнь αβγ");
            EntityArmorStand stand = new EntityArmorStand(world,
                    feet.getX() + 0.5, feet.getY(), feet.getZ() + 6.5);
            stand.setCustomNameTag("§bModern UI §f名牌 Name Tag");
            stand.setAlwaysRenderNameTag(true);
            world.spawnEntity(stand);
        });
    }

    private static void placeSign(WorldServer world, BlockPos pos, IBlockState state, String... lines) {
        world.setBlockState(pos, state, 3);
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntitySign) {
            TileEntitySign sign = (TileEntitySign) te;
            for (int i = 0; i < 4 && i < lines.length; i++) {
                sign.signText[i] = new TextComponentString(lines[i]);
            }
            sign.markDirty();
            world.notifyBlockUpdate(pos, state, state, 3);
        }
    }

    /**
     * Finds the GUI scale slider in the current video settings screen by reflection (by type, so it
     * works in both deobfuscated and obfuscated environments), and clicks it at the given value.
     */
    private static void dragGuiScaleSlider(int value) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiVideoSettings)) {
            return;
        }
        try {
            GuiScreen screen = mc.currentScreen;
            GuiOptionsRowList list = null;
            for (Field field : GuiVideoSettings.class.getDeclaredFields()) {
                if (GuiListExtended.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    Object fieldValue = field.get(screen);
                    if (fieldValue instanceof GuiOptionsRowList) {
                        list = (GuiOptionsRowList) fieldValue;
                    }
                }
            }
            GuiScaleSlider slider = null;
            for (int i = 0; list != null && slider == null; i++) {
                GuiOptionsRowList.Row row;
                try {
                    row = list.getListEntry(i);
                } catch (IndexOutOfBoundsException e) {
                    break;
                }
                for (Field field : GuiOptionsRowList.Row.class.getDeclaredFields()) {
                    if (field.getType() == GuiButton.class) {
                        field.setAccessible(true);
                        Object button = field.get(row);
                        if (button instanceof GuiScaleSlider) {
                            slider = (GuiScaleSlider) button;
                        }
                    }
                }
            }
            if (slider == null) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: GUI scale slider not found");
                return;
            }
            int max = GuiScaleSlider.computeMaxScale(mc);
            int mouseX = slider.x + 4 + Math.round((slider.width - 8) * (float) value / max);
            int mouseY = slider.y + slider.height / 2;
            Method clicked = ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_73864_a",
                    void.class, int.class, int.class, int.class);
            Method released = ObfuscationReflectionHelper.findMethod(GuiScreen.class, "func_146286_b",
                    void.class, int.class, int.class, int.class);
            clicked.invoke(screen, mouseX, mouseY, 0);
            released.invoke(screen, mouseX, mouseY, 0);
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to drag GUI scale slider", e);
        }
    }

    private static void resizeWindow(int width, int height) {
        try {
            Display.setDisplayMode(new DisplayMode(width, height));
            Minecraft.getMinecraft().resize(width, height);
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test: failed to resize window", e);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mStep >= mSteps.size()) {
            return;
        }
        mTicks++;
        Step step = mSteps.get(mStep);
        if (step.condition.getAsBoolean()) {
            step.action.run();
            mStep++;
            mTicks = 0;
        }
    }

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        GuiScreen screen = event.getGui();
        if (!(screen instanceof GuiInventory) || !mDrawTooltips) {
            return;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.addEnchantment(Enchantments.SHARPNESS, 3);
        ItemStack[] stacks = {
                sword,
                new ItemStack(Items.GOLDEN_APPLE, 1, 1),
                new ItemStack(Blocks.DRAGON_EGG),
                new ItemStack(Blocks.STONE),
        };
        int[][] positions = {
                {8, 30}, {8, 130}, {screen.width - 150, 30}, {screen.width - 150, 130}
        };
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            List<String> lines = screen.getItemToolTip(stack);
            GuiUtils.preItemToolTip(stack);
            GuiUtils.drawHoveringText(stack, lines, positions[i][0], positions[i][1],
                    screen.width, screen.height, -1, mc.fontRenderer);
            GuiUtils.postItemToolTip();
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && mPendingCapture != null) {
            final Minecraft mc = Minecraft.getMinecraft();
            ScreenShotHelper.saveScreenshot(mc.gameDir, mPendingCapture,
                    mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: saved {}", mPendingCapture);
            mPendingCapture = null;
        }
    }
}
