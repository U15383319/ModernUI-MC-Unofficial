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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes JourneyMap 6.x {@code JmUILegacy.renderWrappedToolTip} through Modern UI's tooltip renderer.
 */
@Pseudo
@Mixin(targets = "journeymap.client.ui.component.screens.JmUILegacy", remap = false)
public abstract class MixinJourneyMapJmUILegacy extends GuiScreen {

    @Inject(
            method = "renderWrappedToolTip(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onRenderWrappedToolTip(List<String> tooltip, int x, int y, FontRenderer font,
                                        CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || tooltip == null || tooltip.isEmpty() || font == null) {
            return;
        }
        if (Minecraft.getMinecraft().currentScreen != (Object) this) {
            return;
        }
        TooltipRenderer.INSTANCE.drawTooltip(null, tooltip, x, y, this.width, this.height, -1, font);
        ci.cancel();
    }
}
