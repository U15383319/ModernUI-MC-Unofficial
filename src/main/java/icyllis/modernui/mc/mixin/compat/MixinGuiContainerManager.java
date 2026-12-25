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

import codechicken.nei.guihook.GuiContainerManager;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks the hovered ItemStack during NEI's container/item-panel tooltip rendering so Modern UI
 * tooltips compute adaptive rarity/title border colors and AppleSkin/AppleCore food bars.
 */
@Mixin(value = GuiContainerManager.class, remap = false)
public abstract class MixinGuiContainerManager {

    @Shadow
    public GuiContainer window;

    @Unique
    private ItemStack modernUI$prevActiveStack;

    @Inject(method = "renderToolTips(II)V", at = @At("HEAD"))
    private void onRenderToolTipsHead(int mouseX, int mouseY, CallbackInfo ci) {
        modernUI$prevActiveStack = TooltipRenderer.INSTANCE.getActiveStack();
        if (TooltipRenderer.sTooltip && window != null && GuiContainerManager.shouldShowTooltip(window)) {
            TooltipRenderer.INSTANCE.setActiveStack(GuiContainerManager.getStackMouseOver(window));
        }
    }

    @Inject(method = "renderToolTips(II)V", at = @At("RETURN"))
    private void onRenderToolTipsReturn(int mouseX, int mouseY, CallbackInfo ci) {
        TooltipRenderer.INSTANCE.setActiveStack(modernUI$prevActiveStack);
        modernUI$prevActiveStack = null;
    }
}
