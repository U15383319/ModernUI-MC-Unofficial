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

import forestry.core.gui.GuiForestry;
import forestry.core.gui.GuiUtil;
import forestry.core.gui.tooltips.ToolTip;
import forestry.core.gui.tooltips.ToolTipLine;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Routes Forestry {@code GuiUtil.drawToolTips} (tanks, habitats, ledgers, machine widgets) through
 * Modern UI's tooltip renderer, undoing GuiContainer's foreground translation so tooltips clamp
 * accurately to full screen bounds.
 */
@Mixin(value = GuiUtil.class, remap = false)
public abstract class MixinForestryGuiUtil {

    @Inject(
            method = "drawToolTips(Lforestry/core/gui/GuiForestry;Lforestry/core/gui/tooltips/ToolTip;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawToolTips(GuiForestry<?, ?> gui, ToolTip toolTips,
                                       int mouseX, int mouseY, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || gui == null || toolTips == null || toolTips.isEmpty()) {
            return;
        }
        FontRenderer font = gui.getFontRenderer();
        if (font == null) {
            return;
        }
        List<String> lines = new ArrayList<>(toolTips.size());
        boolean first = true;
        for (ToolTipLine line : toolTips) {
            if (line == null) {
                continue;
            }
            String text = line.toString();
            lines.add(first ? text : EnumChatFormatting.GRAY + text);
            first = false;
        }
        if (lines.isEmpty()) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(-gui.getGuiLeft(), -gui.getGuiTop(), 0.0f);
        try {
            TooltipRenderer.INSTANCE.drawTooltip(
                    null, lines, mouseX, mouseY, gui.width, gui.height, -1, font);
        } finally {
            GL11.glPopMatrix();
        }
        ci.cancel();
    }
}
