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

package icyllis.modernui.mc.text;

/**
 * The computed layout of a formatted string (with {@code §} formatting codes).
 * Positions and advances are in GUI scaled pixels.
 */
public final class TextLayout {

    // style flags, the low 5 bits are color index, 0-15 or COLOR_DEFAULT
    public static final int COLOR_MASK = 0x1F;
    public static final int COLOR_DEFAULT = 16;
    public static final int BOLD = 1 << 5;
    public static final int ITALIC = 1 << 6;
    public static final int UNDERLINE = 1 << 7;
    public static final int STRIKETHROUGH = 1 << 8;
    public static final int OBFUSCATED = 1 << 9;

    // glyph code that represents an invisible glyph in AWT
    public static final int INVISIBLE_GLYPH = 0xFFFE;

    /**
     * Total advance.
     */
    final float mAdvance;

    /**
     * Advance of each char in the original string (formatting codes have no advance).
     */
    final float[] mCharAdvances;

    final int mGlyphCount;
    final int[] mFontIndices;
    final int[] mGlyphCodes;
    final int[] mFlags;
    final float[] mPositions;
    final float[] mGlyphAdvances;

    // render thread only, lazily resolved
    GlyphManager.GlyphInfo[] mGlyphInfos;

    boolean mHasDecorations;
    boolean mHasObfuscated;

    long mLastAccess;

    TextLayout(float advance, float[] charAdvances, int glyphCount,
               int[] fontIndices, int[] glyphCodes, int[] flags,
               float[] positions, float[] glyphAdvances) {
        mAdvance = advance;
        mCharAdvances = charAdvances;
        mGlyphCount = glyphCount;
        mFontIndices = fontIndices;
        mGlyphCodes = glyphCodes;
        mFlags = flags;
        mPositions = positions;
        mGlyphAdvances = glyphAdvances;
        for (int i = 0; i < glyphCount; i++) {
            if ((flags[i] & (UNDERLINE | STRIKETHROUGH)) != 0) {
                mHasDecorations = true;
            }
            if ((flags[i] & OBFUSCATED) != 0) {
                mHasObfuscated = true;
            }
        }
    }

    public float getAdvance() {
        return mAdvance;
    }

    public float[] getCharAdvances() {
        return mCharAdvances;
    }

    public int getGlyphCount() {
        return mGlyphCount;
    }
}
