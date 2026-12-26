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

import com.enderio.core.client.gui.GuiScreenBase;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Routes EnderCore / EnderIO {@code GuiScreenBase.drawHoveringText} through Modern UI.
 */
@Mixin(value = GuiScreenBase.class, remap = false)
public abstract class MixinEnderCoreGuiScreenBase extends GuiScreen {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(
            method = "drawHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawHoveringText(List textLines, int x, int y, FontRenderer font, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || textLines == null || textLines.isEmpty() || font == null) {
            return;
        }
        TooltipRenderer.INSTANCE.drawTooltip(
                TooltipRenderer.INSTANCE.getActiveStack(), (List<String>) textLines,
                x, y, this.width, this.height, -1, font);
        ci.cancel();
    }
}
