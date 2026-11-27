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

import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.mc.ContainerDrawHelper;
import icyllis.modernui.mc.ContainerMenuView;
import icyllis.modernui.mc.MinecraftSurfaceView;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.mc.SimpleScreen;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.OptiFineIntegration;
import icyllis.modernui.mc.client.TooltipRenderer;
import icyllis.modernui.mc.client.music.MusicPlayer;
import icyllis.modernui.mc.text.ModernTextEngine;
import icyllis.modernui.mc.ui.CenterFragment2;
import icyllis.modernui.mc.ui.ThemeControl;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import icyllis.modernui.widget.ViewPager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.GuiModList;
import net.minecraftforge.fml.client.config.GuiUtils;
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
 * Development only. Enabled by {@code -Dmodernui.dev.frameworkTest=true}: opens the Fragment-based
 * settings center, exercises switches/sliders/inputs/nav tabs/music, saves screenshots, restores
 * config, and quits.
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

    private final boolean mSavedBlurEffect;
    private final int mSavedBlurRadius;
    private final int mSavedDuration;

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

        wait(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 40,
                () -> mc.displayGuiScreen(new GuiModList(mc.currentScreen)));
        wait(() -> mTicks > 20, () -> {
            log("mod list opened: " + mc.currentScreen.getClass().getSimpleName());
            mc.displayGuiScreen(new GuiMainMenu());
        });

        // Open Modern UI Center (with previousScreen -> starts on Preferences tab)
        wait(() -> mTicks > 10, () -> {
            mc.displayGuiScreen(ModernUI.createSettingsScreen(mc.currentScreen));
            log("settings screen: " + mc.currentScreen.getClass().getSimpleName());
        });
        wait(() -> mTicks > 40, () -> {
            mPendingCapture = "settings";
            query(BLUR_EFFECT, BLUR_RADIUS, DURATION,
                    "nav:dashboard", "nav:preferences", "nav:advanced", "nav:music");
        });
        wait(() -> mTicks > 5 && mRects.containsKey(BLUR_EFFECT), () -> {
            log("rects: " + mRects);
            click(mRects.get(BLUR_EFFECT));
        });
        wait(() -> mTicks > 10, () -> {
            log("blur effect after click: " + mSavedBlurEffect + " -> " + ModernUIConfig.SCREEN.blurEffect);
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
            log("blur radius after drag: " + mSavedBlurRadius + " -> " + ModernUIConfig.SCREEN.blurRadius);
            click(mRects.get(DURATION));
        });
        wait(() -> mTicks > 5, () -> {
            UIManager mgr = UIManager.getInstanceOrNull();
            if (mgr != null) {
                mgr.post(() -> {
                    View f = mgr.getDecorView() != null ? mgr.getDecorView().findFocus() : null;
                    log("focus after clicking duration: " + (f == null ? "null" : f.getClass().getSimpleName() + "@" + Integer.toHexString(f.getId())));
                });
            }
            screen().injectKey(Keyboard.KEY_A, NO_CHAR, KeyEvent.META_CTRL_ON);
            for (char c : "300".toCharArray()) {
                screen().injectKey(Keyboard.KEY_NONE, c);
            }
        });
        wait(() -> mTicks > 5, () -> screen().injectKey(Keyboard.KEY_ESCAPE, NO_CHAR));
        wait(() -> mTicks > 10, () -> {
            log("animation duration after type: " + mSavedDuration + " -> " +
                    ModernUIConfig.SCREEN.animationDuration + ", currentScreen=" +
                    (mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
            // Right-click blurEffect row to verify ContextMenu ("Reset to Default")
            Rect r = mRects.get(BLUR_EFFECT);
            if (r != null && mc.currentScreen instanceof SimpleScreen) {
                rightClick(r.left - 40f, r.exactCenterY());
            }
        });
        wait(() -> mTicks > 10, () -> mPendingCapture = "context_menu");
        wait(() -> mTicks > 3, () -> {
            // Dismiss context menu by clicking an empty area instead of Escape
            if (mc.currentScreen instanceof SimpleScreen) {
                SimpleScreen s = screen();
                s.injectMouse(100f, 100f, 0, true);
                s.injectMouse(100f, 100f, 0, false);
            }
        });

        // Cycle through all 5 Preferences tabs: View (1), Font (2), Extension (3), Text (4)
        wait(() -> mTicks > 6, () -> selectPrefsPage(1));
        wait(() -> mTicks > 20, () -> mPendingCapture = "pref_view");
        wait(() -> mTicks > 3, () -> selectPrefsPage(2));
        wait(() -> mTicks > 20, () -> {
            mPendingCapture = "pref_font";
            performViewClick("pref:font_accordion");
        });
        wait(() -> mTicks > 25, () -> mPendingCapture = "pref_font_open");
        wait(() -> mTicks > 3, () -> selectPrefsPage(3));
        wait(() -> mTicks > 20, () -> mPendingCapture = "pref_ext");
        wait(() -> mTicks > 3, () -> {
            performViewClick("pref:tooltip_accordion");
        });
        wait(() -> mTicks > 15, () -> scrollCurrentPrefsPage(1100));
        wait(() -> mTicks > 15, () -> mPendingCapture = "pref_ext_tooltip");
        wait(() -> mTicks > 3, () -> selectPrefsPage(4));
        wait(() -> mTicks > 20, () -> mPendingCapture = "pref_text");

        // Switch through main nav rail tabs: Dashboard, Advanced, Music
        wait(() -> mTicks > 3, () -> click(mRects.get("nav:dashboard")));
        wait(() -> mTicks > 25, () -> mPendingCapture = "dashboard");
        wait(() -> mTicks > 3, () -> click(mRects.get("nav:advanced")));
        wait(() -> mTicks > 25, () -> mPendingCapture = "advanced");
        wait(() -> mTicks > 3, () -> click(mRects.get("nav:music")));
        wait(() -> mTicks > 25, () -> {
            mPendingCapture = "music";
            query("music:play");
        });
        wait(() -> mTicks > 5 && mRects.containsKey("music:play"), () -> click(mRects.get("music:play")));
        wait(() -> mTicks > 40, () -> {
            MusicPlayer player = MusicPlayer.INSTANCE;
            log("music after play: track=" + player.getTrack() + ", playing=" + player.isPlaying());
            mPendingCapture = "music_playing";
        });
        wait(() -> mTicks > 3, () -> click(mRects.get("music:play")));
        wait(() -> mTicks > 5, () -> {
            if (mc.currentScreen instanceof SimpleScreen) {
                screen().injectKey(Keyboard.KEY_ESCAPE, NO_CHAR);
            }
        });
        wait(() -> mTicks > 20, () -> {
            log("screen after Esc: " + (mc.currentScreen == null ? null : mc.currentScreen.getClass().getSimpleName()) +
                    ", saved: " + readConfig("animationDuration") + ", " + readConfig("blurRadius") +
                    ", " + readConfig("blurEffect"));
            ModernUIConfig.SCREEN.blurEffect = mSavedBlurEffect;
            ModernUIConfig.SCREEN.blurRadius = mSavedBlurRadius;
            ModernUIConfig.SCREEN.animationDuration = mSavedDuration;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
        });
        wait(() -> mTicks > 5, () -> {
            log("framework typeface: " + FrameworkFonts.getFamilyNames());
            mc.displayGuiScreen(MuiModApi.get().createScreen(new TextSampleFragment(), null, mc.currentScreen));
        });
        wait(() -> mTicks > 30, () -> mPendingCapture = "text");
        wait(() -> mTicks > 5, () -> {
            if (mc.currentScreen instanceof SimpleScreen s) {
                mc.displayGuiScreen(s.getPreviousScreen());
            }
        });
        // Verify Cleanroom ModernTextEngine via Minecraft's FontRenderer (2D, scaled, SDF, outline, BitmapFont, wrap)
        wait(() -> mTicks > 5, () -> mc.displayGuiScreen(new TextEngineTestScreen()));
        wait(() -> mTicks > 15, () -> {
            mPendingCapture = "mc_text_engine";
            var sw = new java.io.StringWriter();
            ModernTextEngine.getInstance().onDebugDump(new java.io.PrintWriter(sw));
            log("text engine dump:\n" + sw);
        });
        // Verify Block 3: tall rarity-adaptive tooltip + smooth arrow-key scrolling + radial blur shader compile
        wait(() -> mTicks > 5, () -> mc.displayGuiScreen(new TooltipTestScreen()));
        wait(() -> mTicks > 10, () -> {
            log("tooltip top scroll=" + TooltipRenderer.INSTANCE.getScroll());
            mPendingCapture = "tooltip_top";
        });
        wait(() -> mTicks > 3, () -> TooltipRenderer.INSTANCE.updateArrowMovement(3));
        wait(() -> mTicks > 15, () -> {
            log("tooltip scrolled offset=" + TooltipRenderer.INSTANCE.getScroll());
            mPendingCapture = "tooltip_scrolled";
            boolean on = BlurHandler.INSTANCE.toggleRadialBlur();
            boolean activeOn = BlurHandler.INSTANCE.isRadialBlurActive();
            boolean off = BlurHandler.INSTANCE.toggleRadialBlur();
            boolean activeOff = BlurHandler.INSTANCE.isRadialBlurActive();
            log("radial blur toggle: on=" + on + "/" + activeOn + ", off=" + off + "/" + activeOff +
                    ", optifine=" + OptiFineIntegration.isOptiFineLoaded() +
                    ", shaderPack=" + OptiFineIntegration.isShaderPackLoaded());
        });
        wait(() -> mTicks > 5, () -> mc.displayGuiScreen(
                MuiModApi.get().createScreen(new ContainerHelperTestFragment(), null, new GuiMainMenu())));
        wait(() -> mTicks > 25, () -> mPendingCapture = "container_helper");
        wait(() -> mTicks > 5, () -> mc.displayGuiScreen(new GuiMainMenu()));
        wait(() -> mTicks > 10, () -> {
            log("finished");
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.gameSettings.saveOptions();
            mc.shutdown();
        });
    }

    public static final class TextSampleFragment extends Fragment {
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable DataSet savedInstanceState) {
            LinearLayout layout = new LinearLayout(requireContext());
            layout.setOrientation(LinearLayout.VERTICAL);
            int pad = layout.dp(24);
            layout.setPadding(pad, pad, pad, pad);
            String[] lines = {
                    "Modern UI 框架字体与 Emoji",
                    "Hello 你好 こんにちは 안녕하세요 مرحبا",
                    "😀 👍🏽 ❤️ 🎉 👨‍👩‍👧 #️⃣",
                    "❤ without VS16, © ® 123 #",
            };
            float[] sizes = {24, 18, 28, 18};
            for (int i = 0; i < lines.length; i++) {
                TextView text = new TextView(requireContext());
                text.setText(lines[i]);
                text.setTextSize(sizes[i]);
                text.setTextColor(0xFFFFFFFF);
                layout.addView(text);
            }
            return layout;
        }
    }

    /**
     * Exercises Minecraft's {@code fontRenderer} backed by {@link ModernTextEngine}:
     * normal 1x, RTL Bidi, CJK, Color Emoji, scaled 2D, rotated/3D SDF fill, SDF outline,
     * VanillaBitmapFont (KEEP_ASCII), and Unicode line wrapping.
     */
    private static final class TextEngineTestScreen extends GuiScreen {

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawRect(0, 0, width, height, 0xFF14161A);
            var fr = mc.fontRenderer;
            int x = 14;
            int y = 10;

            fr.drawStringWithShadow("§b§lModern Text Engine (Cleanroom 1.12.2) §r— 1x GUI", x, y, 0xFFFFFFFF);
            y += 14;
            fr.drawStringWithShadow(
                    "CJK: 中文 日本語 한국어 | RTL: مرحبا بالعالم 123 | Emoji: 😀 👍🏽 ❤️ 🎉",
                    x, y, 0xFFEAEAEA);
            y += 14;
            fr.drawStringWithShadow(
                    "Styles: §a§lBold §b§oItalic §e§nUnderline §c§mStrikethrough §d§kObfuscated§r Normal",
                    x, y, 0xFFFFFFFF);
            y += 16;

            // Uniform scaled 2D text (computeDeviceFontSize + auto SDF)
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(0.65f, 0.65f, 1f);
            fr.drawStringWithShadow("0.65x Micro GUI Text (HEI/Stack Count: 64x, 128.5k)", 0, 0, 0xFFCCCCCC);
            GlStateManager.popMatrix();
            y += 10;

            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(1.75f, 1.75f, 1f);
            fr.drawStringWithShadow("1.75x Scaled Crisp Text 清晰缩放", 0, 0, 0xFFFFE082);
            GlStateManager.popMatrix();
            y += 20;

            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(2.75f, 2.75f, 1f);
            boolean prevWorld = ModernTextEngine.sCurrentInWorldRendering;
            ModernTextEngine.sCurrentInWorldRendering = true;
            fr.drawStringWithShadow("2.75x 3D World SDF Fill 矢量清晰", 0, 0, 0xFF80DEEA);
            ModernTextEngine.sCurrentInWorldRendering = prevWorld;
            GlStateManager.popMatrix();
            y += 30;

            // SDF Outline Stroke + Fill
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0);
            GlStateManager.scale(2.2f, 2.2f, 1f);
            ModernTextEngine.getInstance().drawTextOutline(
                    "SDF Stroke Outline 发光告示牌描边", 0, 0, 0xFFFFFFFF, 0xFF1565C0);
            GlStateManager.popMatrix();
            y += 26;

            // Rotated 2D SDF text
            GlStateManager.pushMatrix();
            GlStateManager.translate(width - 155, 215, 0);
            GlStateManager.rotate(-11f, 0, 0, 1);
            GlStateManager.scale(1.4f, 1.4f, 1f);
            fr.drawStringWithShadow("Rotated SDF 旋转文本", 0, 0, 0xFFF48FB1);
            GlStateManager.popMatrix();

            // VanillaBitmapFont (KEEP_ASCII) mixed with TrueType CJK
            int prevBehavior = ModernTextEngine.sDefaultFontBehavior;
            ModernTextEngine.sDefaultFontBehavior = ModernTextEngine.DEFAULT_FONT_BEHAVIOR_KEEP_ASCII;
            fr.drawStringWithShadow("Bitmap ASCII (ascii.png) + §aTrueType 中文混排 §oItalic §lBold", x, y, 0xFFFFFFFF);
            ModernTextEngine.sDefaultFontBehavior = prevBehavior;
            y += 16;

            // Unicode line wrapping inside box
            int boxW = 240;
            drawRect(x - 4, y - 3, x + boxW + 4, y + 48, 0x44FFFFFF);
            fr.drawSplitString(
                    "Unicode Wrap 测试：Modern UI supports ICU4J line breaking across English words, 中文句子, 日本語テキスト, and emoji 😀🎉 without splitting clusters.",
                    x, y, boxW, 0xFFECEFF1);

            super.drawScreen(mouseX, mouseY, partialTicks);
        }
    }

    /**
     * Exercises Block 3 TooltipRenderer enhancements: Epic rarity adaptive border,
     * centered title + title break, and tall tooltip smooth arrow-key scrolling.
     */
    private static final class TooltipTestScreen extends GuiScreen {

        private final ItemStack mStack = new ItemStack(Items.GOLDEN_APPLE, 1, 1);
        private final List<String> mLines = new ArrayList<>();

        TooltipTestScreen() {
            mLines.add("Enchanted Golden Apple — 附魔金苹果");
            mLines.add("§7Rarity: §dEpic §7(Adaptive border derived from EnumRarity)");
            mLines.add("§8Use Up/Down arrow keys to smoothly scroll tall tooltips");
            mLines.add("");
            for (int i = 1; i <= 34; i++) {
                String color = (i % 3 == 0) ? "§b" : (i % 3 == 1 ? "§e" : "§a");
                mLines.add(color + "Line " + i + " §f— Modern UI Tooltip Smooth Scroll Entry 条目 #" + i);
            }
            mLines.add("§6End of Tall Tooltip (Bottom Reached)");
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawRect(0, 0, width, height, 0xFF141820);
            mc.fontRenderer.drawStringWithShadow(
                    "§fTooltipRenderer Self-Test (scroll=" +
                            String.format(java.util.Locale.ROOT, "%.1f", TooltipRenderer.INSTANCE.getScroll()) + ")",
                    12, 10, 0xFFFFFFFF);
            GuiUtils.drawHoveringText(mStack, mLines, 24, 36, width, height, -1, mc.fontRenderer);
            super.drawScreen(mouseX, mouseY, partialTicks);
        }
    }

    /**
     * Exercises modder-facing {@link ContainerMenuView} and {@link ContainerDrawHelper} inside a
     * Material 3 Modern UI {@link Fragment}.
     */
    public static final class ContainerHelperTestFragment extends Fragment {

        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable DataSet savedInstanceState) {
            var context = requireContext();
            var root = new LinearLayout(context);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER_HORIZONTAL);
            int pad = root.dp(24);
            root.setPadding(pad, pad, pad, pad);

            var card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            ThemeControl.makeOutlinedCard(context, card, new TypedValue());
            int cardPad = root.dp(16);
            card.setPadding(cardPad, cardPad, cardPad, cardPad);

            var title = new TextView(context);
            title.setText("ContainerDrawHelper & ContainerMenuView");
            title.setTextSize(18);
            card.addView(title);

            var subtitle = new TextView(context);
            subtitle.setText("Embedded 9-slot ContainerMenuView + 2x scaled MinecraftSurfaceView item showcase");
            subtitle.setTextSize(13);
            var subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = root.dp(4);
            subLp.bottomMargin = root.dp(14);
            card.addView(subtitle, subLp);

            // Build a sample 9-slot Container
            InventoryBasic inv = new InventoryBasic("Demo", false, 9);
            inv.setInventorySlotContents(0, new ItemStack(Items.DIAMOND_SWORD));
            inv.setInventorySlotContents(1, new ItemStack(Items.GOLDEN_APPLE, 8, 1));
            inv.setInventorySlotContents(2, new ItemStack(Blocks.DRAGON_EGG));
            inv.setInventorySlotContents(3, new ItemStack(Items.NETHER_STAR, 4));
            inv.setInventorySlotContents(4, new ItemStack(Items.DIAMOND_PICKAXE));
            inv.setInventorySlotContents(5, new ItemStack(Items.REDSTONE, 64));
            inv.setInventorySlotContents(6, new ItemStack(Items.EMERALD, 32));
            inv.setInventorySlotContents(7, new ItemStack(Items.ENDER_PEARL, 16));
            inv.setInventorySlotContents(8, new ItemStack(Items.GOLDEN_CARROT, 48));

            Container sampleContainer = new Container() {
                {
                    for (int i = 0; i < 9; i++) {
                        addSlotToContainer(new Slot(inv, i, i * 18, 0));
                    }
                }

                @Override
                public boolean canInteractWith(EntityPlayer playerIn) {
                    return true;
                }
            };

            var menuView = new ContainerMenuView(context);
            menuView.setContainer(sampleContainer);
            menuView.setSlotScale(1.25f);
            var menuLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            menuLp.bottomMargin = root.dp(16);
            card.addView(menuView, menuLp);

            // Hero 2x scaled item preview using ContainerDrawHelper.createItemRenderer
            var heroRow = new LinearLayout(context);
            heroRow.setOrientation(LinearLayout.HORIZONTAL);
            heroRow.setGravity(Gravity.CENTER);

            ItemStack[] showcase = {
                    new ItemStack(Blocks.DRAGON_EGG),
                    new ItemStack(Items.GOLDEN_APPLE, 1, 1),
                    new ItemStack(Items.NETHER_STAR)
            };
            for (ItemStack item : showcase) {
                var sv = new MinecraftSurfaceView(context);
                sv.setRenderer(ContainerDrawHelper.createItemRenderer(sv, () -> item, true, true));
                var lp = new LinearLayout.LayoutParams(root.dp(64), root.dp(64));
                lp.setMargins(root.dp(8), 0, root.dp(8), 0);
                heroRow.addView(sv, lp);
            }
            card.addView(heroRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            root.addView(card, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return root;
        }
    }

    private void wait(BooleanSupplier condition, Runnable action) {
        mSteps.add(new Step(condition, action));
    }

    private static void log(String msg) {
        ModernUI.LOGGER.info(UIManager.MARKER, "Framework test: {}", msg);
    }

    private SimpleScreen screen() {
        return (SimpleScreen) mc.currentScreen;
    }

    private void click(Rect r) {
        if (r == null) {
            return;
        }
        SimpleScreen screen = screen();
        screen.injectMouse(r.exactCenterX(), r.exactCenterY(), 0, true);
        screen.injectMouse(r.exactCenterX(), r.exactCenterY(), 0, false);
    }

    private void rightClick(float x, float y) {
        SimpleScreen screen = screen();
        screen.injectMouse(x, y, 1, true);
        screen.injectMouse(x, y, 1, false);
    }

    private void performViewClick(String key) {
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager == null) {
            return;
        }
        manager.post(() -> {
            View v = CenterFragment2.sTestViews.get(key);
            if (v != null) {
                v.performClick();
            }
        });
    }

    private void selectPrefsPage(int page) {
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager == null) {
            return;
        }
        manager.post(() -> {
            View v = CenterFragment2.sTestViews.get("prefs:pager");
            if (v instanceof ViewPager pager) {
                pager.setCurrentItem(page, false);
            }
        });
    }

    private void scrollCurrentPrefsPage(int yDp) {
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager == null) {
            return;
        }
        manager.post(() -> {
            View v = CenterFragment2.sTestViews.get("prefs:pager");
            if (v instanceof ViewPager pager) {
                int cur = pager.getCurrentItem();
                for (int i = 0; i < pager.getChildCount(); i++) {
                    View child = pager.getChildAt(i);
                    if (child instanceof ScrollView sv && Integer.valueOf(cur).equals(child.getTag())) {
                        sv.scrollTo(0, sv.dp(yDp));
                        break;
                    }
                }
            }
        });
    }

    private void moveTo(String key, float fraction) {
        Rect r = mRects.get(key);
        if (r != null) {
            screen().injectMouse(r.left + r.width() * fraction, r.exactCenterY(), -1, false);
        }
    }

    private void query(String... keys) {
        UIManager manager = UIManager.getInstanceOrNull();
        if (manager == null) {
            return;
        }
        manager.post(() -> {
            for (String key : keys) {
                View v = CenterFragment2.sTestViews.get(key);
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
        if (UIManager.getInstanceOrNull() == null) {
            log("failed, the framework is not available");
            mStep = mSteps.size();
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.shutdown();
            return;
        }
        mTicks++;
        if (mTicks > 400) {
            log("timed out at step " + mStep + ", shutting down");
            mStep = mSteps.size();
            mc.gameSettings.pauseOnLostFocus = mPauseOnLostFocus;
            mc.gameSettings.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            mc.gameSettings.saveOptions();
            mc.shutdown();
            return;
        }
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
