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

package icyllis.modernui.mc;

import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.graphics.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * Helper utilities for rendering Minecraft 1.12.2 {@link ItemStack}s, {@link Slot}s,
 * entities, and Modern UI tooltips inside {@link MinecraftSurfaceView.Renderer}
 * or {@link MenuScreen} render passes.
 * <p>
 * All drawing methods must be called on the Minecraft main/render thread (for example inside
 * {@link MinecraftSurfaceView.Renderer#onDraw(int, int, float, double, float)}).
 */
public final class ContainerDrawHelper {

    public static final float STANDARD_ITEM_SIZE = 16.0f;

    private ContainerDrawHelper() {
    }

    /**
     * Legacy compatibility stub mirroring upstream deprecated signature.
     *
     * @deprecated Use {@link MinecraftSurfaceView} with
     * {@link #drawItem(ItemStack, float, float, float)} on the render thread instead.
     */
    @Deprecated
    public static void drawItem(@Nonnull Canvas canvas, @Nonnull ItemStack item,
                                float x, float y, float z, float size, int seed) {
        // Arc3D Canvas records on the UI thread; use MinecraftSurfaceView + drawItem on the render thread.
    }

    /**
     * Draws an {@link ItemStack} at the given GUI scaled top-left coordinates at standard 16x16 size,
     * including enchantment glint, stack count, durability bar, and cooldown overlay.
     */
    @RenderThread
    public static void drawItem(@Nonnull ItemStack item, float x, float y) {
        drawItemWithOverlay(item, x, y, STANDARD_ITEM_SIZE, null, true);
    }

    /**
     * Draws an {@link ItemStack} at the given GUI scaled top-left coordinates scaled to {@code size}
     * GUI pixels, including overlay decorations.
     *
     * @param item the item stack to render
     * @param x    left coordinate in GUI scaled pixels
     * @param y    top coordinate in GUI scaled pixels
     * @param size target width and height in GUI scaled pixels (standard vanilla size is 16)
     */
    @RenderThread
    public static void drawItem(@Nonnull ItemStack item, float x, float y, float size) {
        drawItemWithOverlay(item, x, y, size, null, true);
    }

    /**
     * Draws an {@link ItemStack} with optional stack-count/durability overlay and custom count label.
     *
     * @param item        the item stack to render
     * @param x           left coordinate in GUI scaled pixels
     * @param y           top coordinate in GUI scaled pixels
     * @param size        target width and height in GUI scaled pixels
     * @param countText   optional custom stack-count string (null uses vanilla count when stack size &gt; 1)
     * @param drawOverlay true to draw stack count, durability bar, and cooldown overlay
     */
    @RenderThread
    public static void drawItemWithOverlay(@Nonnull ItemStack item, float x, float y,
                                           float size, @Nullable String countText,
                                           boolean drawOverlay) {
        if (item.isEmpty() || size <= 0.0f) {
            return;
        }
        final Minecraft mc = Minecraft.getMinecraft();
        final RenderItem renderItem = mc.getRenderItem();
        final float scale = size / STANDARD_ITEM_SIZE;
        final float prevZ = renderItem.zLevel;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0f);
        if (scale != 1.0f) {
            GlStateManager.scale(scale, scale, 1.0f);
        }
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        RenderHelper.enableGUIStandardItemLighting();

        try {
            renderItem.zLevel = 100.0f;
            renderItem.renderItemAndEffectIntoGUI(mc.player, item, 0, 0);
            if (drawOverlay) {
                FontRenderer font = item.getItem().getFontRenderer(item);
                if (font == null) {
                    font = mc.fontRenderer;
                }
                renderItem.renderItemOverlayIntoGUI(font, item, 0, 0, countText);
            }
        } finally {
            renderItem.zLevel = prevZ;
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }
    }

    /**
     * Draws a {@link Slot}'s item stack at {@code (offsetX + slot.xPos, offsetY + slot.yPos)}.
     */
    @RenderThread
    public static void drawSlot(@Nonnull Slot slot, float offsetX, float offsetY) {
        if (!slot.isEnabled()) {
            return;
        }
        ItemStack stack = slot.getStack();
        if (!stack.isEmpty()) {
            drawItem(stack, offsetX + slot.xPos, offsetY + slot.yPos);
        }
    }

    /**
     * Draws a solid colored rectangle in GUI scaled coordinates (e.g. slot background or hover highlight).
     */
    @RenderThread
    public static void fillRect(float left, float top, float right, float bottom, int argb) {
        if (left >= right || top >= bottom) {
            return;
        }
        float a = (argb >>> 24) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(left, bottom, 0.0).color(r, g, b, a).endVertex();
        buffer.pos(right, bottom, 0.0).color(r, g, b, a).endVertex();
        buffer.pos(right, top, 0.0).color(r, g, b, a).endVertex();
        buffer.pos(left, top, 0.0).color(r, g, b, a).endVertex();
        tessellator.draw();

        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
    }

    /**
     * Draws a 1px outline box around the given GUI scaled rectangle.
     */
    @RenderThread
    public static void strokeRect(float left, float top, float right, float bottom,
                                  float thickness, int argb) {
        fillRect(left, top, right, top + thickness, argb);
        fillRect(left, bottom - thickness, right, bottom, argb);
        fillRect(left, top + thickness, left + thickness, bottom - thickness, argb);
        fillRect(right - thickness, top + thickness, right, bottom - thickness, argb);
    }

    /**
     * Draws a 3D living entity (player, mob, etc.) facing toward the cursor,
     * mirroring vanilla {@link GuiInventory#drawEntityOnScreen}.
     *
     * @param posX   center X in GUI scaled coordinates
     * @param posY   baseline (feet) Y in GUI scaled coordinates
     * @param scale  entity scale in GUI pixels (vanilla inventory uses 30)
     * @param lookX  horizontal look offset relative to {@code posX} (positive looks left)
     * @param lookY  vertical look offset relative to {@code posY} (positive looks up)
     * @param entity the entity to render
     */
    @RenderThread
    public static void drawEntity(int posX, int posY, int scale,
                                  float lookX, float lookY, @Nonnull EntityLivingBase entity) {
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableDepth();
        try {
            GuiInventory.drawEntityOnScreen(posX, posY, scale, lookX, lookY, entity);
        } finally {
            GlStateManager.disableLighting();
            RenderHelper.disableStandardItemLighting();
        }
    }

    /**
     * Draws an {@link ItemStack}'s full tooltip at screen-space GUI coordinates {@code (mouseX, mouseY)},
     * routing through Forge's tooltip pipeline (and Modern UI's {@code TooltipRenderer}).
     */
    @RenderThread
    public static void drawItemTooltip(@Nonnull ItemStack stack, int mouseX, int mouseY) {
        if (stack.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        ITooltipFlag flag = mc.gameSettings.advancedItemTooltips
                ? ITooltipFlag.TooltipFlags.ADVANCED
                : ITooltipFlag.TooltipFlags.NORMAL;
        List<String> lines = stack.getTooltip(mc.player, flag);
        for (int i = 0; i < lines.size(); i++) {
            if (i == 0) {
                lines.set(i, stack.getRarity().color + lines.get(i));
            } else {
                lines.set(i, "\u00a77" + lines.get(i));
            }
        }
        FontRenderer font = stack.getItem().getFontRenderer(stack);
        if (font == null) {
            font = mc.fontRenderer;
        }
        ScaledResolution res = new ScaledResolution(mc);
        GuiUtils.drawHoveringText(stack, lines, mouseX, mouseY,
                res.getScaledWidth(), res.getScaledHeight(), -1, font);
    }

    /**
     * Draws a plain or formatted text tooltip at screen-space GUI coordinates {@code (mouseX, mouseY)}.
     */
    @RenderThread
    public static void drawTooltip(@Nonnull List<String> lines, int mouseX, int mouseY) {
        if (lines.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution res = new ScaledResolution(mc);
        GuiUtils.drawHoveringText(ItemStack.EMPTY, lines, mouseX, mouseY,
                res.getScaledWidth(), res.getScaledHeight(), -1, mc.fontRenderer);
    }

    /**
     * Creates a ready-to-use {@link MinecraftSurfaceView.Renderer} that draws a single
     * {@link ItemStack} centered inside the given {@link MinecraftSurfaceView}, optionally
     * displaying its Modern UI tooltip when hovered.
     */
    @Nonnull
    public static MinecraftSurfaceView.Renderer createItemRenderer(
            @Nonnull MinecraftSurfaceView view,
            @Nonnull Supplier<ItemStack> itemSupplier,
            boolean drawOverlay,
            boolean showTooltip) {
        return new MinecraftSurfaceView.Renderer() {
            private int mWidth;
            private int mHeight;

            @Override
            public void onSurfaceChanged(int width, int height) {
                mWidth = width;
                mHeight = height;
            }

            @Override
            public void onDraw(int mouseX, int mouseY, float partialTicks, double guiScale, float alpha) {
                ItemStack stack = itemSupplier.get();
                if (stack == null || stack.isEmpty() || mWidth <= 0 || mHeight <= 0) {
                    return;
                }
                float guiW = (float) (mWidth / guiScale);
                float guiH = (float) (mHeight / guiScale);
                float size = Math.min(guiW, guiH);
                float ox = (guiW - size) * 0.5f;
                float oy = (guiH - size) * 0.5f;
                drawItemWithOverlay(stack, ox, oy, size, null, drawOverlay);
                if (showTooltip) {
                    float originX = (float) (view.mWindowSpaceLeft / guiScale);
                    float originY = (float) (view.mWindowSpaceTop / guiScale);
                    float localX = mouseX - originX;
                    float localY = mouseY - originY;
                    if (localX >= ox && localX < ox + size && localY >= oy && localY < oy + size) {
                        GlStateManager.pushMatrix();
                        GlStateManager.translate(-originX, -originY, 0.0f);
                        try {
                            drawItemTooltip(stack, mouseX, mouseY);
                        } finally {
                            GlStateManager.popMatrix();
                        }
                    }
                }
            }
        };
    }
}
