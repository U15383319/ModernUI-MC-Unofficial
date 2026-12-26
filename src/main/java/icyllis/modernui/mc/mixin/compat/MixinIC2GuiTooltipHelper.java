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

import ic2.core.upgrade.IUpgradableBlock;
import ic2.core.upgrade.IUpgradeItem;
import ic2.core.upgrade.UpgradeRegistry;
import ic2.core.util.GuiTooltipHelper;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Routes IC2 {@code GuiTooltipHelper.drawTooltip} and {@code drawUpgradeslotTooltip} through
 * Modern UI's rounded SDF tooltip background while preserving IC2's GUI-local positioning.
 */
@Mixin(value = GuiTooltipHelper.class, remap = false)
public abstract class MixinIC2GuiTooltipHelper {

    @Inject(
            method = "drawUpgradeslotTooltip(IIIIIILic2/core/upgrade/IUpgradableBlock;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawUpgradeslotTooltip(int x, int y, int minX, int minY, int maxX, int maxY,
                                                 IUpgradableBlock te, int yoffset, int xoffset,
                                                 CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || te == null) {
            return;
        }
        if (x < minX || x > maxX || y < minY || y > maxY) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc != null ? mc.fontRenderer : null;
        if (font == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(StatCollector.translateToLocal("ic2.generic.text.upgrade"));
        Set<?> props = te.getUpgradableProperties();
        for (ItemStack upgrade : UpgradeRegistry.getUpgrades()) {
            if (upgrade != null && upgrade.getItem() instanceof IUpgradeItem) {
                @SuppressWarnings({"rawtypes", "unchecked"})
                boolean suitable = ((IUpgradeItem) upgrade.getItem()).isSuitableFor(upgrade, (Set) props);
                if (suitable) {
                    lines.add("\u00a77" + upgrade.getDisplayName());
                }
            }
        }
        int maxW = 0;
        for (String line : lines) {
            maxW = Math.max(maxW, font.getStringWidth(line));
        }
        int boxX = x + xoffset;
        int boxY = y - 12 + yoffset;
        int boxH = lines.size() == 1 ? 8 : 8 + (lines.size() - 1) * 10 + 2;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        TooltipRenderer.INSTANCE.drawExternalBackground(null, lines, boxX, boxY, maxW, boxH);
        int curY = boxY;
        for (int i = 0; i < lines.size(); i++) {
            font.drawStringWithShadow(lines.get(i), boxX, curY, 0xFFFFFFFF);
            curY += (i == 0 ? 12 : 10);
        }
        GL11.glPopAttrib();
        ci.cancel();
    }

    @Inject(
            method = "drawTooltip(IIIILjava/lang/String;ZI)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void onDrawTooltip(int x, int y, int yoffset, int xoffset,
                                      String text, boolean drawBackground, int minWidth,
                                      CallbackInfo ci) {
        if (!TooltipRenderer.sTooltip || text == null || text.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc != null ? mc.fontRenderer : null;
        if (font == null) {
            return;
        }
        int textW = font.getStringWidth(text);
        int boxX = (minWidth == 0 ? x - textW / 2 : x) + xoffset;
        int boxY = y - 12 + yoffset;
        int boxW = minWidth == 0 ? textW : minWidth;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        TooltipRenderer.INSTANCE.drawExternalBackground(
                null, Collections.singletonList(text), boxX, boxY, boxW, 8);
        font.drawStringWithShadow(text, boxX, boxY, 0xFFFFFFFF);
        GL11.glPopAttrib();
        ci.cancel();
    }
}
