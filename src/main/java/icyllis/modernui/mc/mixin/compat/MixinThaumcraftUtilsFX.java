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

import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.entity.RenderItem;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.client.lib.UtilsFX;

import java.util.ArrayList;
import java.util.List;

/**
 * Routes Thaumcraft 4 custom GUI tooltips (Thaumonomicon, Research Table, Thaumatorium, etc.)
 * through Modern UI's tooltip renderer while preserving TC4's title/subtitle coloring.
 */
@Mixin(value = UtilsFX.class, remap = false)
public abstract class MixinThaumcraftUtilsFX {

    @SuppressWarnings("rawtypes")
    @Inject(
            method = "drawCustomTooltip(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/renderer/entity/RenderItem;Lnet/minecraft/client/gui/FontRenderer;Ljava/util/List;III)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawCustomTooltip(GuiScreen gui, RenderItem itemRenderer, FontRenderer fr,
                                            List list, int x, int y, int subTipColor,
                                            CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (list == null || list.isEmpty()) {
            ci.cancel();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer effectiveFont = fr != null ? fr : (mc != null ? mc.fontRenderer : null);
        if (effectiveFont == null) {
            return;
        }
        int screenWidth;
        int screenHeight;
        if (gui != null && gui.width > 0 && gui.height > 0) {
            screenWidth = gui.width;
            screenHeight = gui.height;
        } else if (mc != null) {
            ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            screenWidth = res.getScaledWidth();
            screenHeight = res.getScaledHeight();
        } else {
            return;
        }

        List<String> formatted = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            Object raw = list.get(i);
            String line = raw != null ? raw.toString() : "";
            if (i == 0) {
                if (subTipColor >= 0) {
                    line = "\u00a7" + Integer.toHexString(subTipColor & 0xF) + line;
                }
            } else {
                line = "\u00a77" + line;
            }
            formatted.add(line);
        }

        TooltipRenderer.INSTANCE.drawTooltip(null, formatted, x, y, screenWidth, screenHeight, -1, effectiveFont);
        if (itemRenderer != null) {
            itemRenderer.zLevel = 0.0f;
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        ci.cancel();
    }
}
