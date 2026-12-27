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
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth scrolling for vanilla 1.7.10 selection lists.
 * Uses {@code @ModifyVariable} on the stored wheel delta after {@code Mouse.next()} instead of
 * {@code @Redirect} on {@code Mouse.getEventDWheel()}, avoiding hard Mixin conflicts with other
 * smooth-scrolling mods.
 */
@Mixin(GuiSlot.class)
public abstract class MixinGuiSlot implements ScrollController.IListener {

    @Shadow
    protected float amountScrolled;

    @Shadow
    public abstract int func_148135_f();

    @Unique
    private ScrollController modernUI$scrollController;

    @Unique
    private float modernUI$lastApplied;

    @ModifyVariable(
            method = "drawScreen",
            at = @At(value = "STORE", ordinal = 0),
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z", remap = false)
            ),
            index = 11
    )
    private int onStoreScrollWheel(int wheel) {
        if (wheel != 0 && ClientEventHandler.sSmoothScrolling) {
            ScrollController controller = modernUI$scrollController;
            if (controller == null) {
                modernUI$scrollController = controller = new ScrollController(this);
                controller.reset(amountScrolled);
                modernUI$lastApplied = amountScrolled;
            }
            controller.setMaxScroll(func_148135_f());
            controller.scrollBy(Math.round(-wheel / 120.0f * 40));
            return 0;
        }
        return wheel;
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void onDrawScreen(int mouseXIn, int mouseYIn, float partialTicks, CallbackInfo ci) {
        ScrollController controller = modernUI$scrollController;
        if (controller != null) {
            if (amountScrolled != modernUI$lastApplied) {
                controller.reset(amountScrolled);
                modernUI$lastApplied = amountScrolled;
            }
            controller.setMaxScroll(func_148135_f());
            controller.update(ScrollController.getElapsedTime());
        }
    }

    @Override
    public void onScrollAmountUpdated(ScrollController controller, float amount) {
        amountScrolled = MathHelper.clamp_float(amount, 0.0F, (float) Math.max(0, func_148135_f()));
        modernUI$lastApplied = amountScrolled;
    }
}
