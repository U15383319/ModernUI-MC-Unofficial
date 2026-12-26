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

import cpw.mods.fml.common.eventhandler.Event;
import icyllis.modernui.mc.ModernUI;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Consumer;

/**
 * Optional zero-dependency reflection bridge for GTNHLib's {@code RenderTooltipEvent} on 1.7.10.
 * Preserves event cancellation, {@code alternativeRenderer}, coordinate/font overrides, and custom
 * border colors when Modern UI intercepts {@code GuiScreen.drawHoveringText}.
 */
public final class GTNHLibIntegration {

    public static final int VANILLA_BG_START = 0xF0100010;
    public static final int VANILLA_BG_END = 0xF0100010;
    public static final int VANILLA_BORDER_START = 0x505000FF;
    public static final int VANILLA_BORDER_END = 0x5028007F;

    private static volatile boolean sInitialized;
    private static boolean sAvailable;

    private static Constructor<?> sCtor;
    private static Field sBgStart;
    private static Field sBgEnd;
    private static Field sBorderStart;
    private static Field sBorderEnd;
    private static Field sX;
    private static Field sY;
    private static Field sFont;
    private static Field sAlternativeRenderer;

    private GTNHLibIntegration() {
    }

    public static final class TooltipEventResult {
        public static final TooltipEventResult HANDLED =
                new TooltipEventResult(true, 0, 0, null, 0, 0, false);

        public final boolean handledOrCanceled;
        public final int x;
        public final int y;
        @Nullable
        public final FontRenderer font;
        public final int borderStart;
        public final int borderEnd;
        public final boolean hasCustomBorder;

        TooltipEventResult(boolean handledOrCanceled, int x, int y, @Nullable FontRenderer font,
                           int borderStart, int borderEnd, boolean hasCustomBorder) {
            this.handledOrCanceled = handledOrCanceled;
            this.x = x;
            this.y = y;
            this.font = font;
            this.borderStart = borderStart;
            this.borderEnd = borderEnd;
            this.hasCustomBorder = hasCustomBorder;
        }
    }

    private static void init() {
        if (sInitialized) {
            return;
        }
        synchronized (GTNHLibIntegration.class) {
            if (sInitialized) {
                return;
            }
            try {
                Class<?> eventCls = Class.forName(
                        "com.gtnewhorizon.gtnhlib.client.event.RenderTooltipEvent",
                        false,
                        GTNHLibIntegration.class.getClassLoader());
                sCtor = eventCls.getConstructor(
                        ItemStack.class, GuiScreen.class,
                        int.class, int.class, int.class, int.class,
                        int.class, int.class, FontRenderer.class);
                sBgStart = eventCls.getField("backgroundStart");
                sBgEnd = eventCls.getField("backgroundEnd");
                sBorderStart = eventCls.getField("borderStart");
                sBorderEnd = eventCls.getField("borderEnd");
                sX = eventCls.getField("x");
                sY = eventCls.getField("y");
                sFont = eventCls.getField("font");
                sAlternativeRenderer = eventCls.getField("alternativeRenderer");
                sAvailable = true;
                ModernUI.LOGGER.info(ModernUI.MARKER, "GTNHLib RenderTooltipEvent bridge ready");
            } catch (Throwable ignored) {
                sAvailable = false;
            }
            sInitialized = true;
        }
    }

    public static boolean isAvailable() {
        init();
        return sAvailable;
    }

    /**
     * Posts GTNHLib's {@code RenderTooltipEvent} for a {@code GuiScreen} tooltip when GTNHLib is
     * loaded and {@code stack != null}. Returns {@code null} when GTNHLib is absent or stack is null.
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public static TooltipEventResult postTooltipEvent(@Nullable ItemStack stack,
                                                      @Nonnull GuiScreen gui,
                                                      @Nonnull List<String> textLines,
                                                      int x, int y,
                                                      @Nonnull FontRenderer font) {
        if (stack == null) {
            return null;
        }
        init();
        if (!sAvailable) {
            return null;
        }
        try {
            Event event = (Event) sCtor.newInstance(
                    stack, gui,
                    VANILLA_BG_START, VANILLA_BG_END,
                    VANILLA_BORDER_START, VANILLA_BORDER_END,
                    x, y, font);
            MinecraftForge.EVENT_BUS.post(event);
            if (event.isCanceled()) {
                return TooltipEventResult.HANDLED;
            }
            Object altObj = sAlternativeRenderer.get(event);
            if (altObj instanceof Consumer) {
                Consumer<List<String>> alt = (Consumer<List<String>>) altObj;
                GL11.glDisable(GL12.GL_RESCALE_NORMAL);
                RenderHelper.disableStandardItemLighting();
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                try {
                    alt.accept(textLines);
                } finally {
                    GL11.glEnable(GL11.GL_LIGHTING);
                    GL11.glEnable(GL11.GL_DEPTH_TEST);
                    RenderHelper.enableStandardItemLighting();
                    GL11.glEnable(GL12.GL_RESCALE_NORMAL);
                }
                return TooltipEventResult.HANDLED;
            }
            int newX = sX.getInt(event);
            int newY = sY.getInt(event);
            FontRenderer newFont = (FontRenderer) sFont.get(event);
            int borderStart = sBorderStart.getInt(event);
            int borderEnd = sBorderEnd.getInt(event);
            boolean customBorder = (borderStart != VANILLA_BORDER_START) || (borderEnd != VANILLA_BORDER_END);
            return new TooltipEventResult(
                    false, newX, newY, newFont != null ? newFont : font,
                    borderStart, borderEnd, customBorder);
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to post GTNHLib RenderTooltipEvent", t);
            return null;
        }
    }
}
