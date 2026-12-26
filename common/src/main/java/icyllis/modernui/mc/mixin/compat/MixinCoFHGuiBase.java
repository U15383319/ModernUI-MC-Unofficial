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
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes CoFHLib / CoFHCore {@code GuiBase.drawTooltipHoveringText} (used by Thermal Expansion,
 * Thermal Dynamics, MineFactory Reloaded, BigReactors, Redstone Arsenal, etc.) through Modern UI.
 */
@Pseudo
@Mixin(targets = "cofh.lib.gui.GuiBase", remap = false)
public abstract class MixinCoFHGuiBase extends GuiContainer {

    protected MixinCoFHGuiBase(Container container) {
        super(container);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(
            method = "drawTooltipHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawTooltipHoveringText(List tooltip, int x, int y, FontRenderer font, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || tooltip == null || tooltip.isEmpty() || font == null) {
            return;
        }
        TooltipRenderer.INSTANCE.drawTooltip(
                null, (List<String>) tooltip, x, y, this.width, this.height, -1, font);
        ci.cancel();
    }
}
