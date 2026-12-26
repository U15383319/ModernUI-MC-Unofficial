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
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes Immersive Engineering's {@code ClientUtils.drawHoveringText} (used by Arc Furnace,
 * Assembler, Garden Cloche, Fermenter, Mixer, Refinery, Squeezer, Turret, etc.) through Forge's
 * {@code GuiUtils.drawHoveringText} so machine gauges and buttons use Modern UI's rounded tooltips.
 */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.client.ClientUtils", remap = false)
public abstract class MixinIEClientUtils {

    @Inject(
            method = "drawHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawHoveringText(List<String> text, int x, int y, FontRenderer font,
                                           int xMax, int yMax, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (text == null || text.isEmpty()) {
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
        GuiScreen screen = mc != null ? mc.currentScreen : null;
        if (screen != null && screen.width > 0 && screen.height > 0) {
            screenWidth = screen.width;
            screenHeight = screen.height;
        } else if (mc != null) {
            ScaledResolution res = new ScaledResolution(mc);
            screenWidth = res.getScaledWidth();
            screenHeight = res.getScaledHeight();
        } else {
            return;
        }
        GuiUtils.drawHoveringText(ItemStack.EMPTY, text, x, y, screenWidth, screenHeight, -1, effectiveFont);
        ci.cancel();
    }
}
