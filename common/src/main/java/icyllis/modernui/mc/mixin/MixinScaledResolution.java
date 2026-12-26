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

package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.client.GuiScaleSlider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies Modern UI's GUI scale calculation when {@code useNewGuiScale} is enabled.
 */
@Mixin(ScaledResolution.class)
public abstract class MixinScaledResolution {

    @Shadow
    private int scaledWidth;

    @Shadow
    private int scaledHeight;

    @Shadow
    @Final
    @Mutable
    private double scaledWidthD;

    @Shadow
    @Final
    @Mutable
    private double scaledHeightD;

    @Shadow
    private int scaleFactor;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(Minecraft minecraftClient, CallbackInfo ci) {
        if (!GuiScaleSlider.sUseNewGuiScale || minecraftClient == null || minecraftClient.gameSettings == null) {
            return;
        }
        int newScale = GuiScaleSlider.computeScale(minecraftClient, minecraftClient.gameSettings.guiScale);
        if (newScale > 0 && newScale != this.scaleFactor) {
            this.scaleFactor = newScale;
            this.scaledWidthD = (double) minecraftClient.displayWidth / (double) newScale;
            this.scaledHeightD = (double) minecraftClient.displayHeight / (double) newScale;
            this.scaledWidth = MathHelper.ceil(this.scaledWidthD);
            this.scaledHeight = MathHelper.ceil(this.scaledHeightD);
        }
    }
}
