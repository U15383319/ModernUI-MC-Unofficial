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

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.ui.CenterScreen;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

import java.awt.Dimension;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Development self-test for Minecraft 1.7.10.
 * Enabled via {@code -Dmodernui.dev.selfTest=true} or env {@code MODERNUI_DEV_SELFTEST=true}.
 */
public final class DevSelfTest {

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
    private boolean mPauseOnLostFocus;
    private float mMasterVolume = 1.0f;

    private static volatile boolean sActive;

    public static boolean isActive() {
        return sActive;
    }

    public static void registerIfEnabled() {
        if (Boolean.getBoolean("modernui.dev.selfTest")
                || "true".equalsIgnoreCase(System.getenv("MODERNUI_DEV_SELFTEST"))) {
            sActive = true;
            ModernUI.LOGGER.info(ModernUI.MARKER, "Modern UI 1.7.10 self test enabled");
            DevSelfTest test = new DevSelfTest();
            GameSettings options = Minecraft.getMinecraft().gameSettings;
            test.mPauseOnLostFocus = options.pauseOnLostFocus;
            test.mMasterVolume = options.getSoundLevel(SoundCategory.MASTER);
            options.pauseOnLostFocus = false;
            options.setSoundLevel(SoundCategory.MASTER, 0.0f);
            MinecraftForge.EVENT_BUS.register(test);
            FMLCommonHandler.instance().bus().register(test);
        }
    }

    private DevSelfTest() {
        final Minecraft mc = Minecraft.getMinecraft();
        step(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 40, () -> capture("menu"));
        step(this::idle, () -> mc.displayGuiScreen(new CenterScreen(mc.currentScreen)));
        step(() -> mTicks > 25, () -> capture("center_menu"));
        step(this::idle, () -> mc.displayGuiScreen(new GuiMainMenu()));
        step(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 10, () -> {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: launching flat test world");
            mc.launchIntegratedServer("modernui_selftest", "Modern UI Self Test",
                    new WorldSettings(1234L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
        });
        step(() -> mc.thePlayer != null && mc.theWorld != null && mTicks > 40, () -> {
            printChat();
            mc.displayGuiScreen(null);
            capture("hud");
        });
        step(this::idle, () -> mc.displayGuiScreen(new GuiChat()));
        step(() -> mTicks > 10, () -> typeKeys("Hi :smile: :thumbsup: :heart: :ta"));
        step(() -> mTicks > 10, () -> capture("chat_input"));
        step(this::idle, () -> mc.displayGuiScreen(null));
        step(this::idle, () -> {
            mDrawTooltips = true;
            mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
        });
        step(() -> mTicks > 30, () -> capture("inventory_tooltips"));
        step(this::idle, () -> {
            mDrawTooltips = false;
            mc.displayGuiScreen(new GuiVideoSettings(new GuiIngameMenu(), mc.gameSettings));
        });
        step(() -> mTicks > 20, () -> capture("video"));
        step(this::idle, () -> mc.displayGuiScreen(new CenterScreen(null)));
        step(() -> mTicks > 25, () -> capture("center_screen"));
        step(this::idle, () -> {
            if (mc.currentScreen instanceof CenterScreen) {
                ((CenterScreen) mc.currentScreen).selectTabForTest(1);
            }
        });
        step(() -> mTicks > 15, () -> capture("center_tooltip"));
        step(this::idle, () -> {
            if (mc.currentScreen instanceof CenterScreen) {
                ((CenterScreen) mc.currentScreen).selectTabForTest(2);
            }
        });
        step(() -> mTicks > 15, () -> capture("center_text"));
        step(this::idle, () -> {
            ModernUI.LOGGER.info(ModernUI.MARKER,
                    "Self test complete: textCache={}, atlases={}, resLevel={}, tooltipShader={}, "
                            + "angelica={}, angelicaFont={}, angelicaHudCache={}, angelicaZoom={}, iris={}, "
                            + "gtnhlibTooltip={}, appleCore={}",
                    TextLayoutEngine.INSTANCE.getCacheSize(),
                    TextLayoutEngine.INSTANCE.getAtlasCount(),
                    TextLayoutEngine.INSTANCE.getResLevel(),
                    TooltipShader.getProgram(),
                    IrisApiIntegration.isAngelicaLoaded(),
                    IrisApiIntegration.isAngelicaFontRendererEnabled(),
                    IrisApiIntegration.isAngelicaHudCachingEnabled(),
                    IrisApiIntegration.isAngelicaZoomEnabled(),
                    IrisApiIntegration.isIrisApiLoaded(),
                    GTNHLibIntegration.isAvailable(),
                    AppleSkinIntegration.isAppleCoreIntegrated());
            GameSettings options = mc.gameSettings;
            options.pauseOnLostFocus = mPauseOnLostFocus;
            options.setSoundLevel(SoundCategory.MASTER, mMasterVolume);
            options.saveOptions();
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
        mPendingCapture = name;
    }

    private void printChat() {
        GuiNewChat chat = Minecraft.getMinecraft().ingameGUI.getChatGUI();
        chat.printChatMessage(new ChatComponentText(
                "\u00a7bModern UI 1.7.10\u00a7r \u00a7lBold\u00a7r \u00a7oItalic\u00a7r \u00a7nUnder\u00a7r \u00a7mStrike"));
        chat.printChatMessage(new ChatComponentText(
                "\u4e2d\u6587\u6d4b\u8bd5\uff1a\u73b0\u4ee3\u5316\u5b57\u4f53\u5f15\u64ce\u4e0e\u5f69\u8272\u8868\u60c5 \uD83D\uDE04 \uD83D\uDC4D \u2764\uFE0F \uD83C\uDF89 \uD83D\uDD25"));
    }

    private void typeKeys(String chars) {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (screen == null) {
            return;
        }
        try {
            Method m = findMethod(GuiScreen.class, "keyTyped", "func_73869_a", char.class, int.class);
            for (int i = 0; i < chars.length(); i++) {
                m.invoke(screen, chars.charAt(i), Keyboard.KEY_NONE);
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test keyTyped failed", t);
        }
    }

    private static Method findMethod(Class<?> cls, String mcpName, String srgName, Class<?>... params)
            throws NoSuchMethodException {
        try {
            Method m = cls.getDeclaredMethod(mcpName, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            Method m = cls.getDeclaredMethod(srgName, params);
            m.setAccessible(true);
            return m;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        mTicks++;
        if (mStep < mSteps.size()) {
            Step step = mSteps.get(mStep);
            if (step.condition.getAsBoolean()) {
                mStep++;
                mTicks = 0;
                step.action.run();
            }
        }
    }

    @SubscribeEvent
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!mDrawTooltips || event.gui == null) {
            return;
        }
        ItemStack sword = new ItemStack(Items.diamond_sword);
        sword.addEnchantment(Enchantment.sharpness, 5);
        List<String> swordLines = Arrays.asList(
                "\u00a7bDiamond Sword",
                "\u00a77Sharpness V",
                "\u00a79+13.25 Attack Damage",
                "\u00a78Modern UI 1.7.10 Tooltip");
        TooltipRenderer.INSTANCE.drawTooltip(
                sword, swordLines, 18, 28, event.gui.width, event.gui.height, 220,
                Minecraft.getMinecraft().fontRenderer);

        ItemStack egg = new ItemStack(Blocks.dragon_egg);
        List<String> eggLines = Arrays.asList(
                "\u00a7dDragon Egg",
                "\u00a7g\u00a7x\u00a73\u00a78\u00a7b\u00a7d\u00a7f\u00a78\u00a7x\u00a7f\u00a74\u00a77\u00a72\u00a7b\u00a76GTNH Gradient Text",
                "\u00a7x\u00a7f\u00a7f\u00a79\u00a7e\u00a74\u00a74True 24-bit RGB");
        TooltipRenderer.INSTANCE.drawTooltip(
                egg, eggLines, event.gui.width / 2 + 20, 28, event.gui.width, event.gui.height, 220,
                Minecraft.getMinecraft().fontRenderer);

        drawCompatNeiTooltipIfPresent(event.gui);
        drawCompatMui2TooltipIfPresent(event.gui);
        drawCompatMui1TooltipIfPresent(event.gui);
        drawCompatThaumcraftTooltipIfPresent(event.gui);
        drawCompatBetterQuestingTooltipIfPresent(event.gui);
        drawCompatBotaniaTooltipIfPresent(event.gui);
        drawCompatIc2TooltipIfPresent(event.gui);
        drawCompatAppleCoreTooltipIfPresent(event.gui);
        drawCompatWailaOverlayIfPresent();
    }

    private static void drawCompatBotaniaTooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> renderHelper = Class.forName("vazkii.botania.client.core.helper.RenderHelper");
            Method draw = renderHelper.getMethod("renderTooltipOrange", int.class, int.class, List.class);
            List<String> lines = Arrays.asList(
                    "\u00a76Botania Lexicon",
                    "\u00a77Orange Theme via MixinBotaniaRenderHelper");
            draw.invoke(null, gui.width / 2 - 70, gui.height - 62, lines);
        } catch (ClassNotFoundException ignored) {
            // Botania not loaded
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test Botania tooltip failed", t);
        }
    }

    private static void drawCompatIc2TooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> helper = Class.forName("ic2.core.util.GuiTooltipHelper");
            Method draw = helper.getMethod("drawTooltip",
                    int.class, int.class, int.class, int.class, String.class, boolean.class, int.class);
            draw.invoke(null, gui.width / 2, 72, 0, 0, "IC2 EU: 4000 / 4000", true, 0);
        } catch (ClassNotFoundException ignored) {
            // IC2 not loaded
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test IC2 tooltip failed", t);
        }
    }

    private static void drawCompatBetterQuestingTooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> renderUtils = Class.forName("betterquesting.api.utils.RenderUtils");
            Method draw = renderUtils.getMethod("drawHoveringText",
                    ItemStack.class, List.class, int.class, int.class, int.class, int.class, int.class,
                    net.minecraft.client.gui.FontRenderer.class);
            ItemStack book = new ItemStack(Items.enchanted_book);
            List<String> lines = Arrays.asList(
                    "\u00a7dBetterQuesting Quest",
                    "\u00a77Styled via MixinBetterQuestingRenderUtils");
            draw.invoke(null, book, lines, gui.width / 2 + 20, 134, gui.width, gui.height, 200,
                    Minecraft.getMinecraft().fontRenderer);
        } catch (ClassNotFoundException ignored) {
            // BetterQuesting not loaded
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test BetterQuesting tooltip failed", t);
        }
    }

    private static void drawCompatAppleCoreTooltipIfPresent(GuiScreen gui) {
        if (!AppleSkinIntegration.isAppleCoreIntegrated()) {
            return;
        }
        try {
            Class<?> modConfig = Class.forName("squeek.applecore.ModConfig");
            java.lang.reflect.Field alwaysField = modConfig.getField("ALWAYS_SHOW_FOOD_VALUES_TOOLTIP");
            boolean prev = alwaysField.getBoolean(null);
            alwaysField.setBoolean(null, true);
            try {
                ItemStack steak = new ItemStack(Items.cooked_beef);
                List<String> lines = Arrays.asList(
                        "\u00a7eSteak",
                        "\u00a77AppleCore Food Overlay");
                TooltipRenderer.INSTANCE.drawTooltip(
                        steak, lines, 18, 134, gui.width, gui.height, 180,
                        Minecraft.getMinecraft().fontRenderer);
            } finally {
                alwaysField.setBoolean(null, prev);
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test AppleCore tooltip failed", t);
        }
    }

    private static void drawCompatMui1TooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> guiHelper = Class.forName("com.gtnewhorizons.modularui.api.drawable.GuiHelper");
            Class<?> pos2d = Class.forName("com.gtnewhorizons.modularui.api.math.Pos2d");
            Class<?> sizeCls = Class.forName("com.gtnewhorizons.modularui.api.math.Size");
            Method draw = guiHelper.getMethod("drawHoveringTextFormatted",
                    List.class, pos2d, sizeCls, int.class);
            Object pos = pos2d.getConstructor(int.class, int.class).newInstance(18, 92);
            Object size = sizeCls.getConstructor(int.class, int.class).newInstance(gui.width, gui.height);
            List<String> lines = Arrays.asList(
                    "\u00a76ModularUI 1 Tooltip",
                    "\u00a77Via MixinModularUI1GuiHelper");
            draw.invoke(null, lines, pos, size, 180);
        } catch (ClassNotFoundException ignored) {
            // ModularUI 1 not loaded
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test ModularUI 1 tooltip failed", t);
        }
    }

    private static void drawCompatThaumcraftTooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> utilsFx = Class.forName("thaumcraft.client.lib.UtilsFX");
            Method draw = utilsFx.getMethod("drawCustomTooltip",
                    GuiScreen.class, net.minecraft.client.renderer.entity.RenderItem.class,
                    net.minecraft.client.gui.FontRenderer.class, List.class,
                    int.class, int.class, int.class);
            List<String> lines = Arrays.asList(
                    "Thaumcraft 4 Research",
                    "Styled via MixinThaumcraftUtilsFX");
            draw.invoke(null, gui, new net.minecraft.client.renderer.entity.RenderItem(),
                    Minecraft.getMinecraft().fontRenderer, lines,
                    gui.width / 2 + 20, 92, 5);
        } catch (ClassNotFoundException ignored) {
            // Thaumcraft 4 not loaded
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test Thaumcraft 4 tooltip failed", t);
        }
    }

    private static void drawCompatWailaOverlayIfPresent() {
        try {
            Class<?> tooltipCls = Class.forName("mcp.mobius.waila.overlay.Tooltip");
            Class<?> rendererCls = Class.forName("mcp.mobius.waila.overlay.OverlayRenderer");
            List<String> lines = Arrays.asList(
                    "\u00a7fGrass Block",
                    "\u00a7a\u2714 Currently Harvestable",
                    "\u00a79\u00a7oMinecraft");
            Object wailaTooltip = tooltipCls.getConstructor(List.class, ItemStack.class)
                    .newInstance(lines, new ItemStack(Blocks.grass));
            Method drawPreview = rendererCls.getDeclaredMethod("drawPreview", tooltipCls);
            drawPreview.setAccessible(true);
            drawPreview.invoke(null, wailaTooltip);
        } catch (ClassNotFoundException ignored) {
            // Waila not loaded in this test run
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test Waila overlay failed", t);
        }
    }

    private static void drawCompatMui2TooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> mui2GuiDraw = Class.forName("com.cleanroommc.modularui.drawable.GuiDraw");
            Class<?> richTooltip = Class.forName("com.cleanroommc.modularui.screen.RichTooltip");
            Method drawBg = mui2GuiDraw.getMethod("drawTooltipBackground",
                    ItemStack.class, List.class, int.class, int.class, int.class, int.class, richTooltip);
            ItemStack emerald = new ItemStack(Items.emerald);
            List<String> lines = Arrays.asList(
                    "\u00a7x\u00a73\u00a74\u00a7d\u00a73\u00a79\u00a79ModularUI2 RichTooltip",
                    "\u00a77Styled via MixinModularUI2GuiDraw");
            int boxX = gui.width / 2 + 24;
            int boxY = gui.height - 62;
            net.minecraft.client.gui.FontRenderer fr = Minecraft.getMinecraft().fontRenderer;
            int w = Math.max(fr.getStringWidth(lines.get(0)), fr.getStringWidth(lines.get(1)));
            int h = 18;
            org.lwjgl.opengl.GL11.glPushMatrix();
            org.lwjgl.opengl.GL11.glTranslatef(0.0f, 0.0f, 300.0f);
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            drawBg.invoke(null, emerald, lines, boxX, boxY, w, h, null);
            fr.drawStringWithShadow(lines.get(0), boxX, boxY, -1);
            fr.drawStringWithShadow(lines.get(1), boxX, boxY + 10, -1);
            org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            org.lwjgl.opengl.GL11.glPopMatrix();
        } catch (ClassNotFoundException ignored) {
            // ModularUI2 not loaded in this test run
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test ModularUI2 tooltip failed", t);
        }
    }

    private static void drawCompatNeiTooltipIfPresent(GuiScreen gui) {
        try {
            Class<?> guiDraw = Class.forName("codechicken.lib.gui.GuiDraw");
            Class<?> handlerIface = Class.forName("codechicken.lib.gui.GuiDraw$ITooltipLineHandler");
            Object customLine = Proxy.newProxyInstance(
                    handlerIface.getClassLoader(),
                    new Class<?>[]{handlerIface},
                    (proxy, method, args) -> {
                        if ("getSize".equals(method.getName())) {
                            return new Dimension(96, 12);
                        }
                        if ("draw".equals(method.getName()) && args != null && args.length == 2) {
                            int x = ((Number) args[0]).intValue();
                            int y = ((Number) args[1]).intValue();
                            icyllis.modernui.mc.client.ui.ShapeRenderer.roundRect(
                                    x, y + 1, x + 92, y + 10, 3.0f, 0xCC3B82F6);
                            Minecraft.getMinecraft().fontRenderer.drawStringWithShadow(
                                    "\u00a7fCustom CCL Line", x + 5, y + 2, -1);
                        }
                        return null;
                    });
            Method getTipLineId = guiDraw.getMethod("getTipLineId", handlerIface);
            int id = ((Number) getTipLineId.invoke(null, customLine)).intValue();
            String handlerToken = (String) guiDraw.getField("TOOLTIP_HANDLER").get(null) + id;
            String lineSpace = (String) guiDraw.getField("TOOLTIP_LINESPACE").get(null);

            ItemStack apple = new ItemStack(Items.golden_apple, 1, 1);
            TooltipRenderer.INSTANCE.setActiveStack(apple);
            try {
                Method drawMultilineTip = guiDraw.getMethod("drawMultilineTip",
                        net.minecraft.client.gui.FontRenderer.class, int.class, int.class, List.class);
                List<String> neiLines = new ArrayList<>();
                neiLines.add("\u00a7dNEI GuiDraw Tooltip" + lineSpace);
                neiLines.add(handlerToken);
                neiLines.add("\u00a77Via MixinGuiDraw + LateMixin");
                drawMultilineTip.invoke(null, Minecraft.getMinecraft().fontRenderer,
                        18 + 12, gui.height - 78, neiLines);
            } finally {
                TooltipRenderer.INSTANCE.setActiveStack(null);
            }
        } catch (ClassNotFoundException ignored) {
            // NEI / CodeChickenLib not loaded in this test run
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Self test NEI GuiDraw tooltip failed", t);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && mPendingCapture != null) {
            String name = mPendingCapture;
            mPendingCapture = null;
            Minecraft mc = Minecraft.getMinecraft();
            ScreenShotHelper.saveScreenshot(
                    mc.mcDataDir, "selftest_" + name + ".png",
                    mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: captured selftest_{}.png", name);
        }
    }
}
