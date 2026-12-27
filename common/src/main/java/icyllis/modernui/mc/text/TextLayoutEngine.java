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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.io.File;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.FloatBuffer;
import java.text.Bidi;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The Modern UI text engine for Minecraft 1.7.10.
 */
public final class TextLayoutEngine {

    public static final TextLayoutEngine INSTANCE = new TextLayoutEngine();

    @Nullable
    public static volatile TextEngineBackend sBackend;

    public static final float DEFAULT_BASE_FONT_SIZE = 8;
    public static final float STANDARD_BASELINE_OFFSET = 7;

    public static volatile boolean sEnabled = true;
    public static volatile String sFirstFontFamily = "Inter Frozen Medium";
    public static volatile String[] sFallbackFontFamilyList = new String[0];
    public static volatile String[] sFontRegistrationList = new String[0];
    public static volatile float sBaseFontSize = DEFAULT_BASE_FONT_SIZE;
    public static volatile float sBaselineOffset = STANDARD_BASELINE_OFFSET;
    public static volatile float sShadowOffset = 0.8f;
    public static volatile boolean sAntiAliasing = true;
    public static volatile boolean sAutoHinting = true;
    public static volatile int sCacheLifespan = 6;

    public static volatile boolean sEmoji = true;
    public static volatile boolean sAllowShadow = true;
    public static volatile boolean sComputeDeviceFontSize = true;
    public static volatile int sDefaultFontBehavior = VanillaBitmapFont.BEHAVIOR_IGNORE_ALL;
    public static volatile String[] sDefaultFontRuleSet = new String[0];
    public static volatile float sBitmapOffset = 0.5f;

    static final int EMOJI_FONT = -2;
    static final int BITMAP_FONT = -3;
    private static final float EMOJI_SIZE = 9;
    private static final float EMOJI_SPACING = 1;
    private static final float EMOJI_ASCENT = 7.5f;

    private static final String FORMATTING_CODES = "0123456789abcdefklmnor";
    private static final char[] OBFUSCATED_CHARS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
    private static final int MAX_CACHE_SIZE = 8192;

    private FontCollection mFontCollection;
    private final GlyphManager mGlyphManager = new GlyphManager();
    private final VanillaBitmapFont mBitmapFont = new VanillaBitmapFont();
    private FontRenderContext mFrc;

    private int mResLevel;
    private boolean mFontsDirty = true;
    private boolean mCacheDirty;

    private final class Strike {

        final float res;
        final float fontSize;

        final float underlineOffset;
        final float underlineThickness;
        final float strikethroughOffset;
        final float strikethroughThickness;

        final int emojiSize;
        final int emojiAdvance;
        final int emojiOffsetX;
        final int emojiOffsetY;

        final HashMap<String, TextLayout> cache = new HashMap<>();

        Strike(float res) {
            this.res = res;
            fontSize = Math.max(1, Math.min(sBaseFontSize * res, 192));
            Font font = mFontCollection.getFont(0, Font.PLAIN, fontSize);
            LineMetrics metrics = font.getLineMetrics("Hg", mFrc);
            underlineOffset = Math.max(Math.round(metrics.getUnderlineOffset()), 1) / res;
            underlineThickness = Math.max(Math.round(metrics.getUnderlineThickness()), 1) / res;
            strikethroughOffset = Math.round(metrics.getStrikethroughOffset()) / res;
            strikethroughThickness = Math.max(Math.round(metrics.getStrikethroughThickness()), 1) / res;

            float scale = sBaseFontSize / DEFAULT_BASE_FONT_SIZE * res;
            emojiSize = Math.max(Math.round(EMOJI_SIZE * scale), 1);
            emojiAdvance = Math.round((EMOJI_SIZE + EMOJI_SPACING) * scale);
            emojiOffsetX = Math.round(EMOJI_SPACING * 0.5f * scale);
            emojiOffsetY = -Math.round(EMOJI_ASCENT * scale);
        }
    }

    private Strike mDefaultStrike;
    private final HashMap<Float, Strike> mStrikes = new HashMap<>();
    private long mLastCleanup;
    private final HashMap<Integer, int[]> mObfuscatedGlyphs = new HashMap<>();
    private final Random mRandom = new Random();
    private final BreakIterator mLineBreaker = BreakIterator.getLineInstance(Locale.ROOT);
    private final FloatBuffer mModelViewBuf = BufferUtils.createFloatBuffer(16);

    private TextLayoutEngine() {
    }

    public synchronized void markDirty() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            backend.markDirty();
            return;
        }
        mFontsDirty = true;
        mCacheDirty = true;
    }

    public synchronized void onResourceReload() {
        mBitmapFont.reload();
        mCacheDirty = true;
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            backend.markDirty();
        }
    }

    public synchronized void updateBitmapRuleSet(@Nullable String[] rules) {
        mBitmapFont.setRuleSet(rules);
        mCacheDirty = true;
    }

    public synchronized void onRenderTick() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            backend.onRenderTick();
            return;
        }
        if (!sEnabled) {
            // Defer GlyphManager & FontCollection initialization while disabled, and release
            // GPU atlases if the user toggled the Modern Text Engine off at runtime.
            if (mResLevel != 0 || mGlyphManager.getAtlasCount() > 0) {
                mGlyphManager.clear();
                mStrikes.clear();
                mObfuscatedGlyphs.clear();
                mDefaultStrike = null;
                mResLevel = 0;
                mCacheDirty = true;
            }
            return;
        }
        int level = computeResLevel();
        if (mFontsDirty || mCacheDirty || level != mResLevel) {
            reload(level, true);
        }
        long now = Minecraft.getSystemTime();
        if (now - mLastCleanup >= 1000) {
            mLastCleanup = now;
            cleanup(now - sCacheLifespan * 1000L);
        }
    }

    private static int computeResLevel() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null || mc.displayWidth <= 0) {
            return 2;
        }
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        return Math.max(1, Math.min(scale, 8));
    }

    private void ensureInitialized() {
        if (mResLevel == 0) {
            reload(computeResLevel(), false);
        }
    }

    private void reload(int resLevel, boolean renderThread) {
        if (mFontsDirty || mFontCollection == null) {
            List<String> families = new ArrayList<>();
            families.add(sFirstFontFamily);
            String[] fallbacks = sFallbackFontFamilyList;
            if (fallbacks != null) {
                families.addAll(Arrays.asList(fallbacks));
            }
            FontCollection.registerFonts(getFontSources(sFontRegistrationList));
            mFontCollection = FontCollection.create(families);
            mBitmapFont.reload();
            mBitmapFont.setRuleSet(sDefaultFontRuleSet);
            mFontsDirty = false;
        }
        mResLevel = resLevel;
        mFrc = new FontRenderContext(null, sAntiAliasing, !sAutoHinting);
        if (renderThread) {
            mGlyphManager.clear();
        }
        mGlyphManager.setRenderContext(mFrc, sAntiAliasing);
        mStrikes.clear();
        mObfuscatedGlyphs.clear();
        mCacheDirty = false;

        mDefaultStrike = new Strike(resLevel);
        mStrikes.put((float) resLevel, mDefaultStrike);
        ModernUI.LOGGER.debug(ModernUI.MARKER, "Text engine reloaded, resolution level: {}, font size: {}",
                resLevel, mDefaultStrike.fontSize);
    }

    private void cleanup(long expiredTime) {
        for (Iterator<Strike> strikes = mStrikes.values().iterator(); strikes.hasNext(); ) {
            Strike strike = strikes.next();
            if (strike.cache.size() > MAX_CACHE_SIZE) {
                strike.cache.clear();
            } else {
                strike.cache.values().removeIf(layout -> layout.mLastAccess < expiredTime);
            }
            if (strike.cache.isEmpty() && strike != mDefaultStrike) {
                strikes.remove();
            }
        }
    }

    @Nonnull
    private Strike getStrike(float res) {
        res = Math.max(Math.round(res * 4) / 4f, 0.25f);
        Strike strike = mStrikes.get(res);
        if (strike == null) {
            strike = new Strike(res);
            mStrikes.put(res, strike);
        }
        return strike;
    }

    @Nonnull
    public synchronized TextLayout lookup(@Nonnull String text) {
        ensureInitialized();
        return lookup(mDefaultStrike, text);
    }

    @Nonnull
    private TextLayout lookup(@Nonnull Strike strike, @Nonnull String text) {
        TextLayout layout = strike.cache.get(text);
        if (layout == null) {
            layout = createLayout(strike, text);
            strike.cache.put(text, layout);
        }
        layout.mLastAccess = Minecraft.getSystemTime();
        return layout;
    }

    private static int toAwtStyle(int flags) {
        int style = Font.PLAIN;
        if ((flags & TextLayout.BOLD) != 0) {
            style |= Font.BOLD;
        }
        if ((flags & TextLayout.ITALIC) != 0) {
            style |= Font.ITALIC;
        }
        return style;
    }

    private static final class GlyphList {

        int count;
        int[] fontIndices = new int[16];
        int[] glyphCodes = new int[16];
        int[] flags = new int[16];
        int[] rgbColors;
        float[] positions = new float[16];
        float[] advances = new float[16];

        void add(int fontIndex, int glyphCode, int flag, int rgb, float position, float advance) {
            if (count == glyphCodes.length) {
                int n = count << 1;
                fontIndices = Arrays.copyOf(fontIndices, n);
                glyphCodes = Arrays.copyOf(glyphCodes, n);
                flags = Arrays.copyOf(flags, n);
                if (rgbColors != null) {
                    rgbColors = Arrays.copyOf(rgbColors, n);
                }
                positions = Arrays.copyOf(positions, n);
                advances = Arrays.copyOf(advances, n);
            }
            if ((flag & TextLayout.COLOR_RGB) != 0) {
                if (rgbColors == null) {
                    rgbColors = new int[glyphCodes.length];
                }
                rgbColors[count] = rgb;
            }
            fontIndices[count] = fontIndex;
            glyphCodes[count] = glyphCode;
            flags[count] = flag;
            positions[count] = position;
            advances[count] = advance;
            count++;
        }
    }

    /**
     * Parses a GTNH / Spigot 24-bit RGB sequence {@code §x§R§R§G§G§B§B} starting at {@code pos},
     * returning {@code 0x00RRGGBB} or {@code -1} if invalid.
     */
    public static int parseSectionX(@Nonnull CharSequence text, int pos) {
        if (pos + 14 > text.length() || text.charAt(pos) != '\u00a7') {
            return -1;
        }
        char x = text.charAt(pos + 1);
        if (x != 'x' && x != 'X') {
            return -1;
        }
        int rgb = 0;
        for (int k = 0; k < 6; k++) {
            int idx = pos + 2 + k * 2;
            if (text.charAt(idx) != '\u00a7') {
                return -1;
            }
            int nibble = Character.digit(text.charAt(idx + 1), 16);
            if (nibble < 0) {
                return -1;
            }
            rgb = (rgb << 4) | nibble;
        }
        return rgb;
    }

    /**
     * Returns the length of an extended GTNH/Hodgepodge/Angelica formatting sequence starting at
     * {@code pos} ({@code text.charAt(pos) == '§'}), or {@code 0} if not an extended code.
     */
    public static int extendedFormatLength(@Nonnull CharSequence text, int pos) {
        final int len = text.length();
        if (pos + 1 >= len || text.charAt(pos) != '\u00a7') {
            return 0;
        }
        char next = Character.toLowerCase(text.charAt(pos + 1));
        if (next == 'x' && parseSectionX(text, pos) >= 0) {
            return 14;
        }
        if (next == 'g' && pos + 30 <= len
                && parseSectionX(text, pos + 2) >= 0
                && parseSectionX(text, pos + 16) >= 0) {
            return 30;
        }
        if (next == 'u') {
            if (pos + 16 <= len && parseSectionX(text, pos + 2) >= 0) {
                return 16;
            }
            if (pos + 4 <= len && text.charAt(pos + 2) == '\u00a7'
                    && Character.digit(text.charAt(pos + 3), 16) >= 0) {
                return 4;
            }
            return 2;
        }
        if (next == 'q' || next == 'z' || next == 'v') {
            return 2;
        }
        return 0;
    }

    private static void applyGradientSpan(int[] rgbColors, int start, int end, int c0, int c1) {
        int span = end - start;
        if (span <= 0) {
            return;
        }
        if (span == 1) {
            rgbColors[start] = c0;
            return;
        }
        int r0 = (c0 >> 16) & 0xFF, g0 = (c0 >> 8) & 0xFF, b0 = c0 & 0xFF;
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        float inv = 1.0f / (span - 1);
        for (int idx = 0; idx < span; idx++) {
            float t = idx * inv;
            int r = Math.round(r0 + (r1 - r0) * t);
            int g = Math.round(g0 + (g1 - g0) * t);
            int b = Math.round(b0 + (b1 - b0) * t);
            rgbColors[start + idx] = (r << 16) | (g << 8) | b;
        }
    }

    @Nonnull
    private TextLayout createLayout(@Nonnull Strike strike, @Nonnull String text) {
        final int len = text.length();
        final float[] charAdvances = new float[len];

        final char[] plain = new char[len];
        final int[] toOrig = new int[len];
        final int[] styles = new int[len];
        int[] plainRgb = null;
        int n = 0;
        int style = TextLayout.COLOR_DEFAULT;
        int currentRgb = 0;
        boolean inGradient = false;
        int gradStartRgb = 0;
        int gradEndRgb = 0;
        int gradPlainStart = 0;
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                char next = Character.toLowerCase(text.charAt(i + 1));
                int extLen = extendedFormatLength(text, i);
                if (extLen > 0) {
                    if (next == 'x') {
                        if (inGradient) {
                            applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                            inGradient = false;
                        }
                        currentRgb = parseSectionX(text, i);
                        style = TextLayout.COLOR_DEFAULT | TextLayout.COLOR_RGB;
                    } else if (next == 'g') {
                        if (inGradient) {
                            applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                        }
                        gradStartRgb = parseSectionX(text, i + 2);
                        gradEndRgb = parseSectionX(text, i + 16);
                        gradPlainStart = n;
                        inGradient = true;
                        currentRgb = gradStartRgb;
                        style = TextLayout.COLOR_DEFAULT | TextLayout.COLOR_RGB;
                        if (plainRgb == null) {
                            plainRgb = new int[len];
                        }
                    }
                    // §u (drop shadow color) and §q/§z/§v (effects) are safely consumed
                    i += extLen - 1;
                    continue;
                }
                int code = FORMATTING_CODES.indexOf(next);
                if (code >= 0 && code < 16) {
                    if (inGradient) {
                        applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                        inGradient = false;
                    }
                    style = code;
                } else if (code == 16) {
                    style |= TextLayout.OBFUSCATED;
                } else if (code == 17) {
                    style |= TextLayout.BOLD;
                } else if (code == 18) {
                    style |= TextLayout.STRIKETHROUGH;
                } else if (code == 19) {
                    style |= TextLayout.UNDERLINE;
                } else if (code == 20) {
                    style |= TextLayout.ITALIC;
                } else if (code == 21) {
                    if (inGradient) {
                        applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                        inGradient = false;
                    }
                    style = TextLayout.COLOR_DEFAULT;
                }
                i++;
                continue;
            }
            if (c < 0x20 || c == 0x7F) {
                continue;
            }
            plain[n] = c;
            toOrig[n] = i;
            styles[n] = style;
            if ((style & TextLayout.COLOR_RGB) != 0) {
                if (plainRgb == null) {
                    plainRgb = new int[len];
                }
                plainRgb[n] = currentRgb;
            }
            n++;
        }
        if (inGradient) {
            applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
        }

        final GlyphList glyphs = new GlyphList();
        float pen = 0;
        if (n > 0) {
            if (!Bidi.requiresBidi(plain, 0, n)) {
                pen = layoutRun(strike, plain, 0, n, false, styles, plainRgb, toOrig, charAdvances, glyphs, pen);
            } else {
                Bidi bidi = new Bidi(plain, 0, null, 0, n, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT);
                int runCount = bidi.getRunCount();
                byte[] levels = new byte[runCount];
                Integer[] runs = new Integer[runCount];
                for (int r = 0; r < runCount; r++) {
                    levels[r] = (byte) bidi.getRunLevel(r);
                    runs[r] = r;
                }
                Bidi.reorderVisually(levels, 0, runs, 0, runCount);
                for (int i = 0; i < runCount; i++) {
                    int r = runs[i];
                    pen = layoutRun(strike, plain, bidi.getRunStart(r), bidi.getRunLimit(r),
                            (bidi.getRunLevel(r) & 1) != 0,
                            styles, plainRgb, toOrig, charAdvances, glyphs, pen);
                }
            }
        }

        final float invRes = 1.0f / strike.res;
        for (int i = 0; i < len; i++) {
            charAdvances[i] *= invRes;
        }
        for (int i = 0; i < glyphs.count; i++) {
            glyphs.positions[i] *= invRes;
            glyphs.advances[i] *= invRes;
        }
        return new TextLayout(pen * invRes, charAdvances, glyphs.count,
                glyphs.fontIndices, glyphs.glyphCodes, glyphs.flags, glyphs.rgbColors,
                glyphs.positions, glyphs.advances);
    }

    private float layoutRun(Strike strike, char[] plain, int start, int limit, boolean rtl,
                            int[] styles, @Nullable int[] plainRgb, int[] toOrig, float[] charAdvances,
                            GlyphList glyphs, float pen) {
        final FontCollection fonts = mFontCollection;
        final EmojiData emojis = sEmoji ? EmojiData.getInstance() : null;
        final int[] emojiId = new int[1];
        List<int[]> segments = new ArrayList<>();
        int segStart = start;
        int segFont = -1;
        int segStyle = -1;
        for (int i = start; i < limit; ) {
            if (emojis != null) {
                int length = emojis.match(plain, i, limit, emojiId);
                if (length > 0) {
                    if (segFont != -1 && segStart < i) {
                        segments.add(new int[]{segStart, i, segFont, segStyle});
                    }
                    segments.add(new int[]{i, i + length, EMOJI_FONT, emojiId[0]});
                    i += length;
                    segStart = i;
                    segFont = -1;
                    segStyle = -1;
                    continue;
                }
            }
            int cp = Character.codePointAt(plain, i, limit);
            int count = Character.charCount(cp);
            if (isInvisible(cp)) {
                if (segFont != -1 && segStart < i) {
                    segments.add(new int[]{segStart, i, segFont, segStyle});
                }
                i += count;
                segStart = i;
                segFont = -1;
                segStyle = -1;
                continue;
            }
            int fontIndex = fonts.getFontIndex(cp);
            if (sDefaultFontBehavior != VanillaBitmapFont.BEHAVIOR_IGNORE_ALL) {
                boolean ttHas = fonts.getFont(fontIndex, Font.PLAIN, 1f).canDisplay(cp);
                if (mBitmapFont.shouldUseBitmap(cp, sDefaultFontBehavior, ttHas)) {
                    if (segFont != -1 && segStart < i) {
                        segments.add(new int[]{segStart, i, segFont, segStyle});
                    }
                    segments.add(new int[]{i, i + count, BITMAP_FONT, cp});
                    i += count;
                    segStart = i;
                    segFont = -1;
                    segStyle = -1;
                    continue;
                }
            }
            int awtStyle = toAwtStyle(styles[i]);
            if (segFont == -1) {
                segFont = fontIndex;
                segStyle = awtStyle;
            } else if (fontIndex != segFont || awtStyle != segStyle) {
                if (!Character.isWhitespace(cp) || awtStyle != segStyle) {
                    segments.add(new int[]{segStart, i, segFont, segStyle});
                    segStart = i;
                    segFont = fontIndex;
                    segStyle = awtStyle;
                }
            }
            i += count;
        }
        if (segFont != -1 && segStart < limit) {
            segments.add(new int[]{segStart, limit, segFont, segStyle});
        }

        final int layoutFlags = rtl ? Font.LAYOUT_RIGHT_TO_LEFT : Font.LAYOUT_LEFT_TO_RIGHT;
        final int size = segments.size();
        for (int s = 0; s < size; s++) {
            int[] seg = segments.get(rtl ? size - 1 - s : s);
            final int segBegin = seg[0];
            final int segEnd = seg[1];
            final int fontIndex = seg[2];
            if (fontIndex == EMOJI_FONT) {
                charAdvances[toOrig[segBegin]] += strike.emojiAdvance;
                int rgb = plainRgb != null ? plainRgb[segBegin] : 0;
                glyphs.add(EMOJI_FONT, seg[3], styles[segBegin], rgb, pen, strike.emojiAdvance);
                pen += strike.emojiAdvance;
                continue;
            }
            if (fontIndex == BITMAP_FONT) {
                int cp = seg[3];
                float advGui = mBitmapFont.getAdvance(cp);
                if (advGui < 0) {
                    advGui = 4.0f;
                }
                if ((styles[segBegin] & TextLayout.BOLD) != 0) {
                    advGui += 1.0f;
                }
                float advDev = advGui * (sBaseFontSize / DEFAULT_BASE_FONT_SIZE) * strike.res;
                charAdvances[toOrig[segBegin]] += advDev;
                int rgb = plainRgb != null ? plainRgb[segBegin] : 0;
                glyphs.add(BITMAP_FONT, cp, styles[segBegin], rgb, pen, advDev);
                pen += advDev;
                continue;
            }
            final int awtStyle = seg[3];
            Font font = fonts.getFont(fontIndex, awtStyle, strike.fontSize);
            GlyphVector vector = font.layoutGlyphVector(mFrc, plain, segBegin, segEnd, layoutFlags);
            int numGlyphs = vector.getNumGlyphs();
            for (int g = 0; g < numGlyphs; g++) {
                int charIndex = segBegin + vector.getGlyphCharIndex(g);
                if (charIndex < segBegin || charIndex >= segEnd) {
                    charIndex = segBegin;
                }
                float x = (float) vector.getGlyphPosition(g).getX();
                float advance = vector.getGlyphMetrics(g).getAdvanceX();
                charAdvances[toOrig[charIndex]] += advance;
                int rgb = plainRgb != null ? plainRgb[charIndex] : 0;
                glyphs.add(fontIndex, vector.getGlyphCode(g), styles[charIndex], rgb, pen + x, advance);
            }
            pen += (float) vector.getGlyphPosition(numGlyphs).getX();
        }
        return pen;
    }

    @Nonnull
    private GlyphManager.GlyphInfo lookupGlyph(Strike strike, int fontIndex, int flags, int glyphCode) {
        if (fontIndex == EMOJI_FONT) {
            EmojiData data = EmojiData.getInstance();
            if (data == null) {
                return GlyphManager.GlyphInfo.EMPTY;
            }
            return mGlyphManager.lookupEmoji(data, glyphCode, strike.emojiSize, strike.emojiOffsetX, strike.emojiOffsetY);
        }
        if (fontIndex == BITMAP_FONT) {
            if (glyphCode == ' ') {
                return GlyphManager.GlyphInfo.EMPTY;
            }
            return mGlyphManager.lookupBitmapGlyph(mBitmapFont, glyphCode);
        }
        if ((glyphCode & 0xFFFF) >= TextLayout.INVISIBLE_GLYPH) {
            return GlyphManager.GlyphInfo.EMPTY;
        }
        int awtStyle = toAwtStyle(flags);
        Font font = mFontCollection.getFont(fontIndex, awtStyle, strike.fontSize);
        return mGlyphManager.lookupGlyph(font, fontIndex, awtStyle, glyphCode);
    }

    @Nullable
    private GlyphManager.GlyphInfo randomObfuscatedGlyph(Strike strike, int fontIndex, int flags) {
        int awtStyle = toAwtStyle(flags);
        int key = (fontIndex << 4) | awtStyle;
        int[] codes = mObfuscatedGlyphs.get(key);
        if (codes == null) {
            Font font = mFontCollection.getFont(fontIndex, awtStyle, strike.fontSize);
            GlyphVector vector = font.createGlyphVector(mFrc, OBFUSCATED_CHARS);
            codes = vector.getGlyphCodes(0, vector.getNumGlyphs(), null);
            mObfuscatedGlyphs.put(key, codes);
        }
        if (codes.length == 0) {
            return null;
        }
        return lookupGlyph(strike, fontIndex, flags, codes[mRandom.nextInt(codes.length)]);
    }

    public synchronized float drawText(@Nonnull String text, float x, float y,
                                       float r, float g, float b, float a,
                                       boolean shadow, int[] colorCode) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.drawText(text, x, y, r, g, b, a, shadow, colorCode);
        }
        ensureInitialized();
        Strike strike = mDefaultStrike;
        if (sComputeDeviceFontSize) {
            float scale = detectUniform2DScale();
            if (scale > 0.0f && Math.abs(scale - 1.0f) > 0.05f) {
                strike = getStrike(mResLevel * scale);
            }
        }
        if (shadow && !sAllowShadow) {
            return lookup(strike, text).mAdvance;
        }
        return drawText(strike, text, x, y, r, g, b, a, shadow, colorCode);
    }

    private static final MethodHandle GL_GET_FLOAT = resolveGlGetFloat();

    private static MethodHandle resolveGlGetFloat() {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodType type = MethodType.methodType(void.class, int.class, FloatBuffer.class);
        try {
            return lookup.findStatic(GL11.class, "glGetFloatv", type);
        } catch (Throwable ignored) {
        }
        try {
            return lookup.findStatic(GL11.class, "glGetFloat", type);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private float detectUniform2DScale() {
        if (GL_GET_FLOAT == null) {
            return 0.0f;
        }
        mModelViewBuf.clear();
        try {
            GL_GET_FLOAT.invokeExact(GL11.GL_MODELVIEW_MATRIX, mModelViewBuf);
        } catch (Throwable t) {
            return 0.0f;
        }
        float m00 = mModelViewBuf.get(0);
        float m10 = mModelViewBuf.get(1);
        float m20 = mModelViewBuf.get(2);
        float m01 = mModelViewBuf.get(4);
        float m11 = mModelViewBuf.get(5);
        float m21 = mModelViewBuf.get(6);
        if (Math.abs(m10) > 1e-3f || Math.abs(m20) > 1e-3f
                || Math.abs(m01) > 1e-3f || Math.abs(m21) > 1e-3f) {
            return 0.0f;
        }
        if (m00 <= 0.25f || m00 >= 4.0f || Math.abs(m00 - m11) > 1e-3f) {
            return 0.0f;
        }
        return m00;
    }

    public synchronized float drawScaledText(@Nonnull String text, float x, float y, int color,
                                             boolean shadow, float scale) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.drawScaledText(text, x, y, color, shadow, scale);
        }
        ensureInitialized();
        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }
        final Strike strike = getStrike(mResLevel * scale);
        final float actualScale = strike.res / mResLevel;
        float a = (color >>> 24) / 255.0f;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0.0f);
        GL11.glScalef(actualScale, actualScale, 1.0f);
        float advance;
        if (shadow) {
            int sc = (color & 0xFCFCFC) >> 2;
            float offset = Math.max(Math.round(sShadowOffset * strike.res), 1) / strike.res;
            drawText(strike, text, offset, offset,
                    (sc >> 16 & 0xFF) / 255.0f, (sc >> 8 & 0xFF) / 255.0f, (sc & 0xFF) / 255.0f, a,
                    true, DEFAULT_COLOR_CODES);
        }
        advance = drawText(strike, text, 0, 0,
                (color >> 16 & 0xFF) / 255.0f, (color >> 8 & 0xFF) / 255.0f, (color & 0xFF) / 255.0f, a,
                false, DEFAULT_COLOR_CODES);
        GL11.glPopMatrix();
        return advance * actualScale;
    }

    public synchronized float getScaledAdvance(@Nonnull String text, float scale) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getScaledAdvance(text, scale);
        }
        ensureInitialized();
        final Strike strike = getStrike(mResLevel * scale);
        return lookup(strike, text).mAdvance * (strike.res / mResLevel);
    }

    private static final int[] DEFAULT_COLOR_CODES = new int[32];

    static {
        for (int i = 0; i < 32; ++i) {
            int j = (i >> 3 & 1) * 85;
            int k = (i >> 2 & 1) * 170 + j;
            int l = (i >> 1 & 1) * 170 + j;
            int i1 = (i & 1) * 170 + j;
            if (i == 6) {
                k += 85;
            }
            if (i >= 16) {
                k /= 4;
                l /= 4;
                i1 /= 4;
            }
            DEFAULT_COLOR_CODES[i] = (k & 255) << 16 | (l & 255) << 8 | i1 & 255;
        }
    }

    private float drawText(@Nonnull Strike strike, @Nonnull String text, float x, float y,
                           float r, float g, float b, float a,
                           boolean shadow, int[] colorCode) {
        final TextLayout layout = lookup(strike, text);
        final int count = layout.mGlyphCount;
        if (count == 0) {
            return layout.mAdvance;
        }
        GlyphManager.GlyphInfo[] infos = layout.mGlyphInfos;
        if (infos == null) {
            infos = new GlyphManager.GlyphInfo[count];
            for (int i = 0; i < count; i++) {
                infos[i] = lookupGlyph(strike, layout.mFontIndices[i], layout.mFlags[i], layout.mGlyphCodes[i]);
            }
            layout.mGlyphInfos = infos;
        }

        final float invRes = 1.0f / strike.res;
        final float baseline = y + sBaselineOffset;
        final float bitmapScale = sBaseFontSize / DEFAULT_BASE_FONT_SIZE;

        final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        final boolean tex2d = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        if (!tex2d) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
        }
        if (!blend) {
            GL11.glEnable(GL11.GL_BLEND);
        }
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

        final Tessellator tess = Tessellator.instance;
        int boundTexture = 0;
        boolean building = false;
        for (int i = 0; i < count; i++) {
            final int flags = layout.mFlags[i];
            GlyphManager.GlyphInfo glyph = infos[i];
            final boolean emoji = layout.mFontIndices[i] == EMOJI_FONT;
            final boolean bitmap = layout.mFontIndices[i] == BITMAP_FONT;
            if (emoji && shadow) {
                continue;
            }
            if (!emoji && !bitmap && (flags & TextLayout.OBFUSCATED) != 0 && glyph.texture != 0) {
                GlyphManager.GlyphInfo random = randomObfuscatedGlyph(strike, layout.mFontIndices[i], flags);
                if (random != null && random.texture != 0) {
                    glyph = random;
                }
            }
            if (glyph.texture == 0) {
                continue;
            }
            if (glyph.texture != boundTexture) {
                if (building) {
                    tess.draw();
                }
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, glyph.texture);
                boundTexture = glyph.texture;
                tess.startDrawingQuads();
                building = true;
            }
            final int colorIndex = flags & TextLayout.COLOR_MASK;
            float cr = r, cg = g, cb = b;
            if (emoji) {
                cr = cg = cb = 1.0f;
            } else if ((flags & TextLayout.COLOR_RGB) != 0 && layout.mRgbColors != null) {
                int color = layout.mRgbColors[i];
                if (shadow) {
                    color = (color & 0xFCFCFC) >> 2;
                }
                cr = (color >> 16 & 0xFF) / 255.0f;
                cg = (color >> 8 & 0xFF) / 255.0f;
                cb = (color & 0xFF) / 255.0f;
            } else if (colorIndex < 16) {
                int color = colorCode[shadow ? colorIndex + 16 : colorIndex];
                cr = (color >> 16 & 0xFF) / 255.0f;
                cg = (color >> 8 & 0xFF) / 255.0f;
                cb = (color & 0xFF) / 255.0f;
            }
            final float x0, y0, x1, y1;
            if (bitmap) {
                float scale = (8.0f / Math.max(glyph.height, 1)) * bitmapScale;
                x0 = x + layout.mPositions[i] + sBitmapOffset;
                y0 = baseline + glyph.offsetY * bitmapScale;
                x1 = x0 + glyph.width * scale;
                y1 = y0 + glyph.height * scale;
            } else {
                x0 = x + layout.mPositions[i] + glyph.offsetX * invRes;
                y0 = baseline + glyph.offsetY * invRes;
                x1 = x0 + glyph.width * invRes;
                y1 = y0 + glyph.height * invRes;
            }
            tess.setColorRGBA_F(cr, cg, cb, a);
            tess.addVertexWithUV(x0, y1, 0.0, glyph.u0, glyph.v1);
            tess.addVertexWithUV(x1, y1, 0.0, glyph.u1, glyph.v1);
            tess.addVertexWithUV(x1, y0, 0.0, glyph.u1, glyph.v0);
            tess.addVertexWithUV(x0, y0, 0.0, glyph.u0, glyph.v0);
        }
        if (building) {
            tess.draw();
        }

        if (layout.mHasDecorations) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            tess.startDrawingQuads();
            for (int i = 0; i < count; i++) {
                final int flags = layout.mFlags[i];
                if ((flags & (TextLayout.UNDERLINE | TextLayout.STRIKETHROUGH)) == 0) {
                    continue;
                }
                final int colorIndex = flags & TextLayout.COLOR_MASK;
                float cr = r, cg = g, cb = b;
                if ((flags & TextLayout.COLOR_RGB) != 0 && layout.mRgbColors != null) {
                    int color = layout.mRgbColors[i];
                    if (shadow) {
                        color = (color & 0xFCFCFC) >> 2;
                    }
                    cr = (color >> 16 & 0xFF) / 255.0f;
                    cg = (color >> 8 & 0xFF) / 255.0f;
                    cb = (color & 0xFF) / 255.0f;
                } else if (colorIndex < 16) {
                    int color = colorCode[shadow ? colorIndex + 16 : colorIndex];
                    cr = (color >> 16 & 0xFF) / 255.0f;
                    cg = (color >> 8 & 0xFF) / 255.0f;
                    cb = (color & 0xFF) / 255.0f;
                }
                final float x0 = x + layout.mPositions[i];
                final float x1 = x0 + layout.mGlyphAdvances[i];
                if ((flags & TextLayout.UNDERLINE) != 0) {
                    float y0 = baseline + strike.underlineOffset;
                    rect(tess, x0, y0, x1, y0 + strike.underlineThickness, cr, cg, cb, a);
                }
                if ((flags & TextLayout.STRIKETHROUGH) != 0) {
                    float y0 = baseline + strike.strikethroughOffset;
                    rect(tess, x0, y0, x1, y0 + strike.strikethroughThickness, cr, cg, cb, a);
                }
            }
            tess.draw();
            if (tex2d) {
                GL11.glEnable(GL11.GL_TEXTURE_2D);
            }
        } else if (!tex2d) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }

        if (!blend) {
            GL11.glDisable(GL11.GL_BLEND);
        }
        GL11.glColor4f(r, g, b, a);
        return layout.mAdvance;
    }

    private static void rect(Tessellator tess, float x0, float y0, float x1, float y1,
                             float r, float g, float b, float a) {
        tess.setColorRGBA_F(r, g, b, a);
        tess.addVertex(x0, y1, 0.0);
        tess.addVertex(x1, y1, 0.0);
        tess.addVertex(x1, y0, 0.0);
        tess.addVertex(x0, y0, 0.0);
    }

    public float getShadowOffset() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getShadowOffset();
        }
        int res = Math.max(mResLevel, 1);
        return Math.max(Math.round(sShadowOffset * res), 1) / (float) res;
    }

    private static int ceil(float v) {
        return (int) Math.ceil(v - 0.001f);
    }

    public int getStringWidth(@Nullable String text) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getStringWidth(text);
        }
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return ceil(lookup(text).mAdvance);
    }

    public int getCharWidth(char c) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getCharWidth(c);
        }
        if (c == '\u00a7') {
            return -1;
        }
        return ceil(lookup(String.valueOf(c)).mAdvance);
    }

    @Nonnull
    public String trimStringToWidth(@Nonnull String text, int width, boolean reverse) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.trimStringToWidth(text, width, reverse);
        }
        final int len = text.length();
        if (len == 0) {
            return text;
        }
        final float[] advances = lookup(text).mCharAdvances;
        float sum = 0;
        if (!reverse) {
            int i = 0;
            for (; i < len; i++) {
                sum += advances[i];
                if (sum > width + 0.001f) {
                    break;
                }
            }
            if (i > 0 && i < len) {
                char last = text.charAt(i - 1);
                if (last == '\u00a7' || Character.isHighSurrogate(last)) {
                    i--;
                }
            }
            return text.substring(0, i);
        } else {
            int i = len;
            for (; i > 0; i--) {
                sum += advances[i - 1];
                if (sum > width + 0.001f) {
                    break;
                }
            }
            if (i > 0 && i < len) {
                if (text.charAt(i - 1) == '\u00a7' || Character.isLowSurrogate(text.charAt(i))) {
                    i++;
                }
            }
            return text.substring(Math.min(i, len));
        }
    }

    public int sizeStringToWidth(@Nonnull String str, int wrapWidth) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.sizeStringToWidth(str, wrapWidth);
        }
        final int len = str.length();
        if (len == 0) {
            return 0;
        }
        final float[] advances = lookup(str).mCharAdvances;
        float width = 0;
        int k = 0;
        for (; k < len; ++k) {
            char c = str.charAt(k);
            if (c == '\n') {
                return k;
            }
            if (c == '\u00a7' && k < len - 1) {
                ++k;
                continue;
            }
            width += advances[k];
            if (width > wrapWidth + 0.001f) {
                break;
            }
        }
        if (k == len) {
            return k;
        }
        int breakIndex = findLineBreak(str, k);
        if (breakIndex >= len) {
            // Only trailing whitespace remains; keep it on this line instead of emitting an empty line
            return len;
        }
        if (breakIndex > 0) {
            return str.charAt(breakIndex - 1) == ' ' ? breakIndex - 1 : breakIndex;
        }
        if (k > 0 && k < len && Character.isLowSurrogate(str.charAt(k))) {
            k--;
        }
        if (k == 0 && str.charAt(0) != '\n') {
            k = Character.charCount(str.codePointAt(0));
        }
        return k;
    }

    /**
     * Returns whether {@code c} is a line-end space character that can be stripped from wrapped
     * line endings (matching upstream ModernUI {@code LineBreaker.isLineEndSpace}).
     */
    public static boolean isLineEndSpace(char c) {
        return c == ' ' || c == '\t' || c == '\u1680'
                || (c >= '\u2000' && c <= '\u2006')
                || (c >= '\u2008' && c <= '\u200A')
                || c == '\u205F' || c == '\u3000';
    }

    /**
     * Strips trailing line-end spaces from wrapped lines while preserving intentional empty lines.
     */
    @Nonnull
    public static List<String> stripWrappedLineEndSpaces(@Nonnull List<String> lines) {
        final int n = lines.size();
        if (n <= 1) {
            return lines;
        }
        ArrayList<String> out = null;
        for (int i = 0; i < n; i++) {
            String line = lines.get(i);
            if (line == null || line.isEmpty()) {
                if (out != null) {
                    out.add(line);
                }
                continue;
            }
            int end = line.length();
            while (end > 0 && isLineEndSpace(line.charAt(end - 1))) {
                end--;
            }
            if (end != line.length()) {
                if (out == null) {
                    out = new ArrayList<>(n);
                    for (int j = 0; j < i; j++) {
                        out.add(lines.get(j));
                    }
                }
                out.add(line.substring(0, end));
            } else if (out != null) {
                out.add(line);
            }
        }
        return out != null ? out : lines;
    }

    public synchronized int findLineBreak(@Nonnull String text, int limit) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.findLineBreak(text, limit);
        }
        final int len = text.length();
        if (limit <= 0) {
            return -1;
        }
        while (limit < len && Character.isWhitespace(text.charAt(limit)) && text.charAt(limit) != '\n') {
            limit++;
        }
        if (limit >= len) {
            return len;
        }
        final BreakIterator breaker = mLineBreaker;
        breaker.setText(text);
        int b = breaker.isBoundary(limit) ? limit : breaker.preceding(limit);
        while (b != BreakIterator.DONE && b > 0) {
            if (text.charAt(b - 1) != '\u00a7' && !isInsideEmojiSequence(text, b)) {
                return b;
            }
            b = breaker.preceding(b);
        }
        return -1;
    }

    private static boolean isInvisible(int cp) {
        return (cp >= 0xFE00 && cp <= 0xFE0F) ||
                (cp >= 0xE0100 && cp <= 0xE01EF) ||
                (cp >= 0xE0020 && cp <= 0xE007F) || cp == 0xE0001 ||
                (cp >= 0x180B && cp <= 0x180F) ||
                cp == 0xFEFF;
    }

    private static boolean isInsideEmojiSequence(@Nonnull String text, int index) {
        if (index <= 0 || index >= text.length()) {
            return false;
        }
        if (text.charAt(index - 1) == EmojiData.ZERO_WIDTH_JOINER) {
            return true;
        }
        int cp = text.codePointAt(index);
        return cp == EmojiData.ZERO_WIDTH_JOINER ||
                cp == EmojiData.VARIATION_SELECTOR_15 || cp == EmojiData.VARIATION_SELECTOR_16 ||
                cp == EmojiData.COMBINING_ENCLOSING_KEYCAP ||
                (cp >= 0x1F3FB && cp <= 0x1F3FF) ||
                (cp >= 0xE0020 && cp <= 0xE007F) ||
                (cp >= 0x1F1E6 && cp <= 0x1F1FF && index >= 2 &&
                        Character.isLowSurrogate(text.charAt(index - 1)) &&
                        isRegionalIndicatorPairStart(text, index - 2));
    }

    private static boolean isRegionalIndicatorPairStart(@Nonnull String text, int index) {
        int count = 0;
        int i = index;
        while (i >= 0) {
            int cp = text.codePointAt(i);
            if (cp < 0x1F1E6 || cp > 0x1F1FF) {
                break;
            }
            count++;
            if (i >= 2 && Character.isLowSurrogate(text.charAt(i - 1))) {
                i -= 2;
            } else {
                break;
            }
        }
        return (count & 1) == 1;
    }

    public synchronized int getCacheSize() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getCacheSize();
        }
        int size = 0;
        for (Strike strike : mStrikes.values()) {
            size += strike.cache.size();
        }
        return size;
    }

    public synchronized int getAtlasCount() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getAtlasCount();
        }
        return mGlyphManager.getAtlasCount();
    }

    public int getResLevel() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getResLevel();
        }
        return mResLevel;
    }

    @Nonnull
    public static List<File> getFontSources(@Nullable String[] registrations) {
        List<File> sources = new ArrayList<>();
        if (registrations != null) {
            for (String path : registrations) {
                if (path != null && !path.trim().isEmpty()) {
                    sources.add(new File(path.trim()));
                }
            }
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.mcDataDir != null) {
            sources.add(new File(mc.mcDataDir, "resourcepacks"));
            sources.add(new File(mc.mcDataDir, "config/" + ModernUI.NAME_CPT + "/fonts"));
        }
        return sources;
    }
}
