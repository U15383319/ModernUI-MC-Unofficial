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

import cpw.mods.fml.client.GuiScrollingList;
import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.ScrollController;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth scrolling for Forge 1.7.10 scrolling lists (e.g. mod list).
 * Uses {@code @ModifyVariable} on the stored wheel delta after {@code Mouse.next()} instead of
 * {@code @Redirect} on {@code Mouse.getEventDWheel()}, avoiding hard Mixin conflicts with other
 * smooth-scrolling mods.
 */
@Mixin(value = GuiScrollingList.class, remap = false)
public abstract class MixinGuiScrollingList implements ScrollController.IListener {

    @Shadow
    private float scrollDistance;

    @Shadow
    @Final
    protected int top;

    @Shadow
    @Final
    protected int bottom;

    @Shadow
    protected abstract int getContentHeight();

    @Shadow
    private void applyScrollLimits() {
    }

    @Unique
    private ScrollController modernUI$scrollController;

    @Unique
    private float modernUI$lastApplied;

    @Unique
    private int modernUI$getMaxScroll() {
        return Math.max(0, getContentHeight() - (bottom - top - 4));
    }

    @ModifyVariable(
            method = "drawScreen",
            at = @At(value = "STORE", ordinal = 0),
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z")
            ),
            index = 13
    )
    private int onStoreScrollWheel(int wheel) {
        if (wheel != 0 && ClientEventHandler.sSmoothScrolling) {
            ScrollController controller = modernUI$scrollController;
            if (controller == null) {
                modernUI$scrollController = controller = new ScrollController(this);
                controller.reset(scrollDistance);
                modernUI$lastApplied = scrollDistance;
            }
            controller.setMaxScroll(modernUI$getMaxScroll());
            controller.scrollBy(Math.round(-wheel / 120.0f * 40));
            return 0;
        }
        return wheel;
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        ScrollController controller = modernUI$scrollController;
        if (controller != null) {
            if (scrollDistance != modernUI$lastApplied) {
                controller.reset(scrollDistance);
                modernUI$lastApplied = scrollDistance;
            }
            controller.setMaxScroll(modernUI$getMaxScroll());
            controller.update(ScrollController.getElapsedTime());
        }
    }

    @Override
    public void onScrollAmountUpdated(ScrollController controller, float amount) {
        scrollDistance = amount;
        applyScrollLimits();
        modernUI$lastApplied = scrollDistance;
    }
}
