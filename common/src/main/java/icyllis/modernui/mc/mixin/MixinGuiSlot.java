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

import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.ScrollController;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth scrolling for vanilla selection lists.
 * Uses {@code @Inject} at priority 1100 instead of {@code @Redirect} so mods such as
 * Universal Tweaks ({@code UTGuiSlotMixin}) can still locate {@code Mouse.getEventDWheel()}
 * and cleanly take precedence if their own smooth scrolling is explicitly enabled.
 */
@Mixin(value = GuiSlot.class, priority = 1100)
public abstract class MixinGuiSlot implements ScrollController.IListener {

    @Shadow
    protected float amountScrolled;

    @Shadow
    public abstract int getMaxScroll();

    @Unique
    private ScrollController modernUI$scrollController;

    // the value we applied last time, if amountScrolled differs, it was changed by others
    @Unique
    private float modernUI$lastApplied;

    @Inject(method = "handleMouseInput",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false),
            cancellable = true)
    private void onHandleMouseWheel(CallbackInfo ci) {
        if (!ClientEventHandler.sSmoothScrolling) {
            return;
        }
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            ScrollController controller = modernUI$scrollController;
            if (controller == null) {
                modernUI$scrollController = controller = new ScrollController(this);
                controller.reset(amountScrolled);
                modernUI$lastApplied = amountScrolled;
            }
            controller.setMaxScroll(getMaxScroll());
            controller.scrollBy(Math.round(-wheel / 120.0f * 40));
        }
        ci.cancel();
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void onDrawScreen(int mouseXIn, int mouseYIn, float partialTicks, CallbackInfo ci) {
        ScrollController controller = modernUI$scrollController;
        if (controller != null) {
            if (amountScrolled != modernUI$lastApplied) {
                // changed by dragging or something else
                controller.reset(amountScrolled);
                modernUI$lastApplied = amountScrolled;
            }
            controller.setMaxScroll(getMaxScroll());
            controller.update(ScrollController.getElapsedTime());
        }
    }

    @Override
    public void onScrollAmountUpdated(ScrollController controller, float amount) {
        amountScrolled = MathHelper.clamp(amount, 0.0F, (float) getMaxScroll());
        modernUI$lastApplied = amountScrolled;
    }
}
