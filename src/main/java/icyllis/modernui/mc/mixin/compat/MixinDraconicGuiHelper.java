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

import com.brandon3055.draconicevolution.client.utils.GuiHelper;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes Draconic Evolution {@code GuiHelper.drawHoveringText} through Modern UI when the tooltip
 * is fully visible (letting transient fade-in animations in the Info Tablet blend naturally).
 */
@Mixin(value = GuiHelper.class, remap = false)
public abstract class MixinDraconicGuiHelper {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(
            method = "drawHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;FDII)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawHoveringText(List list, int x, int y, FontRenderer font,
                                           float fade, double scale, int guiWidth, int guiHeight,
                                           CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || list == null || list.isEmpty() || font == null
                || fade < 0.85f || scale <= 0.0) {
            return;
        }
        boolean scaled = Math.abs(scale - 1.0) > 1e-4;
        if (scaled) {
            GL11.glPushMatrix();
            GL11.glScaled(scale, scale, 1.0);
        }
        try {
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, (List<String>) list,
                    (int) (x / scale), (int) (y / scale),
                    (int) (guiWidth / scale), (int) (guiHeight / scale),
                    -1, font);
        } finally {
            if (scaled) {
                GL11.glPopMatrix();
            }
        }
        ci.cancel();
    }
}
