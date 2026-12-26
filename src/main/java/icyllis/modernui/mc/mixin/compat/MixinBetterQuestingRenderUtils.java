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

import betterquesting.api.utils.RenderUtils;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes BetterQuesting (GTNH) {@code RenderUtils.drawHoveringText} tooltips through Modern UI's
 * rounded tooltip renderer while preserving passed {@link ItemStack} rarity/AppleCore context.
 */
@Mixin(value = RenderUtils.class, remap = false)
public abstract class MixinBetterQuestingRenderUtils {

    @Inject(
            method = "drawHoveringText(Lnet/minecraft/item/ItemStack;Ljava/util/List;IIIIILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawHoveringText(ItemStack stack, List<String> textLines,
                                           int mouseX, int mouseY,
                                           int screenWidth, int screenHeight,
                                           int maxTextWidth, FontRenderer font,
                                           CallbackInfo ci) {
        if (TooltipRenderer.sTooltip && textLines != null && !textLines.isEmpty() && font != null) {
            TooltipRenderer.INSTANCE.drawTooltip(
                    stack, textLines, mouseX, mouseY, screenWidth, screenHeight, maxTextWidth, font);
            ci.cancel();
        }
    }
}
