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
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Routes Thaumcraft 6's {@code UtilsFX.drawCustomTooltip} (Thaumonomicon research browser,
 * research pages, research table, hover buttons, etc.) through Forge's {@code GuiUtils.drawHoveringText}
 * while preserving TC6's title/subtitle coloring and stripping {@code "@@"} subtitle markers.
 */
@Pseudo
@Mixin(targets = "thaumcraft.client.lib.UtilsFX", remap = false)
public abstract class MixinThaumcraftUtilsFX {

    @SuppressWarnings("rawtypes")
    @Inject(
            method = "drawCustomTooltip(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/gui/FontRenderer;Ljava/util/List;IIIZ)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawCustomTooltip(GuiScreen gui, FontRenderer font, List list,
                                            int x, int y, int subTipColor, boolean alignLeft,
                                            CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (list == null || list.isEmpty()) {
            ci.cancel();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer effectiveFont = font != null ? font : (mc != null ? mc.fontRenderer : null);
        if (effectiveFont == null) {
            return;
        }
        int screenWidth;
        int screenHeight;
        if (gui != null && gui.width > 0 && gui.height > 0) {
            screenWidth = gui.width;
            screenHeight = gui.height;
        } else if (mc != null) {
            ScaledResolution res = new ScaledResolution(mc);
            screenWidth = res.getScaledWidth();
            screenHeight = res.getScaledHeight();
        } else {
            return;
        }

        List<String> formatted = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            Object raw = list.get(i);
            String line = raw != null ? raw.toString() : "";
            if (line.contains("@@")) {
                line = line.replace("@@", "");
            }
            if (subTipColor != -99) {
                if (i == 0) {
                    if (subTipColor >= 0) {
                        line = "\u00a7" + Integer.toHexString(subTipColor & 0xF) + line;
                    }
                } else {
                    line = "\u00a77" + line;
                }
            }
            formatted.add(line);
        }

        GuiUtils.drawHoveringText(ItemStack.EMPTY, formatted, x, y, screenWidth, screenHeight, -1, effectiveFont);
        GlStateManager.enableDepth();
        ci.cancel();
    }
}
