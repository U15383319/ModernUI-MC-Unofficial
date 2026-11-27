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

package icyllis.modernui.mc.cleanroom.mixin;

import icyllis.modernui.mc.text.ModernTextEngine;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks whether Minecraft is currently rendering the 3D world so the Modern Text Engine
 * can automatically switch to SDF text shaders for signs, nameplates, and world overlays.
 */
@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    @Inject(method = "renderWorldPass", at = @At("HEAD"))
    private void modernUI$onRenderWorldStart(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        ModernTextEngine.sCurrentInWorldRendering = true;
    }

    @Inject(method = "renderWorldPass", at = @At("RETURN"))
    private void modernUI$onRenderWorldEnd(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        ModernTextEngine.sCurrentInWorldRendering = false;
    }
}
