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
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Text component splitting (chat, signs and books) breaks lines only at spaces in vanilla.
 * Use Unicode line breaking rules instead, so CJK text breaks between characters and
 * punctuation is kept at the end of the line.
 */
@Mixin(GuiUtilRenderComponents.class)
public abstract class MixinGuiUtilRenderComponents {

    // the text being split, always on the render thread
    @Unique
    private static String modernUI$splitSource;

    @Redirect(method = "splitText",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/FontRenderer;trimStringToWidth(Ljava/lang/String;IZ)" +
                            "Ljava/lang/String;"))
    private static String onTrimStringToWidth(FontRenderer font, String text, int width, boolean reverse) {
        modernUI$splitSource = text;
        return font.trimStringToWidth(text, width, reverse);
    }

    // optional: Cleanroom already replaces this call with an ICU4J line break iterator
    @Redirect(method = "splitText",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;lastIndexOf(I)I", remap = false),
            require = 0)
    private static int onFindBreak(String trimmed, int ch,
                                   ITextComponent textComponent, int maxTextLength, FontRenderer font,
                                   boolean trimSpace, boolean forceTextColor) {
        final String source = modernUI$splitSource;
        modernUI$splitSource = null;
        if (source != null && source.startsWith(trimmed) && TextLayoutEngine.sEnabled &&
                font == Minecraft.getMinecraft().fontRenderer) {
            int breakIndex = TextLayoutEngine.INSTANCE.findLineBreak(source, trimmed.length());
            if (breakIndex > 0 && breakIndex < source.length()) {
                if (source.charAt(breakIndex - 1) == ' ') {
                    // vanilla removes the space at the returned index only if trimSpace is true,
                    // otherwise keep the space at the end of the line, not at the start of next line
                    return trimSpace ? breakIndex - 1 : breakIndex;
                }
                if (!trimSpace) {
                    // vanilla would remove a char after the break index if trimSpace is true
                    return breakIndex;
                }
            }
        }
        return trimmed.lastIndexOf(ch);
    }
}
