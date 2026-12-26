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
import net.minecraftforge.fml.client.GuiScrollingList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth scrolling for Forge scrolling lists, such as the mod list.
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
    protected abstract void applyScrollLimits();

    @Unique
    private ScrollController modernUI$scrollController;

    @Unique
    private float modernUI$lastApplied;

    @Unique
    private int modernUI$getMaxScroll() {
        return Math.max(0, getContentHeight() - (bottom - top - 4));
    }

    /**
     * Intercepts the stored {@code scroll} local variable (slot 4) after {@code Mouse.getEventDWheel()}
     * instead of using {@code @Redirect}, preventing hard Mixin conflicts with mods such as
     * Universal Tweaks ({@code UTGuiScrollingListMixin}) that redirect {@code Mouse.getEventDWheel()}.
     */
    @ModifyVariable(method = "handleMouseInput", at = @At("STORE"), index = 4)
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
            // consumed
            return 0;
        }
        return wheel;
    }

    // Cleanroom adds an overload drawScreen(II)V
    @Inject(method = "drawScreen(IIF)V", at = @At("HEAD"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        ScrollController controller = modernUI$scrollController;
        if (controller != null) {
            if (scrollDistance != modernUI$lastApplied) {
                // changed by dragging or something else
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
