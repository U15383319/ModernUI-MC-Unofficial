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
 * Routes CoFHCore's custom {@code GuiContainerCore.drawTooltipHoveringText} (used by Thermal
 * Expansion, Thermal Dynamics, Thermal Foundation, etc.) through Forge's {@code GuiUtils.drawHoveringText}
 * so machine gauges, tabs, and fluid tanks receive Modern UI's rounded tooltip renderer.
 */
@Pseudo
@Mixin(targets = "cofh.core.gui.GuiContainerCore", remap = false)
public abstract class MixinCoFHGuiContainerCore extends GuiScreen {

    @Inject(
            method = "drawTooltipHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawTooltipHoveringText(List<String> list, int x, int y, FontRenderer font,
                                           CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (list != null && !list.isEmpty()) {
            FontRenderer effectiveFont = font != null ? font : this.fontRenderer;
            if (effectiveFont != null) {
                GuiUtils.drawHoveringText(ItemStack.EMPTY, list, x, y, this.width, this.height, -1, effectiveFont);
            }
        }
        ci.cancel();
    }
}
