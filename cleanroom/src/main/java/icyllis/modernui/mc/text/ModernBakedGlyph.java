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
 * Baked glyph entry stored inside a {@link ModernFontAtlas}.
 * Coordinates {@link #x}, {@link #y}, {@link #width}, {@link #height} are in glyph-image pixels
 * (device pixels for outline fonts, native bitmap pixels for bitmap/emoji fonts).
 */
public final class ModernBakedGlyph {

    /**
     * Sentinel x value indicating an allocated-but-unbaked or evicted entry.
     */
    public static final int UNBAKED = Integer.MIN_VALUE;

    public int x = UNBAKED;
    public int y;
    public short width;
    public short height;

    public float u1;
    public float v1;
    public float u2;
    public float v2;

    /**
     * For {@link VanillaBitmapFont}: horizontal advance in vanilla 1.12.2 GUI pixels.
     */
    public float bitmapAdvance;

    public boolean isBaked() {
        return x != UNBAKED;
    }

    @Override
    public String toString() {
        return "ModernBakedGlyph{x=" + x + ", y=" + y + ", w=" + width + ", h=" + height +
                ", uv=(" + u1 + "," + v1 + ")-(" + u2 + "," + v2 + ")}";
    }
}
