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

import icyllis.modernui.mc.ModernUI;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Loads Minecraft 1.12.2 resource-pack bitmap fonts ({@code textures/font/ascii.png} and
 * {@code textures/font/unicode_page_XX.png}) so resource-pack pixel fonts and custom PUA icons
 * integrate seamlessly with both the Forge and Cleanroom Modern Text Engines according to
 * {@code defaultFontBehavior} and {@code defaultFontRuleSet}.
 */
public final class VanillaBitmapFont {

    // Default font behavior modes (matching upstream TextLayoutEngine)
    public static final int BEHAVIOR_IGNORE_ALL = 0;
    public static final int BEHAVIOR_KEEP_ASCII = 0x1;
    public static final int BEHAVIOR_KEEP_OTHER = 0x2;
    public static final int BEHAVIOR_KEEP_ALL = BEHAVIOR_KEEP_ASCII | BEHAVIOR_KEEP_OTHER;
    public static final int BEHAVIOR_ONLY_INCLUDE = 4;

    /**
     * Exact Minecraft 1.12.2 CP437 table used by {@code textures/font/ascii.png} (16x16 grid).
     */
    private static final String ASCII_CHARS =
            "\u00C0\u00C1\u00C2\u00C8\u00CA\u00CB\u00CD\u00D3\u00D4\u00D5\u00DA\u00DF\u00E3\u00F5\u011F\u0130" +
            "\u0131\u0152\u0153\u015E\u015F\u0174\u0175\u017E\u0207\u0000\u0000\u0000\u0000\u0000\u0000\u0000" +
            " !\"#$%&'()*+,-./" +
            "0123456789:;<=>?" +
            "@ABCDEFGHIJKLMNO" +
            "PQRSTUVWXYZ[\\]^_" +
            "`abcdefghijklmno" +
            "pqrstuvwxyz{|}~\u0000" +
            "\u00C7\u00FC\u00E9\u00E2\u00E4\u00E0\u00E5\u00E7\u00EA\u00EB\u00E8\u00EF\u00EE\u00EC\u00C4\u00C5" +
            "\u00C9\u00E6\u00C6\u00F4\u00F6\u00F2\u00FB\u00F9\u00FF\u00D6\u00DC\u00F8\u00A3\u00D8\u00D7\u0192" +
            "\u00E1\u00ED\u00F3\u00FA\u00F1\u00D1\u00AA\u00BA\u00BF\u00AE\u00AC\u00BD\u00BC\u00A1\u00AB\u00BB" +
            "\u2591\u2592\u2593\u2502\u2524\u2561\u2562\u2556\u2555\u2563\u2551\u2557\u255D\u255C\u255B\u2510" +
            "\u2514\u2534\u252C\u251C\u2500\u253C\u255E\u255F\u255A\u2554\u2569\u2566\u2560\u2550\u256C\u2567" +
            "\u2568\u2564\u2565\u2559\u2558\u2552\u2553\u256B\u256A\u2518\u250C\u2588\u2584\u258C\u2590\u2580" +
            "\u03B1\u03B2\u0393\u03C0\u03A3\u03C3\u03BC\u03C4\u03A6\u0398\u03A9\u03B4\u221E\u2205\u2208\u2229" +
            "\u2261\u00B1\u2265\u2264\u2320\u2321\u00F7\u2248\u00B0\u2219\u00B7\u221A\u207F\u00B2\u25A0\u0000";

    private static final ResourceLocation ASCII_TEXTURE = new ResourceLocation("textures/font/ascii.png");
    private static final ResourceLocation GLYPH_SIZES = new ResourceLocation("font/glyph_sizes.bin");

    private static final Int2IntOpenHashMap ASCII_CHAR_TO_SLOT = new Int2IntOpenHashMap();

    static {
        ASCII_CHAR_TO_SLOT.defaultReturnValue(-1);
        for (int i = 0; i < ASCII_CHARS.length(); i++) {
            char c = ASCII_CHARS.charAt(i);
            if (c != 0 && !ASCII_CHAR_TO_SLOT.containsKey((int) c)) {
                ASCII_CHAR_TO_SLOT.put((int) c, i);
            }
        }
    }

    public static final class BitmapGlyphData {
        public final int width;
        public final int height;
        public final float advance;
        public final float scaleX;
        public final float scaleY;
        public final float offsetY;
        public final int[] argb;

        BitmapGlyphData(int width, int height, float advance, float scaleX, float scaleY, float offsetY, int[] argb) {
            this.width = width;
            this.height = height;
            this.advance = advance;
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.offsetY = offsetY;
            this.argb = argb;
        }
    }

    private BufferedImage mAsciiImage;
    private int mAsciiCellW;
    private int mAsciiCellH;
    private final float[] mAsciiWidths = new float[256];
    private boolean mAsciiLoaded;

    private byte[] mGlyphSizes;
    private boolean mGlyphSizesLoaded;
    private final Int2ObjectOpenHashMap<BufferedImage> mUnicodePages = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<BitmapGlyphData> mGlyphCache = new Int2ObjectOpenHashMap<>();

    // Compiled regex rules for BEHAVIOR_ONLY_INCLUDE / fine-grained overrides
    private volatile Pattern[] mRulePatterns = new Pattern[0];
    private boolean mAsciiRuleChecked;
    private boolean mAsciiRuleMatched;
    private final Int2IntOpenHashMap mPageRuleCache = new Int2IntOpenHashMap();

    public VanillaBitmapFont() {
        mPageRuleCache.defaultReturnValue(-1);
    }

    public synchronized void reload() {
        mAsciiImage = null;
        mAsciiLoaded = false;
        mGlyphSizes = null;
        mGlyphSizesLoaded = false;
        mUnicodePages.clear();
        mGlyphCache.clear();
    }

    /**
     * Compiles regex rules matching bitmap texture paths (e.g. {@code textures/font/ascii.png},
     * {@code unicode_page_e0}) or code point tags ({@code U+E000}).
     */
    public synchronized void setRuleSet(@Nullable String[] rules) {
        List<Pattern> compiled = new ArrayList<>();
        if (rules != null) {
            for (String rule : rules) {
                if (rule == null) {
                    continue;
                }
                String trimmed = rule.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    compiled.add(Pattern.compile(trimmed));
                } catch (PatternSyntaxException e) {
                    ModernUI.LOGGER.warn(ModernUI.MARKER, "Invalid defaultFontRuleSet regex '{}': {}",
                            trimmed, e.getMessage());
                }
            }
        }
        mRulePatterns = compiled.toArray(new Pattern[0]);
        mAsciiRuleChecked = false;
        mPageRuleCache.clear();
    }

    private boolean matchesAsciiRule() {
        if (!mAsciiRuleChecked) {
            mAsciiRuleChecked = true;
            mAsciiRuleMatched = matchesAnyRule("minecraft:textures/font/ascii.png")
                    || matchesAnyRule("textures/font/ascii.png");
        }
        return mAsciiRuleMatched;
    }

    private boolean matchesUnicodePageRule(int page) {
        int cached = mPageRuleCache.get(page);
        if (cached != -1) {
            return cached != 0;
        }
        String rel = String.format(Locale.ROOT, "textures/font/unicode_page_%02x.png", page);
        boolean matched = matchesAnyRule("minecraft:" + rel) || matchesAnyRule(rel);
        mPageRuleCache.put(page, matched ? 1 : 0);
        return matched;
    }

    private boolean matchesCodePointRule(int codePoint) {
        Pattern[] patterns = mRulePatterns;
        if (patterns.length == 0) {
            return false;
        }
        String tag = String.format(Locale.ROOT, "U+%04X", codePoint);
        for (Pattern p : patterns) {
            if (p.matcher(tag).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesAnyRule(@Nonnull String target) {
        Pattern[] patterns = mRulePatterns;
        for (Pattern p : patterns) {
            if (p.matcher(target).find()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether this bitmap font should handle {@code codePoint} under the given
     * {@code defaultFontBehavior} policy.
     */
    public boolean shouldUseBitmap(int codePoint, int behavior, boolean truetypeHasGlyph) {
        if (behavior == BEHAVIOR_IGNORE_ALL) {
            return false;
        }
        boolean isAscii = isAsciiSlot(codePoint);
        if (behavior == BEHAVIOR_ONLY_INCLUDE) {
            if (mRulePatterns.length == 0) {
                return false;
            }
            if (isAscii && (matchesAsciiRule() || matchesCodePointRule(codePoint))) {
                return true;
            }
            if (codePoint >= 0 && codePoint <= 0xFFFF) {
                int page = codePoint >>> 8;
                if (matchesUnicodePageRule(page) || matchesCodePointRule(codePoint)) {
                    return hasUnicodePageGlyph(codePoint);
                }
            }
            return false;
        }

        boolean isPua = isPrivateUseArea(codePoint);
        if ((behavior & BEHAVIOR_KEEP_ASCII) != 0 && isAscii) {
            return true;
        }
        if ((behavior & BEHAVIOR_KEEP_OTHER) != 0) {
            if (isPua) {
                return hasUnicodePageGlyph(codePoint);
            }
            if (!truetypeHasGlyph && codePoint <= 0xFFFF && hasUnicodePageGlyph(codePoint)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAsciiSlot(int codePoint) {
        return codePoint == ' ' || ASCII_CHAR_TO_SLOT.containsKey(codePoint);
    }

    public static boolean isPrivateUseArea(int codePoint) {
        return codePoint >= 0xE000 && codePoint <= 0xF8FF;
    }

    /**
     * Returns the advance in GUI pixels for a bitmap glyph, or {@code -1} if unavailable.
     */
    public synchronized float getAdvance(int codePoint) {
        if (codePoint == ' ') {
            return 4.0f;
        }
        int slot = ASCII_CHAR_TO_SLOT.get(codePoint);
        if (slot >= 0) {
            ensureAsciiLoaded();
            if (mAsciiImage != null) {
                return mAsciiWidths[slot];
            }
        }
        BitmapGlyphData data = getGlyphData(codePoint);
        return data != null ? data.advance : -1f;
    }

    @Nullable
    public synchronized BitmapGlyphData getGlyphData(int codePoint) {
        if (codePoint == ' ') {
            return null;
        }
        if (mGlyphCache.containsKey(codePoint)) {
            return mGlyphCache.get(codePoint);
        }
        BitmapGlyphData data = loadGlyphData(codePoint);
        mGlyphCache.put(codePoint, data);
        return data;
    }

    @Nullable
    private BitmapGlyphData loadGlyphData(int codePoint) {
        int slot = ASCII_CHAR_TO_SLOT.get(codePoint);
        if (slot >= 0) {
            ensureAsciiLoaded();
            if (mAsciiImage != null && mAsciiCellW > 0 && mAsciiCellH > 0) {
                int col = slot & 15;
                int row = slot >>> 4;
                int x0 = col * mAsciiCellW;
                int y0 = row * mAsciiCellH;
                int[] pixels = new int[mAsciiCellW * mAsciiCellH];
                mAsciiImage.getRGB(x0, y0, mAsciiCellW, mAsciiCellH, pixels, 0, mAsciiCellW);
                float scale = 8.0f / mAsciiCellH;
                return new BitmapGlyphData(
                        mAsciiCellW, mAsciiCellH,
                        mAsciiWidths[slot],
                        scale, scale,
                        -7.0f,
                        pixels);
            }
        }
        if (codePoint >= 0 && codePoint <= 0xFFFF) {
            int page = codePoint >>> 8;
            BufferedImage sheet = loadUnicodePage(page);
            if (sheet != null) {
                int cellW = sheet.getWidth() / 16;
                int cellH = sheet.getHeight() / 16;
                if (cellW > 0 && cellH > 0) {
                    int idx = codePoint & 0xFF;
                    int col = idx & 15;
                    int row = idx >>> 4;
                    int x0 = col * cellW;
                    int y0 = row * cellH;
                    int[] full = new int[cellW * cellH];
                    sheet.getRGB(x0, y0, cellW, cellH, full, 0, cellW);

                    // Determine tight horizontal bounds
                    int left = cellW;
                    int right = -1;
                    for (int py = 0; py < cellH; py++) {
                        int off = py * cellW;
                        for (int px = 0; px < cellW; px++) {
                            if ((full[off + px] >>> 24) > 8) {
                                if (px < left) left = px;
                                if (px > right) right = px;
                            }
                        }
                    }
                    if (right < left) {
                        return null;
                    }
                    int gw = right - left + 1;
                    int[] cropped = new int[gw * cellH];
                    for (int py = 0; py < cellH; py++) {
                        System.arraycopy(full, py * cellW + left, cropped, py * gw, gw);
                    }
                    float scale = 8.0f / cellH;
                    float advance;
                    ensureGlyphSizesLoaded();
                    if (mGlyphSizes != null && codePoint < mGlyphSizes.length && mGlyphSizes[codePoint] != 0) {
                        int b = mGlyphSizes[codePoint] & 0xFF;
                        int start = b >>> 4;
                        int end = (b & 15) + 1;
                        advance = (end - start) * 0.5f + 1.0f;
                    } else {
                        advance = gw * scale + 1.0f;
                    }
                    return new BitmapGlyphData(gw, cellH, advance, scale, scale, -7.0f, cropped);
                }
            }
        }
        return null;
    }

    private boolean hasUnicodePageGlyph(int codePoint) {
        return getGlyphData(codePoint) != null;
    }

    private void ensureAsciiLoaded() {
        if (mAsciiLoaded) {
            return;
        }
        mAsciiLoaded = true;
        IResourceManager rm = Minecraft.getMinecraft().getResourceManager();
        if (rm == null) {
            return;
        }
        try (IResource res = rm.getResource(ASCII_TEXTURE);
             InputStream in = res.getInputStream()) {
            BufferedImage img = ImageIO.read(in);
            if (img == null) {
                return;
            }
            mAsciiImage = img;
            mAsciiCellW = img.getWidth() / 16;
            mAsciiCellH = img.getHeight() / 16;
            int[] rowBuf = new int[mAsciiCellW * mAsciiCellH];
            for (int slot = 0; slot < 256; slot++) {
                int col = slot & 15;
                int row = slot >>> 4;
                if (slot == 32) {
                    mAsciiWidths[slot] = 4.0f;
                    continue;
                }
                img.getRGB(col * mAsciiCellW, row * mAsciiCellH, mAsciiCellW, mAsciiCellH, rowBuf, 0, mAsciiCellW);
                int maxCol = -1;
                for (int cx = mAsciiCellW - 1; cx >= 0; cx--) {
                    boolean opaque = false;
                    for (int cy = 0; cy < mAsciiCellH; cy++) {
                        if ((rowBuf[cy * mAsciiCellW + cx] >>> 24) > 8) {
                            opaque = true;
                            break;
                        }
                    }
                    if (opaque) {
                        maxCol = cx;
                        break;
                    }
                }
                if (maxCol < 0) {
                    mAsciiWidths[slot] = 4.0f;
                } else {
                    float scale = 8.0f / mAsciiCellW;
                    mAsciiWidths[slot] = Math.round((maxCol + 1) * scale) + 1.0f;
                }
            }
        } catch (IOException e) {
            ModernUI.LOGGER.debug(ModernUI.MARKER, "Failed to load ascii.png bitmap font", e);
        }
    }

    private void ensureGlyphSizesLoaded() {
        if (mGlyphSizesLoaded) {
            return;
        }
        mGlyphSizesLoaded = true;
        IResourceManager rm = Minecraft.getMinecraft().getResourceManager();
        if (rm == null) {
            return;
        }
        try (IResource res = rm.getResource(GLYPH_SIZES);
             InputStream in = res.getInputStream()) {
            byte[] buf = new byte[65536];
            int total = 0;
            int read;
            while (total < buf.length && (read = in.read(buf, total, buf.length - total)) != -1) {
                total += read;
            }
            mGlyphSizes = buf;
        } catch (IOException ignored) {
        }
    }

    @Nullable
    private BufferedImage loadUnicodePage(int page) {
        if (mUnicodePages.containsKey(page)) {
            return mUnicodePages.get(page);
        }
        BufferedImage img = null;
        IResourceManager rm = Minecraft.getMinecraft().getResourceManager();
        if (rm != null) {
            ResourceLocation loc = new ResourceLocation(
                    String.format(Locale.ROOT, "textures/font/unicode_page_%02x.png", page));
            try (IResource res = rm.getResource(loc);
                 InputStream in = res.getInputStream()) {
                img = ImageIO.read(in);
            } catch (IOException ignored) {
            }
        }
        mUnicodePages.put(page, img);
        return img;
    }
}
