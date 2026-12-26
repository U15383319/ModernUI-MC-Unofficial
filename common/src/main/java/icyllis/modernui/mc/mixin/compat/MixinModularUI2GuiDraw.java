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

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.RichTooltipEvent;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Replaces ModularUI2's rectangular tooltip frame with Modern UI's rounded SDF frame and
 * adaptive rarity/title border while preserving all ModularUI2 rich tooltip content and events.
 */
@Mixin(value = GuiDraw.class, remap = false)
public abstract class MixinModularUI2GuiDraw {

    @Inject(
            method = "drawTooltipBackground(Lnet/minecraft/item/ItemStack;Ljava/util/List;IIIILcom/cleanroommc/modularui/screen/RichTooltip;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawTooltipBackground(ItemStack stack, List<String> lines,
                                                int x, int y, int textWidth, int textHeight,
                                                RichTooltip tooltip, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        boolean hasCustomBorder = false;
        int customBorderStart = 0;
        int customBorderEnd = 0;
        if (tooltip != null) {
            final int bg = 0xF0100010;
            final int borderStart = 0x505000FF;
            final int borderEnd = (borderStart & 0xFEFEFE) >> 1 | borderStart & 0xFF000000;
            RichTooltipEvent.Color colorEvent = new RichTooltipEvent.Color(
                    stack, lines, x, y, TextRenderer.getFontRenderer(),
                    bg, borderStart, borderEnd, tooltip);
            MinecraftForge.EVENT_BUS.post(colorEvent);
            if (colorEvent.getBorderStart() != borderStart || colorEvent.getBorderEnd() != borderEnd) {
                hasCustomBorder = true;
                customBorderStart = colorEvent.getBorderStart();
                customBorderEnd = colorEvent.getBorderEnd();
            }
        }
        TooltipRenderer.INSTANCE.drawExternalBackground(
                stack, lines, x, y, textWidth, textHeight,
                hasCustomBorder, customBorderStart, customBorderEnd);
        ci.cancel();
    }
}
