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

import buildcraft.core.lib.gui.GuiBuildCraft;
import buildcraft.core.lib.gui.tooltips.ToolTip;
import buildcraft.core.lib.gui.tooltips.ToolTipLine;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Routes BuildCraft {@code GuiBuildCraft.drawToolTips} (ledgers, pipe/gate slots, tank widgets)
 * through Modern UI's tooltip renderer, converting custom RGB line colors to {@code §x} codes
 * and undoing GuiContainer's foreground translation.
 */
@Mixin(value = GuiBuildCraft.class, remap = false)
public abstract class MixinBuildCraftGui extends GuiContainer {

    protected MixinBuildCraftGui(Container container) {
        super(container);
    }

    @Inject(
            method = "drawToolTips(Lbuildcraft/core/lib/gui/tooltips/ToolTip;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onDrawToolTips(ToolTip toolTips, int mouseX, int mouseY, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || toolTips == null || toolTips.isEmpty() || this.fontRendererObj == null) {
            return;
        }
        List<String> lines = new ArrayList<>(toolTips.size());
        for (ToolTipLine line : toolTips) {
            if (line == null || line.text == null) {
                continue;
            }
            if (line.color == -1) {
                lines.add("\u00a77" + line.text);
            } else {
                lines.add(modernUI$toSectionX(line.color) + line.text);
            }
        }
        if (lines.isEmpty()) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(-this.guiLeft, -this.guiTop, 0.0f);
        try {
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, lines, mouseX, mouseY, this.width, this.height, -1, this.fontRendererObj);
        } finally {
            GL11.glPopMatrix();
        }
        ci.cancel();
    }

    @Unique
    private static String modernUI$toSectionX(int rgb) {
        char[] hex = "0123456789abcdef".toCharArray();
        char[] out = new char[14];
        out[0] = '\u00a7';
        out[1] = 'x';
        for (int i = 0; i < 6; i++) {
            int shift = (5 - i) * 4;
            out[2 + i * 2] = '\u00a7';
            out[3 + i * 2] = hex[(rgb >> shift) & 0xF];
        }
        return new String(out);
    }
}
