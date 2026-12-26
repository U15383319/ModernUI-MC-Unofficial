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
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tconstruct.smeltery.gui.SmelteryGui;

import java.util.List;

/**
 * Routes Tinkers' Construct {@code SmelteryGui.drawToolTip} (molten metal & fuel tank tooltips)
 * through Modern UI's tooltip renderer in screen coordinates.
 */
@Mixin(value = SmelteryGui.class, remap = false)
public abstract class MixinSmelteryGui extends GuiContainer {

    protected MixinSmelteryGui(Container container) {
        super(container);
    }

    @Inject(
            method = "drawToolTip(Ljava/util/List;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawToolTip(List<String> textLines, int x, int y, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || textLines == null || textLines.isEmpty() || this.fontRendererObj == null) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(-this.guiLeft, -this.guiTop, 0.0f);
        try {
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, textLines, x + this.guiLeft, y + this.guiTop,
                    this.width, this.height, -1, this.fontRendererObj);
        } finally {
            GL11.glPopMatrix();
        }
        ci.cancel();
    }
}
