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
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiButton;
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

    public static void registerIfEnabled() {
        if (Boolean.getBoolean("modernui.dev.selfTest")) {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Modern UI self test enabled");
            MinecraftForge.EVENT_BUS.register(new DevSelfTest());
        }
    }

    private DevSelfTest() {
        final Minecraft mc = Minecraft.getMinecraft();
        // main menu
        step(() -> mc.currentScreen instanceof GuiMainMenu && mTicks > 40, () -> capture("menu"));
        step(this::idle, () -> {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Self test: launching test world");
            mc.launchIntegratedServer("modernui_selftest", "Modern UI Self Test",
                    new WorldSettings(1234L, GameType.SURVIVAL, false, false, WorldType.FLAT));
        });
        // chat
        step(() -> mc.player != null && mc.world != null && mc.currentScreen == null && mTicks > 60,
                this::printChat);
        step(() -> mTicks > 10, () -> capture("hud"));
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
        step(this::idle, () -> {
            mc.gameSettings.guiScale = 0;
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
