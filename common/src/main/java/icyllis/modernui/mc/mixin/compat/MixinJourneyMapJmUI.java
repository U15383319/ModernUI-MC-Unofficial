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

import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes JourneyMap 5.x {@code JmUI.drawHoveringText} (which draws a hardcoded vanilla purple
 * tooltip box without calling Forge's {@code GuiUtils}) through Modern UI's tooltip pipeline.
 */
@Pseudo
@Mixin(targets = "journeymap.client.ui.component.JmUI", remap = false)
public abstract class MixinJourneyMapJmUI extends GuiScreen {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(
            method = "drawHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawHoveringText(List tooltip, int x, int y, FontRenderer font, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (tooltip != null && !tooltip.isEmpty()) {
            FontRenderer effectiveFont = font != null ? font : this.fontRenderer;
            if (effectiveFont != null) {
                GuiUtils.drawHoveringText(ItemStack.EMPTY, (List<String>) tooltip, x, y,
                        this.width, this.height, -1, effectiveFont);
            }
        }
        ci.cancel();
    }
}
