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
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.io.File;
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
 * The Modern UI text engine for Minecraft 1.12.2. It replaces the bitmap font of
 * {@code Minecraft.fontRenderer} with TrueType/OpenType fonts: computes text layouts
 * (formatting codes, bidi, font fallback), caches them, rasterizes glyphs into
 * texture atlases at the device resolution, and renders them anti-aliased.
 */
public final class TextLayoutEngine {

    public static final TextLayoutEngine INSTANCE = new TextLayoutEngine();

    /**
     * Optional Cleanroom backend replacing the built-in Java 8 AWT engine when non-null.
     */
    @Nullable
    public static volatile TextEngineBackend sBackend;

    public static final float DEFAULT_BASE_FONT_SIZE = 8;
    public static final float STANDARD_BASELINE_OFFSET = 7;

    // config values
    public static volatile boolean sEnabled = true;
    public static volatile String sFirstFontFamily = "Inter Frozen Medium";
    public static volatile String[] sFallbackFontFamilyList = new String[0];
    public static volatile String[] sFontRegistrationList = new String[0];
    public static volatile float sBaseFontSize = DEFAULT_BASE_FONT_SIZE;
    public static volatile float sBaselineOffset = STANDARD_BASELINE_OFFSET;
    public static volatile float sShadowOffset = 0.8f;
    public static volatile boolean sAntiAliasing = true;
    public static volatile boolean sAutoHinting = true;
    public static volatile int sCacheLifespan = 6; // seconds

    public static volatile boolean sEmoji = true;
    public static volatile boolean sAllowShadow = true;
    public static volatile boolean sComputeDeviceFontSize = true;
    public static volatile int sDefaultFontBehavior = VanillaBitmapFont.BEHAVIOR_IGNORE_ALL;
    public static volatile String[] sDefaultFontRuleSet = new String[0];
    public static volatile float sBitmapOffset = 0.5f;

    // pseudo font indices: emoji uses emoji id, bitmap uses Unicode code point
    static final int EMOJI_FONT = -2;
    static final int BITMAP_FONT = -3;
    // in GUI scaled pixels for base font size 8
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

    // the resolution level, GUI scale, 0 means not initialized
    private int mResLevel;
    private boolean mFontsDirty = true;
    private boolean mCacheDirty;

    /**
     * Layouts and metrics for a resolution (device pixels per GUI pixel). Vanilla text uses
     * the default strike (the GUI scale), scaled text uses its own strike, so that glyphs are
     * always rasterized at their actual size on screen.
     */
    private final class Strike {

        final float res;
        final float fontSize;

        // in GUI scaled pixels, relative to baseline
        final float underlineOffset;
        final float underlineThickness;
        final float strikethroughOffset;
        final float strikethroughThickness;

        // in device pixels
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

            // emoji are 9 pixels in a 9-pixel line for base font size 8, with 1 pixel spacing
            float scale = sBaseFontSize / DEFAULT_BASE_FONT_SIZE * res;
            emojiSize = Math.max(Math.round(EMOJI_SIZE * scale), 1);
            emojiAdvance = Math.round((EMOJI_SIZE + EMOJI_SPACING) * scale);
            emojiOffsetX = Math.round(EMOJI_SPACING * 0.5f * scale);
            emojiOffsetY = -Math.round(EMOJI_ASCENT * scale);
        }
    }

    private Strike mDefaultStrike;
    // scaled strikes, res -> strike
    private final HashMap<Float, Strike> mStrikes = new HashMap<>();

    private long mLastCleanup;

    private final Int2ObjectOpenHashMap<int[]> mObfuscatedGlyphs = new Int2ObjectOpenHashMap<>();
    private final Random mRandom = new Random();

    private final BreakIterator mLineBreaker = BreakIterator.getLineInstance(Locale.ROOT);

    private final BufferBuilder mBuffer = new BufferBuilder(2048);
    private final WorldVertexBufferUploader mUploader = new WorldVertexBufferUploader();
    private final FloatBuffer mModelViewBuf = BufferUtils.createFloatBuffer(16);

    private TextLayoutEngine() {
    }

    /**
     * Called when config changed, fonts will be reloaded on next frame.
     */
    public synchronized void markDirty() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            backend.markDirty();
            return;
        }
        mFontsDirty = true;
        mCacheDirty = true;
    }

    /**
     * Called when Minecraft resource packs are reloaded.
     */
    public synchronized void onResourceReload() {
        mBitmapFont.reload();
        mCacheDirty = true;
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            backend.markDirty();
        }
    }

    /**
     * Updates the regex rule set used by {@link VanillaBitmapFont#BEHAVIOR_ONLY_INCLUDE}.
     */
    public synchronized void updateBitmapRuleSet(@Nullable String[] rules) {
        mBitmapFont.setRuleSet(rules);
        mCacheDirty = true;
    }

    /**
     * Called at the start of each frame on the render thread.
     */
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
        int scale = new ScaledResolution(mc).getScaleFactor();
        return Math.max(1, Math.min(scale, 8));
    }

    private void ensureInitialized() {
        if (mResLevel == 0) {
            // first use, there's no GPU resource to release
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
        // no fractional metrics means hinted (integer) advances in device space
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
        // quantize, so that similar scales share a strike
        res = Math.max(Math.round(res * 4) / 4f, 0.25f);
        Strike strike = mStrikes.get(res);
        if (strike == null) {
            strike = new Strike(res);
            mStrikes.put(res, strike);
        }
        return strike;
    }

    /**
     * Returns the layout of a formatted string, cached.
     */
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
        float[] positions = new float[16];
        float[] advances = new float[16];

        void add(int fontIndex, int glyphCode, int flag, float position, float advance) {
            if (count == glyphCodes.length) {
                int n = count << 1;
                fontIndices = Arrays.copyOf(fontIndices, n);
                glyphCodes = Arrays.copyOf(glyphCodes, n);
                flags = Arrays.copyOf(flags, n);
                positions = Arrays.copyOf(positions, n);
                advances = Arrays.copyOf(advances, n);
            }
            fontIndices[count] = fontIndex;
            glyphCodes[count] = glyphCode;
            flags[count] = flag;
            positions[count] = position;
            advances[count] = advance;
            count++;
        }
    }

    @Nonnull
    private TextLayout createLayout(@Nonnull Strike strike, @Nonnull String text) {
        final int len = text.length();
        final float[] charAdvances = new float[len];

        // strip formatting codes and control chars
        final char[] plain = new char[len];
        final int[] toOrig = new int[len];
        final int[] styles = new int[len];
        int n = 0;
        int style = TextLayout.COLOR_DEFAULT;
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < len) {
                int code = FORMATTING_CODES.indexOf(Character.toLowerCase(text.charAt(i + 1)));
                if (code >= 0 && code < 16) {
                    // color code also resets styles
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
                    style = TextLayout.COLOR_DEFAULT;
                }
                // the char after section sign is always skipped, like vanilla
                i++;
                continue;
            }
            if (c < 0x20 || c == 0x7F) {
                continue;
            }
            plain[n] = c;
            toOrig[n] = i;
            styles[n] = style;
            n++;
        }

        final GlyphList glyphs = new GlyphList();
        float pen = 0;
        if (n > 0) {
            if (!Bidi.requiresBidi(plain, 0, n)) {
                pen = layoutRun(strike, plain, 0, n, false, styles, toOrig, charAdvances, glyphs, pen);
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
                            styles, toOrig, charAdvances, glyphs, pen);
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
                glyphs.fontIndices, glyphs.glyphCodes, glyphs.flags,
                glyphs.positions, glyphs.advances);
    }

    /**
     * Lays out a directional run, splitting it by font and style, in device space.
     *
     * @return the new pen position
     */
    private float layoutRun(Strike strike, char[] plain, int start, int limit, boolean rtl,
                            int[] styles, int[] toOrig, float[] charAdvances,
                            GlyphList glyphs, float pen) {
        final FontCollection fonts = mFontCollection;
        final EmojiData emojis = sEmoji ? EmojiData.getInstance() : null;
        final int[] emojiId = new int[1];
        // split into segments with the same font and AWT style, in logical order,
        // each emoji sequence is a segment of its own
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
                // not part of an emoji sequence, zero width and no glyph (fonts may draw a box)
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
                // keep whitespace in the current font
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
                // seg[3] is emoji id, the advance belongs to the first char
                charAdvances[toOrig[segBegin]] += strike.emojiAdvance;
                glyphs.add(EMOJI_FONT, seg[3], styles[segBegin], pen, strike.emojiAdvance);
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
                glyphs.add(BITMAP_FONT, cp, styles[segBegin], pen, advDev);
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
                glyphs.add(fontIndex, vector.getGlyphCode(g), styles[charIndex], pen + x, advance);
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

    /**
     * Draws a formatted string, the current OpenGL matrix is used.
     *
     * @param x         left
     * @param y         top, the baseline is at {@code y + sBaselineOffset}
     * @param colorCode the color table of formatting codes, 32 entries (the latter 16 for shadow)
     * @return the advance
     */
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

    /**
     * Detects a pure uniform 2D scale in the current OpenGL model-view matrix so scaled GUI text
     * (e.g. 0.75x small labels or 2x titles) is rasterized at its true device pixel size.
     *
     * @return the uniform scale factor in (0.25, 4.0), or 0 if not a uniform 2D scale
     */
    private float detectUniform2DScale() {
        mModelViewBuf.clear();
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, mModelViewBuf);
        float m00 = mModelViewBuf.get(0);
        float m10 = mModelViewBuf.get(1);
        float m20 = mModelViewBuf.get(2);
        float m01 = mModelViewBuf.get(4);
        float m11 = mModelViewBuf.get(5);
        float m21 = mModelViewBuf.get(6);
        // Must have no rotation/shear/3D tilt in X/Y basis vectors
        if (Math.abs(m10) > 1e-3f || Math.abs(m20) > 1e-3f
                || Math.abs(m01) > 1e-3f || Math.abs(m21) > 1e-3f) {
            return 0.0f;
        }
        if (m00 <= 0.25f || m00 >= 4.0f || Math.abs(m00 - m11) > 1e-3f) {
            return 0.0f;
        }
        return m00;
    }

    /**
     * Draws a formatted string at the given scale, the glyphs are rasterized at the scaled size,
     * so the text stays sharp. Formatting codes use the vanilla color table.
     *
     * @param color ARGB color, alpha 0 means opaque, like FontRenderer
     * @param scale the text size relative to the vanilla text size (8 pixels)
     * @return the scaled advance
     */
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
        // the actual scale of the strike, to keep glyphs on device pixels
        final float actualScale = strike.res / mResLevel;
        float a = (color >>> 24) / 255.0f;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(actualScale, actualScale, 1);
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
        GlStateManager.popMatrix();
        return advance * actualScale;
    }

    /**
     * @return the advance of the string drawn by {@link #drawScaledText}
     */
    public synchronized float getScaledAdvance(@Nonnull String text, float scale) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getScaledAdvance(text, scale);
        }
        ensureInitialized();
        final Strike strike = getStrike(mResLevel * scale);
        return lookup(strike, text).mAdvance * (strike.res / mResLevel);
    }

    // the same as vanilla FontRenderer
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
        GlStateManager.enableTexture2D();
        if (!blend) {
            GlStateManager.enableBlend();
        }
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

        final BufferBuilder buffer = mBuffer;
        int boundTexture = 0;
        boolean building = false;
        for (int i = 0; i < count; i++) {
            final int flags = layout.mFlags[i];
            GlyphManager.GlyphInfo glyph = infos[i];
            final boolean emoji = layout.mFontIndices[i] == EMOJI_FONT;
            final boolean bitmap = layout.mFontIndices[i] == BITMAP_FONT;
            if (emoji && shadow) {
                // color emoji have no shadow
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
                    buffer.finishDrawing();
                    mUploader.draw(buffer);
                }
                GlStateManager.bindTexture(glyph.texture);
                boundTexture = glyph.texture;
                buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
                building = true;
            }
            final int colorIndex = flags & TextLayout.COLOR_MASK;
            float cr = r, cg = g, cb = b;
            if (emoji) {
                // keep the colors of emoji
                cr = cg = cb = 1.0f;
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
            buffer.pos(x0, y1, 0).tex(glyph.u0, glyph.v1).color(cr, cg, cb, a).endVertex();
            buffer.pos(x1, y1, 0).tex(glyph.u1, glyph.v1).color(cr, cg, cb, a).endVertex();
            buffer.pos(x1, y0, 0).tex(glyph.u1, glyph.v0).color(cr, cg, cb, a).endVertex();
            buffer.pos(x0, y0, 0).tex(glyph.u0, glyph.v0).color(cr, cg, cb, a).endVertex();
        }
        if (building) {
            buffer.finishDrawing();
            mUploader.draw(buffer);
        }

        if (layout.mHasDecorations) {
            GlStateManager.disableTexture2D();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < count; i++) {
                final int flags = layout.mFlags[i];
                if ((flags & (TextLayout.UNDERLINE | TextLayout.STRIKETHROUGH)) == 0) {
                    continue;
                }
                final int colorIndex = flags & TextLayout.COLOR_MASK;
                float cr = r, cg = g, cb = b;
                if (colorIndex < 16) {
                    int color = colorCode[shadow ? colorIndex + 16 : colorIndex];
                    cr = (color >> 16 & 0xFF) / 255.0f;
                    cg = (color >> 8 & 0xFF) / 255.0f;
                    cb = (color & 0xFF) / 255.0f;
                }
                final float x0 = x + layout.mPositions[i];
                final float x1 = x0 + layout.mGlyphAdvances[i];
                if ((flags & TextLayout.UNDERLINE) != 0) {
                    float y0 = baseline + strike.underlineOffset;
                    rect(buffer, x0, y0, x1, y0 + strike.underlineThickness, cr, cg, cb, a);
                }
                if ((flags & TextLayout.STRIKETHROUGH) != 0) {
                    float y0 = baseline + strike.strikethroughOffset;
                    rect(buffer, x0, y0, x1, y0 + strike.strikethroughThickness, cr, cg, cb, a);
                }
            }
            buffer.finishDrawing();
            mUploader.draw(buffer);
            GlStateManager.enableTexture2D();
        }

        if (!blend) {
            GlStateManager.disableBlend();
        }
        return layout.mAdvance;
    }

    private static void rect(BufferBuilder buffer, float x0, float y0, float x1, float y1,
                             float r, float g, float b, float a) {
        buffer.pos(x0, y1, 0).color(r, g, b, a).endVertex();
        buffer.pos(x1, y1, 0).color(r, g, b, a).endVertex();
        buffer.pos(x1, y0, 0).color(r, g, b, a).endVertex();
        buffer.pos(x0, y0, 0).color(r, g, b, a).endVertex();
    }

    /**
     * Returns the shadow offset snapped to device pixels.
     */
    public float getShadowOffset() {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.getShadowOffset();
        }
        int res = Math.max(mResLevel, 1);
        return Math.max(Math.round(sShadowOffset * res), 1) / (float) res;
    }

    // ---- width queries, mirroring FontRenderer ----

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
        if (c == '§') {
            return -1;
        }
        return ceil(lookup(String.valueOf(c)).mAdvance);
    }

    /**
     * Trims a string to fit a specified width, see {@code FontRenderer.trimStringToWidth()}.
     */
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
                if (last == '§' || Character.isHighSurrogate(last)) {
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
                if (text.charAt(i - 1) == '§' || Character.isLowSurrogate(text.charAt(i))) {
                    i++;
                }
            }
            return text.substring(Math.min(i, len));
        }
    }

    /**
     * Determines how many characters will fit on a line, see {@code FontRenderer.sizeStringToWidth()}.
     */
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
                // break at the new line, the caller skips it
                return k;
            }
            if (c == '§' && k < len - 1) {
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
        // overflow at k, find the last line break opportunity (Unicode line breaking rules)
        int breakIndex = findLineBreak(str, k);
        if (breakIndex >= len) {
            // Only trailing whitespace remains; keep it on this line instead of emitting an empty line
            return len;
        }
        if (breakIndex > 0) {
            // the caller skips a space at the returned index
            return str.charAt(breakIndex - 1) == ' ' ? breakIndex - 1 : breakIndex;
        }
        // don't break a surrogate pair
        if (k > 0 && k < len && Character.isLowSurrogate(str.charAt(k))) {
            k--;
        }
        if (k == 0 && str.charAt(0) != '\n') {
            // always make progress, otherwise FontRenderer.wrapFormattedStringToWidth() recurses forever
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
     * Strips trailing line-end spaces from wrapped lines (matching upstream commit 2bd00ee1)
     * while preserving intentional empty lines.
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

    /**
     * Finds the last line break opportunity at or before the given index, according to the
     * Unicode line breaking rules. Whitespace after the index is allowed to hang at the end
     * of the line. A break is never placed between a section sign and its formatting code.
     *
     * @param text  the text, may contain formatting codes
     * @param limit the index of the first char that doesn't fit
     * @return the index where the next line starts, or -1 if there's no break opportunity
     */
    public synchronized int findLineBreak(@Nonnull String text, int limit) {
        TextEngineBackend backend = sBackend;
        if (backend != null) {
            return backend.findLineBreak(text, limit);
        }
        final int len = text.length();
        if (limit <= 0) {
            return -1;
        }
        // trailing whitespace can hang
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
            if (text.charAt(b - 1) != '§' && !isInsideEmojiSequence(text, b)) {
                return b;
            }
            b = breaker.preceding(b);
        }
        return -1;
    }

    /**
     * Default ignorable code points that should never be visible: variation selectors, tags,
     * Mongolian free variation selectors and the byte order mark.
     */
    private static boolean isInvisible(int cp) {
        return (cp >= 0xFE00 && cp <= 0xFE0F) ||
                (cp >= 0xE0100 && cp <= 0xE01EF) ||
                (cp >= 0xE0020 && cp <= 0xE007F) || cp == 0xE0001 ||
                (cp >= 0x180B && cp <= 0x180F) ||
                cp == 0xFEFF;
    }

    /**
     * Returns true if a break at the given index splits an emoji sequence (ZWJ sequences,
     * variation selectors, keycaps, skin tones and tags).
     */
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
                // between two regional indicators of a flag
                (cp >= 0x1F1E6 && cp <= 0x1F1FF && index >= 2 &&
                        Character.isLowSurrogate(text.charAt(index - 1)) &&
                        isRegionalIndicatorPairStart(text, index - 2));
    }

    private static boolean isRegionalIndicatorPairStart(@Nonnull String text, int index) {
        // count the regional indicators before and including the index, a flag starts at an even count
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

    // ---- debug info ----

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

    /**
     * Returns the files and folders to register fonts from: the registration list in config,
     * the resource packs folder and {@code config/ModernUI/fonts}.
     */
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
        if (mc != null && mc.gameDir != null) {
            sources.add(new File(mc.gameDir, "resourcepacks"));
            sources.add(new File(mc.gameDir, "config/" + ModernUI.NAME_CPT + "/fonts"));
        }
        return sources;
    }
}
