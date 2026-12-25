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

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import icyllis.modernui.mc.ModernUI;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Emoji sequences (Google Noto Color Emoji images) and shortcodes.
 * <p>
 * Images are stored as {@code assets/modernui/emoji/<code points in hex joined by '_'>.png},
 * without variation selectors, and listed in {@code index.txt}.
 */
public final class EmojiData {

    public static final int VARIATION_SELECTOR_15 = 0xFE0E;
    public static final int VARIATION_SELECTOR_16 = 0xFE0F;
    public static final int ZERO_WIDTH_JOINER = 0x200D;
    public static final int COMBINING_ENCLOSING_KEYCAP = 0x20E3;

    /**
     * Matches shortcodes like :smile: or :+1:
     */
    public static final Pattern SHORTCODE_PATTERN = Pattern.compile(":[A-Za-z0-9_+\\-]+:");

    private static final String PATH = "/assets/modernui/emoji/";

    /**
     * BMP code points with Emoji_Presentation=Yes, they are emoji without VS16.
     * Other BMP code points require VS16 to be shown as emoji.
     */
    private static final int[] BMP_EMOJI_PRESENTATION = {
            0x231A, 0x231B, 0x23E9, 0x23EC, 0x23F0, 0x23F0, 0x23F3, 0x23F3, 0x25FD, 0x25FE,
            0x2614, 0x2615, 0x2648, 0x2653, 0x267F, 0x267F, 0x2693, 0x2693, 0x26A1, 0x26A1,
            0x26AA, 0x26AB, 0x26BD, 0x26BE, 0x26C4, 0x26C5, 0x26CE, 0x26CE, 0x26D4, 0x26D4,
            0x26EA, 0x26EA, 0x26F2, 0x26F3, 0x26F5, 0x26F5, 0x26FA, 0x26FA, 0x26FD, 0x26FD,
            0x2705, 0x2705, 0x270A, 0x270B, 0x2728, 0x2728, 0x274C, 0x274C, 0x274E, 0x274E,
            0x2753, 0x2755, 0x2757, 0x2757, 0x2795, 0x2797, 0x27B0, 0x27B0, 0x27BF, 0x27BF,
            0x2B1B, 0x2B1C, 0x2B50, 0x2B50, 0x2B55, 0x2B55
    };

    private static EmojiData sInstance;
    private static boolean sLoaded;

    // sequence (without variation selectors) -> 1-based id
    private final Object2IntOpenHashMap<String> mSequences = new Object2IntOpenHashMap<>();
    // id - 1 -> file name
    private final List<String> mFiles = new ArrayList<>();
    private final IntOpenHashSet mFirstCodePoints = new IntOpenHashSet();
    private int mMaxLength;

    public static final class ShortcodeEntry {

        public final String shortcode;
        public final String sequence;

        ShortcodeEntry(@Nonnull String shortcode, @Nonnull String sequence) {
            this.shortcode = shortcode;
            this.sequence = sequence;
        }
    }

    private final HashMap<String, String> mShortcodes = new HashMap<>();
    private final List<ShortcodeEntry> mSortedShortcodes = new ArrayList<>();

    private EmojiData() {
    }

    /**
     * @return the emoji data, or null if failed to load
     */
    @Nullable
    public static synchronized EmojiData getInstance() {
        if (!sLoaded) {
            sLoaded = true;
            try {
                EmojiData data = new EmojiData();
                data.load();
                sInstance = data;
            } catch (Exception e) {
                ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to load emoji data", e);
            }
        }
        return sInstance;
    }

    private void load() throws Exception {
        try (InputStream stream = EmojiData.class.getResourceAsStream(PATH + "index.txt")) {
            if (stream == null) {
                throw new IllegalStateException("Missing emoji index");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] codes = line.split("_");
                StringBuilder sb = new StringBuilder();
                for (String code : codes) {
                    int cp = Integer.parseInt(code, 16);
                    if (cp != VARIATION_SELECTOR_16) {
                        sb.appendCodePoint(cp);
                    }
                }
                String sequence = sb.toString();
                if (sequence.isEmpty() || mSequences.containsKey(sequence)) {
                    continue;
                }
                mFiles.add(line);
                mSequences.put(sequence, mFiles.size());
                mFirstCodePoints.add(sequence.codePointAt(0));
                mMaxLength = Math.max(mMaxLength, sequence.codePointCount(0, sequence.length()));
            }
        }
        try (InputStream stream = EmojiData.class.getResourceAsStream("/assets/modernui/emoji_data.json")) {
            if (stream != null) {
                JsonArray rows = new Gson().fromJson(
                        new InputStreamReader(stream, StandardCharsets.UTF_8), JsonArray.class);
                for (JsonElement entry : rows) {
                    JsonArray row = entry.getAsJsonArray();
                    String sequence = row.get(0).getAsString();
                    JsonArray shortcodes = row.get(2).getAsJsonArray();
                    for (int i = 0; i < shortcodes.size(); i++) {
                        String shortcode = shortcodes.get(i).getAsString();
                        if (i == 0) {
                            mShortcodes.put(shortcode, sequence);
                        } else {
                            mShortcodes.putIfAbsent(shortcode, sequence);
                        }
                    }
                }
                for (java.util.Map.Entry<String, String> e : mShortcodes.entrySet()) {
                    mSortedShortcodes.add(new ShortcodeEntry(e.getKey(), e.getValue()));
                }
                Collections.sort(mSortedShortcodes, new Comparator<ShortcodeEntry>() {
                    @Override
                    public int compare(ShortcodeEntry a, ShortcodeEntry b) {
                        int cmp = Integer.compare(a.shortcode.length(), b.shortcode.length());
                        return cmp != 0 ? cmp : a.shortcode.compareTo(b.shortcode);
                    }
                });
            }
        }
        ModernUI.LOGGER.info(ModernUI.MARKER, "Loaded {} emoji sequences and {} shortcodes",
                mSequences.size(), mShortcodes.size());
    }

    private static boolean isEmojiPresentation(int cp) {
        if (cp >= 0x10000) {
            // nearly all supplementary emoji are rendered as emoji by default
            return cp < 0x1F3FB || cp > 0x1F3FF;
        }
        int[] ranges = BMP_EMOJI_PRESENTATION;
        for (int i = 0; i < ranges.length; i += 2) {
            if (cp >= ranges[i] && cp <= ranges[i + 1]) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds the longest emoji sequence starting at the given index.
     *
     * @return the length in chars (including variation selectors), or 0 if not an emoji
     */
    public int match(@Nonnull char[] text, int start, int limit, @Nonnull int[] outId) {
        int first = Character.codePointAt(text, start, limit);
        if (!mFirstCodePoints.contains(first)) {
            return 0;
        }
        // collect code points, skipping VS16, remember the end index after each code point
        int[] cps = new int[mMaxLength];
        int[] ends = new int[mMaxLength];
        int count = 0;
        int i = start;
        while (i < limit && count < mMaxLength) {
            int cp = Character.codePointAt(text, i, limit);
            if (cp == VARIATION_SELECTOR_15) {
                break;
            }
            i += Character.charCount(cp);
            if (cp == VARIATION_SELECTOR_16) {
                if (count > 0) {
                    ends[count - 1] = i;
                }
                continue;
            }
            cps[count] = cp;
            ends[count] = i;
            count++;
        }
        for (int n = count; n > 0; n--) {
            String sequence = new String(cps, 0, n);
            int id = mSequences.getInt(sequence);
            if (id == 0) {
                continue;
            }
            int end = ends[n - 1];
            // text presentation requested
            if (end < limit && text[end] == VARIATION_SELECTOR_15) {
                return 0;
            }
            if (n == 1 && !isEmojiPresentation(cps[0])) {
                // requires VS16
                int next = start + Character.charCount(cps[0]);
                if (next >= limit || text[next] != VARIATION_SELECTOR_16) {
                    return 0;
                }
            }
            outId[0] = id;
            return end - start;
        }
        return 0;
    }

    @Nonnull
    public String getFileName(int id) {
        return mFiles.get(id - 1);
    }

    @Nullable
    public InputStream openImage(int id) {
        return EmojiData.class.getResourceAsStream(PATH + getFileName(id) + ".png");
    }

    /**
     * Lookup emoji sequence from shortcode.
     *
     * @param shortcode the shortcode without colons, e.g. cheese
     * @return the emoji sequence, or null
     */
    @Nullable
    public String lookupShortcode(@Nonnull String shortcode) {
        return mShortcodes.get(shortcode);
    }

    /**
     * Returns up to {@code maxResults} emoji shortcode suggestions matching the given prefix
     * (prefix matches first, then substring matches, shortest first).
     */
    @Nonnull
    public List<ShortcodeEntry> suggestShortcodes(@Nonnull String prefix, int maxResults) {
        if (prefix.isEmpty() || maxResults <= 0 || mSortedShortcodes.isEmpty()) {
            return Collections.emptyList();
        }
        final String lower = prefix.toLowerCase(Locale.ROOT);
        List<ShortcodeEntry> result = new ArrayList<>(Math.min(maxResults, 16));
        for (int i = 0; i < mSortedShortcodes.size() && result.size() < maxResults; i++) {
            ShortcodeEntry entry = mSortedShortcodes.get(i);
            if (entry.shortcode.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(entry);
            }
        }
        if (result.size() < maxResults) {
            for (int i = 0; i < mSortedShortcodes.size() && result.size() < maxResults; i++) {
                ShortcodeEntry entry = mSortedShortcodes.get(i);
                String sc = entry.shortcode.toLowerCase(Locale.ROOT);
                if (!sc.startsWith(lower) && sc.contains(lower)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    /**
     * Replaces shortcodes in the text, e.g. "hi :wave:" to "hi 👋".
     *
     * @return the new text, or the same instance if nothing was replaced
     */
    @Nonnull
    public String replaceShortcodes(@Nonnull String text) {
        java.util.regex.Matcher matcher = SHORTCODE_PATTERN.matcher(text);
        StringBuilder sb = null;
        int last = 0;
        while (matcher.find()) {
            String shortcode = text.substring(matcher.start() + 1, matcher.end() - 1);
            String emoji = mShortcodes.get(shortcode);
            if (emoji != null) {
                if (sb == null) {
                    sb = new StringBuilder(text.length());
                }
                sb.append(text, last, matcher.start()).append(emoji);
                last = matcher.end();
            }
        }
        if (sb == null) {
            return text;
        }
        sb.append(text, last, text.length());
        return sb.toString();
    }
}
