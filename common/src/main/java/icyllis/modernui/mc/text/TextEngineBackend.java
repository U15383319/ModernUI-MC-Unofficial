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

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Pluggable text engine backend so Cleanroom can supply the full Modern Text Engine
 * (SDF shaders, dynamic RectanglePacker atlases, ICU4J Bidi/LineBreak, BitmapFont)
 * while Forge continues to use the Java 8 AWT implementation in {@link TextLayoutEngine}.
 */
public interface TextEngineBackend {

    void markDirty();

    void onRenderTick();

    default void onRenderTickEnd() {
    }

    float drawText(@Nonnull String text, float x, float y,
                   float r, float g, float b, float a,
                   boolean shadow, int[] colorCode);

    float drawScaledText(@Nonnull String text, float x, float y, int color,
                         boolean shadow, float scale);

    float getScaledAdvance(@Nonnull String text, float scale);

    float getShadowOffset();

    int getStringWidth(@Nullable String text);

    int getCharWidth(char c);

    @Nonnull
    String trimStringToWidth(@Nonnull String text, int width, boolean reverse);

    int sizeStringToWidth(@Nonnull String str, int wrapWidth);

    int findLineBreak(@Nonnull String text, int limit);

    int getCacheSize();

    int getAtlasCount();

    int getResLevel();
}
