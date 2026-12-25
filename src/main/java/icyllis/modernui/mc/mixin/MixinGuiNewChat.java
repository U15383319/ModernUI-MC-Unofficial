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

package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Applies Unicode line breaking rules to Minecraft 1.7.10 chat line splitting.
 */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat {

    @Unique
    private String modernUI$splitSource;

    @Redirect(method = "func_146237_a",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/FontRenderer;trimStringToWidth(Ljava/lang/String;IZ)Ljava/lang/String;"))
    private String onTrimStringToWidth(FontRenderer font, String text, int width, boolean reverse) {
        modernUI$splitSource = text;
        return font.trimStringToWidth(text, width, reverse);
    }

    @Redirect(method = "func_146237_a",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;lastIndexOf(Ljava/lang/String;)I", remap = false),
            require = 0)
    private int onFindBreak(String trimmed, String str) {
        final String source = modernUI$splitSource;
        modernUI$splitSource = null;
        if (" ".equals(str) && source != null && source.startsWith(trimmed) && TextLayoutEngine.sEnabled) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.fontRenderer != null) {
                int breakIndex = TextLayoutEngine.INSTANCE.findLineBreak(source, trimmed.length());
                if (breakIndex > 0 && breakIndex < source.length()) {
                    return source.charAt(breakIndex - 1) == ' ' ? breakIndex - 1 : breakIndex;
                }
            }
        }
        return trimmed.lastIndexOf(str);
    }
}
