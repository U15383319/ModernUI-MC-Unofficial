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
package icyllis.modernui.mc.cleanroom.mixin;

import icyllis.modernui.graphics.text.EmojiFont;
import icyllis.modernui.mc.cleanroom.ui.EmojiTypeface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

/**
 * The framework has no native typeface for color emoji yet (it waits for SVG font rendering),
 * so emoji in framework views are not drawn. Provide one that draws the bundled emoji images.
 */
@Mixin(value = EmojiFont.class, remap = false)
public abstract class MixinEmojiFont {

    @Unique
    private volatile EmojiTypeface modernUI$typeface;

    /**
     * @author Retro Modern UI
     * @reason Draw color emoji images
     */
    @Overwrite
    public icyllis.arc3d.sketch.Typeface getNativeTypeface() {
        EmojiTypeface typeface = modernUI$typeface;
        if (typeface == null) {
            synchronized (this) {
                typeface = modernUI$typeface;
                if (typeface == null) {
                    modernUI$typeface = typeface = new EmojiTypeface((EmojiFont) (Object) this);
                }
            }
        }
        return typeface;
    }
}
