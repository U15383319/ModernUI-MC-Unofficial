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

import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.WindowModeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Minecraft.class, priority = 900)
public abstract class MixinMinecraft {

    @Shadow
    public GameSettings gameSettings;

    /**
     * F11 toggles between the borderless mode and a normal window, if a borderless mode is selected.
     */
    @Inject(method = "toggleFullscreen", at = @At("HEAD"), cancellable = true)
    private void onToggleFullscreen(CallbackInfo ci) {
        if (WindowModeHandler.onToggleFullscreen()) {
            ci.cancel();
        }
    }

    /**
     * Limit the framerate when the window is inactive or minimized.
     * Injected at HEAD with priority 900 so mods that return early from {@code getLimitFramerate}
     * (e.g. Universal Tweaks {@code UTUncapFPSMixin}) cannot bypass inactive throttling.
     */
    @Inject(method = "getLimitFramerate", at = @At("HEAD"), cancellable = true)
    private void onGetLimitFramerate(CallbackInfoReturnable<Integer> cir) {
        int limit = BlurHandler.getInactiveFramerateLimit();
        if (limit > 0) {
            int gameLimit = this.gameSettings != null ? this.gameSettings.limitFramerate : 260;
            if (gameLimit >= 260 || limit < gameLimit) {
                cir.setReturnValue(limit);
            }
        }
    }
}
