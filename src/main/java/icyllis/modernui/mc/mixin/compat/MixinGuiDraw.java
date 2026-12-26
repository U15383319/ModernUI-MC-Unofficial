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

package icyllis.modernui.mc.mixin.compat;

import codechicken.lib.colour.LocalizedColours;
import codechicken.lib.gui.GuiDraw;
import icyllis.modernui.mc.client.GTNHLibIntegration;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.Dimension;
import java.util.List;

/**
 * Routes CodeChickenLib / NEI multiline tooltips through Modern UI's tooltip renderer while
 * preserving custom {@link GuiDraw.ITooltipLineHandler} visual lines.
 */
@Mixin(value = GuiDraw.class, remap = false)
public abstract class MixinGuiDraw {

    @Shadow
    private static List<GuiDraw.ITooltipLineHandler> tipLineHandlers;

    @Unique
    private static final TooltipRenderer.CustomLineResolver MODERNUI_CCL_RESOLVER = line -> {
        final GuiDraw.ITooltipLineHandler handler = GuiDraw.getTipLine(line);
        if (handler == null) {
            return null;
        }
        final Dimension size = handler.getSize();
        final int w = size != null ? Math.max(0, size.width) : 0;
        final int h = size != null ? Math.max(0, size.height) : 0;
        return new TooltipRenderer.CustomLineHandler() {
            @Override
            public int getWidth() {
                return w;
            }

            @Override
            public int getHeight() {
                return h;
            }

            @Override
            public void draw(int x, int y) {
                handler.draw(x, y);
            }
        };
    };

    @Inject(
            method = "drawMultilineTip(Lnet/minecraft/client/gui/FontRenderer;IILjava/util/List;IIII)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawMultilineTip(FontRenderer font, int x, int y, List<String> list,
                                           int bgStart, int bgEnd, int borderStart, int borderEnd,
                                           CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (list == null || list.isEmpty()) {
            tipLineHandlers.clear();
            ci.cancel();
            return;
        }
        FontRenderer effectiveFont = font != null ? font : GuiDraw.fontRenderer;
        if (effectiveFont == null) {
            Minecraft mc = Minecraft.getMinecraft();
            effectiveFont = mc != null ? mc.fontRenderer : null;
        }
        if (effectiveFont == null) {
            return;
        }
        Dimension display = GuiDraw.displaySize();
        boolean isDefaultBorder =
                (borderStart == GTNHLibIntegration.VANILLA_BORDER_START
                        && borderEnd == GTNHLibIntegration.VANILLA_BORDER_END)
                || (borderStart == LocalizedColours.TOOLTIP_BORDER_START
                        && borderEnd == LocalizedColours.TOOLTIP_BORDER_END);
        boolean hasCustomBorder = !isDefaultBorder && ((borderStart >>> 24) != 0 || (borderEnd >>> 24) != 0);
        try {
            // GuiDraw receives top-left text coords (typically mouseX + 12, mouseY - 12);
            // translate back to cursor coords so TooltipRenderer's positioning and sub-pixel
            // exact cursor tracking align identically with vanilla GuiScreen tooltips.
            TooltipRenderer.INSTANCE.drawTooltip(
                    TooltipRenderer.INSTANCE.getActiveStack(),
                    list,
                    x - 12,
                    y + 12,
                    display.width,
                    display.height,
                    -1,
                    effectiveFont,
                    MODERNUI_CCL_RESOLVER,
                    hasCustomBorder,
                    borderStart,
                    borderEnd);
        } finally {
            tipLineHandlers.clear();
            RenderHelper.enableGUIStandardItemLighting();
        }
        ci.cancel();
    }
}
