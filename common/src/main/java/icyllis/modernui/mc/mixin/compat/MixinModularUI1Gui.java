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

import com.gtnewhorizons.modularui.common.internal.wrapper.ModularGui;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Function;

/**
 * Tracks the active ItemStack during ModularUI 1's {@code ModularGui.renderToolTip} so legacy
 * GT5u / MUI1 item slots receive Modern UI adaptive rarity/title borders and AppleSkin/AppleCore bars.
 */
@Mixin(value = ModularGui.class, remap = false)
public abstract class MixinModularUI1Gui {

    @Unique
    private ItemStack modernUI$prevStack;

    @Inject(
            method = "renderToolTip(Lnet/minecraft/item/ItemStack;IILjava/util/List;Ljava/util/function/Function;)V",
            at = @At("HEAD")
    )
    private void onRenderToolTipHead(ItemStack stack, int x, int y, List<String> extraLines,
                                     Function<List<String>, List<String>> textModifier,
                                     CallbackInfo ci) {
        modernUI$prevStack = TooltipRenderer.INSTANCE.getActiveStack();
        if (TooltipRenderer.sTooltip) {
            TooltipRenderer.INSTANCE.setActiveStack(stack);
        }
    }

    @Inject(
            method = "renderToolTip(Lnet/minecraft/item/ItemStack;IILjava/util/List;Ljava/util/function/Function;)V",
            at = @At("RETURN")
    )
    private void onRenderToolTipReturn(ItemStack stack, int x, int y, List<String> extraLines,
                                       Function<List<String>, List<String>> textModifier,
                                       CallbackInfo ci) {
        TooltipRenderer.INSTANCE.setActiveStack(modernUI$prevStack);
        modernUI$prevStack = null;
    }
}
