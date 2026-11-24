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

import icyllis.arc3d.granite.geom.RasterTextStep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Formatter;

/**
 * Fixes color (ARGB) text in Arc3D: the pipeline builder asks steps that don't emit coverage
 * for coverage code with a null output, and this step then writes {@code null = texture(...)},
 * which fails to compile, so the whole UI frame is dropped. Used by color emoji.
 */
@Mixin(value = RasterTextStep.class, remap = false)
public abstract class MixinRasterTextStep {

    @Inject(method = "emitFragmentCoverageCode", at = @At("HEAD"), cancellable = true)
    private void onEmitFragmentCoverageCode(Formatter fs, String outputCoverage, CallbackInfo ci) {
        if (outputCoverage == null) {
            ci.cancel();
        }
    }
}
