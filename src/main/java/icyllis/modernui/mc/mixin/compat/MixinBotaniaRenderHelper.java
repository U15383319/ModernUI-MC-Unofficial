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
import net.minecraft.client.gui.ScaledResolution;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.botania.client.core.helper.RenderHelper;

import java.util.List;

/**
 * Routes Botania's {@code RenderHelper.renderTooltip} (including orange and green themed variants
 * used across the Lexica Botania and HUD/GUI overlays) through Modern UI's tooltip renderer.
 */
@Mixin(value = RenderHelper.class, remap = false)
public abstract class MixinBotaniaRenderHelper {

    private static final int DEFAULT_PURPLE_BORDER = 0x505000FF;

    @Inject(
            method = "renderTooltip(IILjava/util/List;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onRenderTooltip(int x, int y, List<String> tooltipData,
                                        int color, int color2, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || tooltipData == null || tooltipData.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc != null ? mc.fontRenderer : null;
        if (font == null) {
            return;
        }
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        if (color != DEFAULT_PURPLE_BORDER) {
            int borderEnd = (color & 0xFEFEFE) >> 1 | (color & 0xFF000000);
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, tooltipData, x, y, res.getScaledWidth(), res.getScaledHeight(), -1, font,
                    null, true, color, borderEnd);
        } else {
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, tooltipData, x, y, res.getScaledWidth(), res.getScaledHeight(), -1, font);
        }
        ci.cancel();
    }
}
