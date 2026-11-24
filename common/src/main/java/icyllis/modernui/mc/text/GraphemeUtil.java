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

/**
 * A simplified grapheme cluster segmentation for text editing: surrogate pairs,
 * combining marks, variation selectors and emoji sequences are never split.
 */
public final class GraphemeUtil {

    private GraphemeUtil() {
    }

    private static boolean isExtending(int cp) {
        if (cp >= 0xFE00 && cp <= 0xFE0F) {
            // variation selectors
            return true;
        }
        int type = Character.getType(cp);
        return type == Character.NON_SPACING_MARK ||
                type == Character.ENCLOSING_MARK ||
                type == Character.COMBINING_SPACING_MARK;
    }

    /**
     * Returns the end of the cluster that starts at the given index.
     */
    private static int clusterEnd(@Nonnull String text, char[] chars, int start, EmojiData emojis, int[] tmp) {
        final int len = text.length();
        if (emojis != null) {
            int length = emojis.match(chars, start, len, tmp);
            if (length > 0) {
                return start + length;
            }
        }
        int i = start + Character.charCount(text.codePointAt(start));
        while (i < len) {
            int cp = text.codePointAt(i);
            if (!isExtending(cp)) {
                break;
            }
            i += Character.charCount(cp);
        }
        return i;
    }

    /**
     * If the position is inside a cluster, moves it to the end of the cluster if forward,
     * otherwise to the start of the cluster.
     */
    public static int snap(@Nonnull String text, int pos, boolean forward) {
        final int len = text.length();
        if (pos <= 0 || pos >= len) {
            return Math.max(0, Math.min(pos, len));
        }
        // fast path for ASCII
        if (text.charAt(pos) < 0x80 && text.charAt(pos - 1) < 0x80) {
            return pos;
        }
        final char[] chars = text.toCharArray();
        final EmojiData emojis = EmojiData.getInstance();
        final int[] tmp = new int[1];
        int start = 0;
        while (start < len) {
            int end = clusterEnd(text, chars, start, emojis, tmp);
            if (pos < end) {
                return pos == start ? pos : (forward ? end : start);
            }
            start = end;
        }
        return pos;
    }
}
