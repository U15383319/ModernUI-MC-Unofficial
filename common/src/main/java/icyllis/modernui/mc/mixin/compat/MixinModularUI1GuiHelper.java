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

import com.gtnewhorizons.modularui.api.drawable.GuiHelper;
import com.gtnewhorizons.modularui.api.math.Alignment;
import com.gtnewhorizons.modularui.api.math.Pos2d;
import com.gtnewhorizons.modularui.api.math.Size;
import icyllis.modernui.mc.client.TooltipRenderer;
import icyllis.modernui.mc.client.compat.ModularUI1TextRendererBridge;
import net.minecraft.client.renderer.RenderHelper;
import org.apache.commons.lang3.tuple.Pair;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Replaces ModularUI 1's rectangular widget tooltip background with Modern UI's rounded SDF frame
 * while preserving MUI1's custom text scaling, per-line colors, shadow flag, and alignment.
 */
@Mixin(value = GuiHelper.class, remap = false)
public abstract class MixinModularUI1GuiHelper {

    @Inject(
            method = "drawHoveringTextFormatted(Ljava/util/List;Ljava/util/List;Lcom/gtnewhorizons/modularui/api/math/Pos2d;Lcom/gtnewhorizons/modularui/api/math/Size;IFZLcom/gtnewhorizons/modularui/api/math/Alignment;Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawHoveringTextFormatted(List<String> lines, List<Integer> colors,
                                                    Pos2d pos, Size screenSize, int maxWidth,
                                                    float scale, boolean shadow, Alignment alignment,
                                                    boolean hasTitle, CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip) {
            return;
        }
        if (lines == null || lines.isEmpty()) {
            ci.cancel();
            return;
        }
        if (maxWidth < 0) {
            maxWidth = Integer.MAX_VALUE;
        }
        int effectiveMaxWidth = maxWidth;
        boolean onRightHalf = pos.x > screenSize.width / 2.0f;
        int spaceRight = screenSize.width - pos.x - 16;
        if (effectiveMaxWidth > spaceRight) {
            effectiveMaxWidth = spaceRight;
        }
        boolean flippedLeft = false;
        int tooltipY = pos.y - 12;
        int tooltipX = pos.x + 12;

        ModularUI1TextRendererBridge textRenderer = new ModularUI1TextRendererBridge();
        textRenderer.setPos(pos);
        textRenderer.setAlignment(Alignment.TopLeft, effectiveMaxWidth);
        textRenderer.setScale(scale);
        textRenderer.setShadow(shadow);
        textRenderer.setSimulate(true);
        List<Pair<String, Float>> measuredLines = textRenderer.measureLines(lines);
        if (onRightHalf && measuredLines.size() > lines.size()) {
            flippedLeft = true;
            effectiveMaxWidth = Math.min(maxWidth, pos.x - 16);
        }
        textRenderer.setAlignment(Alignment.TopLeft, effectiveMaxWidth);
        measuredLines = textRenderer.measureLines(lines);
        textRenderer.drawLines(measuredLines, colors, hasTitle);
        int tooltipWidth = (int) textRenderer.getLastWidth();
        int tooltipHeight = (int) textRenderer.getLastHeight();
        if (onRightHalf && flippedLeft) {
            tooltipX += -24 - tooltipWidth;
        }
        if (tooltipX < 4) {
            tooltipX = 4;
        }
        if (tooltipY + tooltipHeight + 6 > screenSize.height) {
            tooltipY = screenSize.height - tooltipHeight - 6;
        }
        if (tooltipY < 6) {
            tooltipY = 6;
        }

        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        GL11.glPushMatrix();
        GL11.glTranslatef(0.0f, 0.0f, 300.0f);

        TooltipRenderer.INSTANCE.drawExternalBackground(
                TooltipRenderer.INSTANCE.getActiveStack(),
                lines,
                tooltipX, tooltipY, tooltipWidth, tooltipHeight);

        textRenderer.setSimulate(false);
        textRenderer.setPos(tooltipX, tooltipY);
        textRenderer.setAlignment(alignment != null ? alignment : Alignment.TopLeft, tooltipWidth);
        textRenderer.drawLines(measuredLines, colors, hasTitle);

        GL11.glPopMatrix();

        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        RenderHelper.enableStandardItemLighting();
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        ci.cancel();
    }
}
