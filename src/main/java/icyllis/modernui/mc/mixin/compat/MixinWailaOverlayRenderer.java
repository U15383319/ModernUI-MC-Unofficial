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
import mcp.mobius.waila.overlay.OverlayRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Waila's rectangular HUD overlay box with Modern UI's rounded SDF card while preserving
 * Waila's opacity, user-customized gradient palette, icons, 3D entities, and custom renderers.
 */
@Mixin(value = OverlayRenderer.class, remap = false)
public abstract class MixinWailaOverlayRenderer {

    @Inject(method = "drawTooltipBox(IIIIIII)V", at = @At("HEAD"), cancellable = true)
    private static void onDrawTooltipBox(int x, int y, int w, int h,
                                         int bg, int grad1, int grad2,
                                         CallbackInfo ci) {
        if (TooltipRenderer.sTooltip && TooltipRenderer.sRoundedShapes
                && TooltipRenderer.INSTANCE.drawOverlayBox(x, y, w, h, bg, grad1, grad2)) {
            ci.cancel();
        }
    }
}
