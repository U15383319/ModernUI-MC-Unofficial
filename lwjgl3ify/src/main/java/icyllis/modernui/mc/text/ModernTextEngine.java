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

import com.ibm.icu.text.Bidi;
import com.ibm.icu.text.BidiRun;
import com.ibm.icu.text.BreakIterator;
import com.ibm.icu.util.ULocale;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.graphics.text.LineBreakConfig;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.text.TextDirectionHeuristic;
import icyllis.modernui.text.TextDirectionHeuristics;
import icyllis.modernui.view.View;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import javax.annotation.Nonnull;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.io.PrintWriter;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * LWJGL3ify Modern Text Engine aligned with upstream ModernUI-MC 3.13:
 * <ul>
 *     <li>Dynamic resizing {@link ModernFontAtlas} via Arc3D {@code RectanglePacker}</li>
 *     <li>GLSL SDF fill and 3x3 Gaussian SDF stroke shaders with 1.7.10 lightmap &amp; fog support</li>
 *     <li>Matrix-aware 2D direct mask, uniform-scale device font sizing, and 3D world SDF switching</li>
 *     <li>Resource-pack {@link VanillaBitmapFont} ({@code ascii.png} / {@code unicode_page_XX.png})</li>
 *     <li>ICU4J Bidi with 7 text direction heuristics and ICU4J {@code lb}/{@code lw} Unicode line breaking</li>
 *     <li>GTNH / Hodgepodge 24-bit RGB ({@code §x}) and gradient ({@code §g}) formatting support</li>
 *     <li>Width-bucketed {@code §k} obfuscated glyph sets and mipmapped 72x72 color emoji</li>
 * </ul>
 */
@Lwjgl3Aware
public final class ModernTextEngine implements TextEngineBackend,
        MuiModApi.OnDebugDumpListener {

    public static final Marker MARKER = MarkerManager.getMarker("TextLayout");

    // Default font behavior (matching upstream TextLayoutEngine)
    public static final int DEFAULT_FONT_BEHAVIOR_IGNORE_ALL = VanillaBitmapFont.BEHAVIOR_IGNORE_ALL;
    public static final int DEFAULT_FONT_BEHAVIOR_KEEP_ASCII = VanillaBitmapFont.BEHAVIOR_KEEP_ASCII;
    public static final int DEFAULT_FONT_BEHAVIOR_KEEP_OTHER = VanillaBitmapFont.BEHAVIOR_KEEP_OTHER;
    public static final int DEFAULT_FONT_BEHAVIOR_KEEP_ALL = VanillaBitmapFont.BEHAVIOR_KEEP_ALL;
    public static final int DEFAULT_FONT_BEHAVIOR_ONLY_INCLUDE = VanillaBitmapFont.BEHAVIOR_ONLY_INCLUDE;

    // Render modes
    public static final int MODE_NORMAL = 0;
    public static final int MODE_UNIFORM_SCALE = 1;
    public static final int MODE_SDF_FILL = 2;
    public static final int MODE_SDF_STROKE = 3;

    // Dynamic state set by MixinEntityRenderer
    public static volatile boolean sCurrentInWorldRendering = false;

    // Extended LWJGL3ify text engine config values
    public static volatile boolean sAllowShadow = true;
    public static volatile boolean sAllowSdfTextIn2D = true;
    public static volatile boolean sUseTextShadersInWorld = true;
    public static volatile boolean sComputeDeviceFontSize = true;
    public static volatile int sMinPixelDensityForSdf = 4;
    public static volatile boolean sFixedResolution = false;
    public static volatile int sDefaultFontBehavior = DEFAULT_FONT_BEHAVIOR_IGNORE_ALL;
    public static volatile int sTextDirection = View.TEXT_DIRECTION_FIRST_STRONG;
    public static volatile int sLineBreakStyle = LineBreakConfig.LINE_BREAK_STYLE_NONE;
    public static volatile int sLineBreakWordStyle = LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE;
    public static volatile float sBitmapOffset = 0.5f;
    public static volatile float sOutlineOffset = 0.5f;

    // Pseudo font indices
    private static final int EMOJI_FONT = -2;
    private static final int BITMAP_FONT = -3;

    private static final String FORMATTING_CODES = "0123456789abcdefklmnor";
    private static final int MAX_CACHE_SIZE = 8192;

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

    private static final ModernTextEngine INSTANCE = new ModernTextEngine();

    public static ModernTextEngine getInstance() {
        return INSTANCE;
    }

    private final ModernGlyphManager mGlyphManager = new ModernGlyphManager();
    private final VanillaBitmapFont mBitmapFont = new VanillaBitmapFont();

    private FontCollection mFontCollection;
    private FontRenderContext mFrc;
    private BreakIterator mLineBreaker;
    private int mBreakerLbStyle = -1;
    private int mBreakerLwStyle = -1;
    private Locale mBreakerLocale;

    private int mResLevel;
    private float mBaseFontSize;
    private float mUnderlineOffset;
    private float mUnderlineThickness;
    private float mStrikethroughOffset;
    private float mStrikethroughThickness;

    private boolean mFontsDirty = true;
    private boolean mCacheDirty = true;

    private final HashMap<String, CachedLayout> mCache = new HashMap<>();
    private long mLastCleanup;

    private final FloatBuffer mModelViewBuf = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer mProjBuf = BufferUtils.createFloatBuffer(16);

    private ModernTextEngine() {
    }

    public ModernGlyphManager getGlyphManager() {
        return mGlyphManager;
    }

    // ---- lifecycle ----

    @Override
    public synchronized void markDirty() {
        mFontsDirty = true;
        mCacheDirty = true;
    }

    public synchronized void clearCacheOnly() {
        mCacheDirty = true;
    }

    public void onResourceReload() {
        mBitmapFont.reload();
        markDirty();
    }

    public synchronized void updateBitmapRuleSet(@Nullable String[] rules) {
        mBitmapFont.setRuleSet(rules);
        mCacheDirty = true;
    }

    @Override
    public synchronized void onRenderTick() {
        if (!TextLayoutEngine.sEnabled) {
            if (mResLevel != 0 || mGlyphManager.getAtlasCount() > 0) {
                mGlyphManager.shutdown();
                mCache.clear();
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
            cleanup(now - TextLayoutEngine.sCacheLifespan * 1000L);
        }
    }

    @Override
    public synchronized void onRenderTickEnd() {
        if (!TextLayoutEngine.sEnabled) {
            return;
        }
        mGlyphManager.onEndRenderTick();
    }

    private static int computeResLevel() {
        if (sFixedResolution) {
            return 2;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null || mc.displayWidth <= 0) {
            return 2;
        }
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        return Math.max(1, Math.min(scale, 8));
    }

    public static int adjustPixelDensityForSdf(int resLevel) {
        return Math.max(Math.min(resLevel, 8), Math.max(2, Math.min(sMinPixelDensityForSdf, 8)));
    }

    private void ensureInitialized() {
        if (mResLevel == 0) {
            reload(computeResLevel(), false);
        }
    }

    private void reload(int resLevel, boolean renderThread) {
        if (mFontsDirty || mFontCollection == null) {
            List<String> families = new ArrayList<>();
            families.add(TextLayoutEngine.sFirstFontFamily);
            String[] fallbacks = TextLayoutEngine.sFallbackFontFamilyList;
            if (fallbacks != null) {
                families.addAll(Arrays.asList(fallbacks));
            }
            FontCollection.registerFonts(TextLayoutEngine.getFontSources(TextLayoutEngine.sFontRegistrationList));
            mFontCollection = FontCollection.create(families);
            mBitmapFont.reload();
            mBitmapFont.setRuleSet(TextLayoutEngine.sDefaultFontRuleSet);
            mFontsDirty = false;
        }
        mResLevel = resLevel;
        mBaseFontSize = TextLayoutEngine.sBaseFontSize;
        boolean fractional = !TextLayoutEngine.sAutoHinting;
        mGlyphManager.setRenderContext(TextLayoutEngine.sAntiAliasing, fractional);
        mFrc = mGlyphManager.getFontRenderContext();
        if (renderThread) {
            mGlyphManager.reload();
        }
        mCache.clear();
        mCacheDirty = false;

        float fontSize = computeFontSize(resLevel);
        Font primary = mFontCollection.getFont(0, Font.PLAIN, fontSize);
        LineMetrics metrics = primary.getLineMetrics("Hg", mFrc);
        mUnderlineOffset = Math.max(Math.round(metrics.getUnderlineOffset()), 1) / (float) resLevel;
        mUnderlineThickness = Math.max(Math.round(metrics.getUnderlineThickness()), 1) / (float) resLevel;
        mStrikethroughOffset = Math.round(metrics.getStrikethroughOffset()) / (float) resLevel;
        mStrikethroughThickness = Math.max(Math.round(metrics.getStrikethroughThickness()), 1) / (float) resLevel;

        ModernUI.LOGGER.debug(MARKER, "ModernTextEngine reloaded: resLevel={}, fontSize={}, behavior={}, dir={}",
                resLevel, fontSize, sDefaultFontBehavior, sTextDirection);
    }

    private float computeFontSize(float density) {
        return Math.max(1.0f, Math.min(mBaseFontSize * density, 192.0f));
    }

    private void cleanup(long expiredTime) {
        if (mCache.size() > MAX_CACHE_SIZE) {
            mCache.clear();
        } else {
            mCache.values().removeIf(l -> l.lastAccess < expiredTime);
        }
    }

    // ---- layout ----

    private static final class CachedLayout {
        final float advance;
        final float[] charAdvances;
        final int glyphCount;
        final int[] fontIndices;
        final int[] glyphCodes;
        final int[] flags;
        @Nullable
        final int[] rgbColors;
        final float[] positions;
        final float[] glyphAdvances;
        final boolean hasDecorations;
        final boolean hasObfuscated;

        // quantized density (x4) -> baked glyph array
        final HashMap<Integer, ModernBakedGlyph[]> bakedByDensity = new HashMap<>(2);
        long lastAccess;

        CachedLayout(float advance, float[] charAdvances, int glyphCount,
                     int[] fontIndices, int[] glyphCodes, int[] flags, @Nullable int[] rgbColors,
                     float[] positions, float[] glyphAdvances) {
            this.advance = advance;
            this.charAdvances = charAdvances;
            this.glyphCount = glyphCount;
            this.fontIndices = fontIndices;
            this.glyphCodes = glyphCodes;
            this.flags = flags;
            this.rgbColors = rgbColors;
            this.positions = positions;
            this.glyphAdvances = glyphAdvances;
            boolean dec = false;
            boolean obf = false;
            for (int i = 0; i < glyphCount; i++) {
                if ((flags[i] & (TextLayout.UNDERLINE | TextLayout.STRIKETHROUGH)) != 0) {
                    dec = true;
                }
                if ((flags[i] & TextLayout.OBFUSCATED) != 0) {
                    obf = true;
                }
            }
            this.hasDecorations = dec;
            this.hasObfuscated = obf;
        }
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

    private CachedLayout lookup(@Nonnull String text) {
        ensureInitialized();
        CachedLayout layout = mCache.get(text);
        if (layout == null) {
            layout = createLayout(text);
            mCache.put(text, layout);
        }
        layout.lastAccess = Minecraft.getSystemTime();
        return layout;
    }

    private static int toAwtStyle(int flags) {
        int style = Font.PLAIN;
        if ((flags & TextLayout.BOLD) != 0) style |= Font.BOLD;
        if ((flags & TextLayout.ITALIC) != 0) style |= Font.ITALIC;
        return style;
    }

    private static TextDirectionHeuristic getDirectionHeuristic() {
        return switch (sTextDirection) {
            case View.TEXT_DIRECTION_ANY_RTL -> TextDirectionHeuristics.ANYRTL_LTR;
            case View.TEXT_DIRECTION_LTR -> TextDirectionHeuristics.LTR;
            case View.TEXT_DIRECTION_RTL -> TextDirectionHeuristics.RTL;
            case View.TEXT_DIRECTION_LOCALE -> TextDirectionHeuristics.LOCALE;
            case View.TEXT_DIRECTION_FIRST_STRONG_LTR -> TextDirectionHeuristics.FIRSTSTRONG_LTR;
            case View.TEXT_DIRECTION_FIRST_STRONG_RTL -> TextDirectionHeuristics.FIRSTSTRONG_RTL;
            default -> TextDirectionHeuristics.FIRSTSTRONG_LTR;
        };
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

    private CachedLayout createLayout(@Nonnull String text) {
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
                int extLen = TextLayoutEngine.extendedFormatLength(text, i);
                if (extLen > 0) {
                    if (next == 'x') {
                        if (inGradient) {
                            applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                            inGradient = false;
                        }
                        currentRgb = TextLayoutEngine.parseSectionX(text, i);
                        style = TextLayout.COLOR_DEFAULT | TextLayout.COLOR_RGB;
                    } else if (next == 'g') {
                        if (inGradient) {
                            applyGradientSpan(plainRgb, gradPlainStart, n, gradStartRgb, gradEndRgb);
                        }
                        gradStartRgb = TextLayoutEngine.parseSectionX(text, i + 2);
                        gradEndRgb = TextLayoutEngine.parseSectionX(text, i + 16);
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
        final float res = mResLevel;
        float pen = 0;
        if (n > 0) {
            boolean isRtlPara = getDirectionHeuristic().isRtl(plain, 0, n);
            boolean needBidi = isRtlPara || Bidi.requiresBidi(plain, 0, n);
            if (!needBidi) {
                pen = layoutRun(res, plain, 0, n, false, styles, plainRgb, toOrig, charAdvances, glyphs, pen);
            } else {
                byte paraLevel = isRtlPara ? Bidi.RTL : Bidi.LTR;
                Bidi bidi = new Bidi(plain, 0, null, 0, n, paraLevel);
                int runCount = bidi.countRuns();
                for (int i = 0; i < runCount; i++) {
                    BidiRun run = bidi.getVisualRun(i);
                    pen = layoutRun(res, plain, run.getStart(), run.getLimit(),
                            run.isOddRun(), styles, plainRgb, toOrig, charAdvances, glyphs, pen);
                }
            }
        }

        final float invRes = 1.0f / res;
        for (int i = 0; i < len; i++) {
            charAdvances[i] *= invRes;
        }
        for (int i = 0; i < glyphs.count; i++) {
            glyphs.positions[i] *= invRes;
            glyphs.advances[i] *= invRes;
        }
        return new CachedLayout(pen * invRes, charAdvances, glyphs.count,
                glyphs.fontIndices, glyphs.glyphCodes, glyphs.flags, glyphs.rgbColors,
                glyphs.positions, glyphs.advances);
    }

    private float layoutRun(float res, char[] plain, int start, int limit, boolean rtl,
                            int[] styles, @Nullable int[] plainRgb, int[] toOrig, float[] charAdvances,
                            GlyphList glyphs, float pen) {
        final FontCollection fonts = mFontCollection;
        final EmojiData emojis = TextLayoutEngine.sEmoji ? EmojiData.getInstance() : null;
        final int behavior = sDefaultFontBehavior;
        final int[] emojiId = new int[1];
        final float fontSize = computeFontSize(res);
        final float emojiScale = mBaseFontSize / ModernGlyphManager.EMOJI_BASE * res;
        final float emojiAdvance = (ModernGlyphManager.EMOJI_SIZE + ModernGlyphManager.EMOJI_SPACING) * emojiScale;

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
            boolean ttHas = fontIndex < fonts.getFontCount() - 1
                    || fonts.getFont(fontIndex, Font.PLAIN, 1f).canDisplay(cp);
            if (behavior != DEFAULT_FONT_BEHAVIOR_IGNORE_ALL
                    && mBitmapFont.shouldUseBitmap(cp, behavior, ttHas)) {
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
                charAdvances[toOrig[segBegin]] += emojiAdvance;
                int rgb = plainRgb != null ? plainRgb[segBegin] : 0;
                glyphs.add(EMOJI_FONT, seg[3], styles[segBegin], rgb, pen, emojiAdvance);
                pen += emojiAdvance;
                continue;
            }
            if (fontIndex == BITMAP_FONT) {
                int cp = seg[3];
                float advGui = mBitmapFont.getAdvance(cp);
                if (advGui < 0) {
                    advGui = 4.0f;
                }
                if ((styles[segBegin] & TextLayout.BOLD) != 0 && cp != ' ') {
                    advGui += 1.0f;
                }
                float advDev = advGui * (mBaseFontSize / TextLayoutEngine.DEFAULT_BASE_FONT_SIZE) * res;
                charAdvances[toOrig[segBegin]] += advDev;
                int rgb = plainRgb != null ? plainRgb[segBegin] : 0;
                glyphs.add(BITMAP_FONT, cp, styles[segBegin], rgb, pen, advDev);
                pen += advDev;
                continue;
            }
            final int awtStyle = seg[3];
            Font font = fonts.getFont(fontIndex, awtStyle, fontSize);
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

    private ModernBakedGlyph[] getBakedGlyphs(CachedLayout layout, float renderDensity) {
        int key = Math.max(1, Math.round(renderDensity * 4.0f));
        float actualDensity = key * 0.25f;
        ModernBakedGlyph[] arr = layout.bakedByDensity.get(key);
        if (arr != null) {
            // verify none were evicted by compaction
            boolean valid = true;
            for (int i = 0; i < arr.length; i++) {
                if (arr[i] != null && !arr[i].isBaked()) {
                    valid = false;
                    break;
                }
            }
            if (valid) {
                return arr;
            }
        }
        arr = new ModernBakedGlyph[layout.glyphCount];
        float fontSize = computeFontSize(actualDensity);
        EmojiData emojis = EmojiData.getInstance();
        for (int i = 0; i < layout.glyphCount; i++) {
            int fontIdx = layout.fontIndices[i];
            int code = layout.glyphCodes[i];
            if (fontIdx == EMOJI_FONT) {
                arr[i] = emojis != null ? mGlyphManager.lookupEmoji(emojis, code) : null;
            } else if (fontIdx == BITMAP_FONT) {
                arr[i] = code == ' ' ? null : mGlyphManager.lookupBitmapGlyph(mBitmapFont, code);
            } else if ((code & 0xFFFF) < TextLayout.INVISIBLE_GLYPH) {
                int awtStyle = toAwtStyle(layout.flags[i]);
                Font font = mFontCollection.getFont(fontIdx, awtStyle, fontSize);
                arr[i] = mGlyphManager.lookupOutlineGlyph(font, code);
            }
        }
        layout.bakedByDensity.put(key, arr);
        return arr;
    }

    // ---- rendering ----

    private record RenderChoice(int mode, float density) {
    }

    private RenderChoice chooseRenderMode() {
        final int baseRes = mResLevel;
        final int sdfRes = adjustPixelDensityForSdf(baseRes);
        if (sCurrentInWorldRendering) {
            if (sUseTextShadersInWorld && !ModernUI.areShadersEnabled() &&
                    ModernTextShader.isFillAvailable()) {
                return new RenderChoice(MODE_SDF_FILL, sdfRes);
            }
            return new RenderChoice(MODE_NORMAL, sdfRes);
        }

        // Inspect current GL projection and modelview matrices to detect 2D scaling / rotation
        mProjBuf.clear();
        mModelViewBuf.clear();
        GL11.glGetFloatv(GL11.GL_PROJECTION_MATRIX, mProjBuf);
        GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, mModelViewBuf);

        boolean isOrtho = Math.abs(mProjBuf.get(11)) < 1e-4f && Math.abs(mProjBuf.get(15) - 1.0f) < 1e-4f;
        boolean pure2dScale = isOrtho
                && Math.abs(mModelViewBuf.get(1)) < 1e-4f
                && Math.abs(mModelViewBuf.get(4)) < 1e-4f
                && Math.abs(mModelViewBuf.get(2)) < 1e-4f
                && Math.abs(mModelViewBuf.get(6)) < 1e-4f
                && mModelViewBuf.get(0) > 1e-4f
                && mModelViewBuf.get(5) > 1e-4f;

        if (!pure2dScale) {
            if (sAllowSdfTextIn2D && ModernTextShader.isFillAvailable()) {
                return new RenderChoice(MODE_SDF_FILL, sdfRes);
            }
            return new RenderChoice(MODE_NORMAL, baseRes);
        }

        Minecraft mc = Minecraft.getMinecraft();
        float pxPerGuiX = Math.abs(mProjBuf.get(0) * mModelViewBuf.get(0)) * (mc.displayWidth * 0.5f);
        float pxPerGuiY = Math.abs(mProjBuf.get(5) * mModelViewBuf.get(5)) * (mc.displayHeight * 0.5f);
        float maxPx = Math.max(pxPerGuiX, pxPerGuiY);
        if (Math.abs(pxPerGuiX - pxPerGuiY) > 0.05f * maxPx) {
            // Non-uniform scaling -> use SDF
            if (sAllowSdfTextIn2D && ModernTextShader.isFillAvailable()) {
                return new RenderChoice(MODE_SDF_FILL, sdfRes);
            }
            return new RenderChoice(MODE_NORMAL, baseRes);
        }

        float uniformDensity = (pxPerGuiX + pxPerGuiY) * 0.5f;
        if (Math.abs(uniformDensity - baseRes) < 0.05f) {
            return new RenderChoice(MODE_NORMAL, baseRes);
        }
        if (sComputeDeviceFontSize) {
            float upperLimit = Math.max(baseRes, sMinPixelDensityForSdf);
            if (uniformDensity >= 0.5f && uniformDensity <= upperLimit + 0.05f) {
                float quantized = Math.max(0.5f, Math.round(uniformDensity * 4.0f) * 0.25f);
                return new RenderChoice(MODE_UNIFORM_SCALE, quantized);
            }
            if (sAllowSdfTextIn2D && ModernTextShader.isFillAvailable()) {
                return new RenderChoice(MODE_SDF_FILL, sdfRes);
            }
            return new RenderChoice(MODE_UNIFORM_SCALE, Math.min(8.0f, Math.max(0.5f, uniformDensity)));
        }
        if (sAllowSdfTextIn2D && ModernTextShader.isFillAvailable()) {
            return new RenderChoice(MODE_SDF_FILL, sdfRes);
        }
        return new RenderChoice(MODE_NORMAL, baseRes);
    }

    @Override
    public synchronized float drawText(@Nonnull String text, float x, float y,
                                       float r, float g, float b, float a,
                                       boolean shadow, int[] colorCode) {
        ensureInitialized();
        if (shadow && !sAllowShadow) {
            return lookup(text).advance;
        }
        RenderChoice choice = chooseRenderMode();
        return drawTextInternal(lookup(text), x, y, r, g, b, a, shadow, colorCode, choice.mode(), choice.density());
    }

    /**
     * Draws text with a crisp SDF outline stroke followed by SDF fill (matching upstream
     * {@code ModernTextRenderer.drawText8xOutline} / SDF stroke pipeline).
     */
    public synchronized float drawTextOutline(@Nonnull String text, float x, float y,
                                              int color, int outlineColor) {
        ensureInitialized();
        if ((color & 0xFC000000) == 0) color |= 0xFF000000;
        if ((outlineColor & 0xFC000000) == 0) outlineColor |= 0xFF000000;
        CachedLayout layout = lookup(text);
        float sdfRes = adjustPixelDensityForSdf(mResLevel);
        float oa = (outlineColor >>> 24) / 255.0f;
        float or = (outlineColor >> 16 & 0xFF) / 255.0f;
        float og = (outlineColor >> 8 & 0xFF) / 255.0f;
        float ob = (outlineColor & 0xFF) / 255.0f;
        if (ModernTextShader.isStrokeAvailable()) {
            drawTextInternal(layout, x, y, or, og, ob, oa, false, DEFAULT_COLOR_CODES, MODE_SDF_STROKE, sdfRes);
        } else {
            float off = sOutlineOffset;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) {
                        drawTextInternal(layout, x + dx * off, y + dy * off, or, og, ob, oa,
                                false, DEFAULT_COLOR_CODES, MODE_NORMAL, mResLevel);
                    }
                }
            }
        }
        float a = (color >>> 24) / 255.0f;
        float r = (color >> 16 & 0xFF) / 255.0f;
        float g = (color >> 8 & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        int fillMode = ModernTextShader.isFillAvailable() ? MODE_SDF_FILL : MODE_NORMAL;
        return drawTextInternal(layout, x, y, r, g, b, a, false, DEFAULT_COLOR_CODES, fillMode, sdfRes);
    }

    @Override
    public synchronized float drawScaledText(@Nonnull String text, float x, float y, int color,
                                             boolean shadow, float scale) {
        ensureInitialized();
        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }
        float a = (color >>> 24) / 255.0f;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0.0f);
        GL11.glScalef(scale, scale, 1.0f);
        float advance;
        if (shadow && sAllowShadow) {
            int sc = (color & 0xFCFCFC) >> 2;
            float offset = getShadowOffset();
            drawText(text, offset, offset,
                    (sc >> 16 & 0xFF) / 255.0f, (sc >> 8 & 0xFF) / 255.0f, (sc & 0xFF) / 255.0f, a,
                    true, DEFAULT_COLOR_CODES);
        }
        advance = drawText(text, 0, 0,
                (color >> 16 & 0xFF) / 255.0f, (color >> 8 & 0xFF) / 255.0f, (color & 0xFF) / 255.0f, a,
                false, DEFAULT_COLOR_CODES);
        GL11.glPopMatrix();
        return advance * scale;
    }

    @Override
    public synchronized float getScaledAdvance(@Nonnull String text, float scale) {
        ensureInitialized();
        return lookup(text).advance * scale;
    }

    private float drawTextInternal(@Nonnull CachedLayout layout, float x, float y,
                                   float r, float g, float b, float a,
                                   boolean shadow, int[] colorCode,
                                   int mode, float renderDensity) {
        final int count = layout.glyphCount;
        if (count == 0) {
            return layout.advance;
        }
        final ModernBakedGlyph[] glyphs = getBakedGlyphs(layout, renderDensity);
        final float invDensity = 1.0f / renderDensity;
        final float baseline = y + TextLayoutEngine.sBaselineOffset;
        final float emojiScale = mBaseFontSize / ModernGlyphManager.EMOJI_BASE;
        final float bitmapScale = mBaseFontSize / TextLayoutEngine.DEFAULT_BASE_FONT_SIZE;
        final float strokeFontSize = computeFontSize(renderDensity);

        final boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        final boolean prevTex2D = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        final int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        final boolean prevAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);

        if (!prevTex2D) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
        }
        if (!prevBlend) {
            GL11.glEnable(GL11.GL_BLEND);
        }
        // Preserve destination alpha cleanly for offscreen HUD caches (e.g. Angelica HUDCaching)
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

        final Tessellator tess = Tessellator.instance;
        // batch state: 0=none, 1=outline(normal), 2=outline(sdf_fill), 3=outline(sdf_stroke), 4=emoji, 5=bitmap
        int activeBatch = 0;
        boolean shaderActive = false;

        try {
            for (int i = 0; i < count; i++) {
                ModernBakedGlyph glyph = glyphs[i];
                if (glyph == null || !glyph.isBaked()) {
                    continue;
                }
                final int fontIdx = layout.fontIndices[i];
                final int flags = layout.flags[i];
                final boolean isEmoji = fontIdx == EMOJI_FONT;
                final boolean isBitmap = fontIdx == BITMAP_FONT;

                if (isEmoji && (shadow || mode == MODE_SDF_STROKE)) {
                    continue;
                }

                if (!isEmoji && !isBitmap && (flags & TextLayout.OBFUSCATED) != 0) {
                    Font font = mFontCollection.getFont(fontIdx, toAwtStyle(flags), strokeFontSize);
                    ModernBakedGlyph rand = mGlyphManager.lookupObfuscatedGlyph(font, glyph);
                    if (rand != null && rand.isBaked()) {
                        glyph = rand;
                    }
                }

                final int neededBatch;
                if (isEmoji) {
                    neededBatch = 4;
                } else if (isBitmap) {
                    neededBatch = 5;
                } else if (mode == MODE_SDF_STROKE) {
                    neededBatch = 3;
                } else if (mode == MODE_SDF_FILL) {
                    neededBatch = 2;
                } else {
                    neededBatch = 1;
                }

                if (neededBatch != activeBatch) {
                    if (activeBatch != 0) {
                        tess.draw();
                    }
                    ModernFontAtlas atlas = switch (neededBatch) {
                        case 4 -> mGlyphManager.getEmojiAtlas();
                        case 5 -> mGlyphManager.getBitmapAtlas();
                        default -> mGlyphManager.getFontAtlas();
                    };
                    if (atlas == null || atlas.getTextureId() == 0) {
                        activeBatch = 0;
                        continue;
                    }
                    if (neededBatch == 2) {
                        shaderActive = ModernTextShader.useFill();
                        if (shaderActive && prevAlphaTest) {
                            GL11.glDisable(GL11.GL_ALPHA_TEST);
                        }
                    } else if (neededBatch == 3) {
                        shaderActive = ModernTextShader.useStroke(atlas.getWidth(), atlas.getHeight());
                        if (shaderActive && prevAlphaTest) {
                            GL11.glDisable(GL11.GL_ALPHA_TEST);
                        }
                    } else if (shaderActive) {
                        GL20.glUseProgram(prevProgram);
                        shaderActive = false;
                        if (prevAlphaTest) {
                            GL11.glEnable(GL11.GL_ALPHA_TEST);
                        }
                    }
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.getTextureId());
                    if (neededBatch == 1 || neededBatch == 2 || neededBatch == 3) {
                        atlas.applyFilter(neededBatch == 2 || neededBatch == 3);
                    }
                    tess.startDrawingQuads();
                    activeBatch = neededBatch;
                }

                final int colorIndex = flags & TextLayout.COLOR_MASK;
                float cr = r, cg = g, cb = b;
                if (isEmoji) {
                    cr = cg = cb = 1.0f;
                } else if (mode != MODE_SDF_STROKE) {
                    if ((flags & TextLayout.COLOR_RGB) != 0 && layout.rgbColors != null) {
                        int color = layout.rgbColors[i];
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
                }

                if (isEmoji) {
                    float x0 = x + layout.positions[i] + (ModernGlyphManager.EMOJI_SPACING * 0.5f) * emojiScale;
                    float y0 = baseline + glyph.y * emojiScale;
                    float x1 = x0 + glyph.width * emojiScale;
                    float y1 = y0 + glyph.height * emojiScale;
                    float skew = (flags & TextLayout.ITALIC) != 0 ? 1.0f : 0.0f;
                    quad(tess, x0, y0, x1, y1, skew, glyph.u1, glyph.v1, glyph.u2, glyph.v2, cr, cg, cb, a);
                } else if (isBitmap) {
                    float scale = (8.0f / Math.max(glyph.height, 1)) * bitmapScale;
                    float x0 = x + layout.positions[i] + sBitmapOffset;
                    float y0 = baseline + glyph.y * bitmapScale;
                    float x1 = x0 + glyph.width * scale;
                    float y1 = y0 + glyph.height * scale;
                    float skew = (flags & TextLayout.ITALIC) != 0 ? 1.0f : 0.0f;
                    quad(tess, x0, y0, x1, y1, skew, glyph.u1, glyph.v1, glyph.u2, glyph.v2, cr, cg, cb, a);
                    if ((flags & TextLayout.BOLD) != 0) {
                        quad(tess, x0 + 0.5f, y0, x1 + 0.5f, y1, skew,
                                glyph.u1, glyph.v1, glyph.u2, glyph.v2, cr, cg, cb, a);
                    }
                } else if (neededBatch == 3) {
                    // Expand quad by 1.5 atlas pixels into the 2px border so the SDF outline doesn't clip
                    ModernFontAtlas atlas = mGlyphManager.getFontAtlas();
                    float padPx = 1.5f;
                    float padU = padPx / atlas.getWidth();
                    float padV = padPx / atlas.getHeight();
                    float padGui = padPx * invDensity;
                    float x0 = x + layout.positions[i] + glyph.x * invDensity - padGui;
                    float y0 = baseline + glyph.y * invDensity - padGui;
                    float x1 = x0 + glyph.width * invDensity + padGui * 2f;
                    float y1 = y0 + glyph.height * invDensity + padGui * 2f;
                    quad(tess, x0, y0, x1, y1, 0f,
                            glyph.u1 - padU, glyph.v1 - padV, glyph.u2 + padU, glyph.v2 + padV,
                            cr, cg, cb, a);
                } else {
                    float x0 = x + layout.positions[i] + glyph.x * invDensity;
                    float y0 = baseline + glyph.y * invDensity;
                    float x1 = x0 + glyph.width * invDensity;
                    float y1 = y0 + glyph.height * invDensity;
                    quad(tess, x0, y0, x1, y1, 0f,
                            glyph.u1, glyph.v1, glyph.u2, glyph.v2,
                            cr, cg, cb, a);
                }
            }
            if (activeBatch != 0) {
                tess.draw();
            }
        } finally {
            if (shaderActive) {
                GL20.glUseProgram(prevProgram);
                if (prevAlphaTest) {
                    GL11.glEnable(GL11.GL_ALPHA_TEST);
                }
            }
        }

        if (layout.hasDecorations && mode != MODE_SDF_STROKE) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            tess.startDrawingQuads();
            for (int i = 0; i < count; i++) {
                final int flags = layout.flags[i];
                if ((flags & (TextLayout.UNDERLINE | TextLayout.STRIKETHROUGH)) == 0) {
                    continue;
                }
                final int colorIndex = flags & TextLayout.COLOR_MASK;
                float cr = r, cg = g, cb = b;
                if ((flags & TextLayout.COLOR_RGB) != 0 && layout.rgbColors != null) {
                    int color = layout.rgbColors[i];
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
                final float x0 = x + layout.positions[i];
                final float x1 = x0 + layout.glyphAdvances[i];
                if ((flags & TextLayout.UNDERLINE) != 0) {
                    float y0 = baseline + mUnderlineOffset;
                    rect(tess, x0, y0, x1, y0 + mUnderlineThickness, cr, cg, cb, a);
                }
                if ((flags & TextLayout.STRIKETHROUGH) != 0) {
                    float y0 = baseline + mStrikethroughOffset;
                    rect(tess, x0, y0, x1, y0 + mStrikethroughThickness, cr, cg, cb, a);
                }
            }
            tess.draw();
            if (prevTex2D) {
                GL11.glEnable(GL11.GL_TEXTURE_2D);
            }
        } else if (!prevTex2D) {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }

        if (!prevBlend) {
            GL11.glDisable(GL11.GL_BLEND);
        }
        GL11.glColor4f(r, g, b, a);
        return layout.advance;
    }

    private static void quad(Tessellator tess,
                             float x0, float y0, float x1, float y1, float skew,
                             float u0, float v0, float u1, float v1,
                             float r, float g, float b, float a) {
        tess.setColorRGBA_F(r, g, b, a);
        tess.addVertexWithUV(x0 - skew, y1, 0.0, u0, v1);
        tess.addVertexWithUV(x1 - skew, y1, 0.0, u1, v1);
        tess.addVertexWithUV(x1 + skew, y0, 0.0, u1, v0);
        tess.addVertexWithUV(x0 + skew, y0, 0.0, u0, v0);
    }

    private static void rect(Tessellator tess, float x0, float y0, float x1, float y1,
                             float r, float g, float b, float a) {
        tess.setColorRGBA_F(r, g, b, a);
        tess.addVertex(x0, y1, 0.0);
        tess.addVertex(x1, y1, 0.0);
        tess.addVertex(x1, y0, 0.0);
        tess.addVertex(x0, y0, 0.0);
    }

    // ---- metrics & line breaking ----

    @Override
    public float getShadowOffset() {
        int res = Math.max(mResLevel, 1);
        return Math.max(Math.round(TextLayoutEngine.sShadowOffset * res), 1) / (float) res;
    }

    private static int ceil(float v) {
        return (int) Math.ceil(v - 0.001f);
    }

    @Override
    public synchronized int getStringWidth(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return ceil(lookup(text).advance);
    }

    @Override
    public synchronized int getCharWidth(char c) {
        if (c == '\u00a7') {
            return -1;
        }
        return ceil(lookup(String.valueOf(c)).advance);
    }

    @Nonnull
    @Override
    public synchronized String trimStringToWidth(@Nonnull String text, int width, boolean reverse) {
        final int len = text.length();
        if (len == 0) {
            return text;
        }
        final float[] advances = lookup(text).charAdvances;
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

    @Override
    public synchronized int sizeStringToWidth(@Nonnull String str, int wrapWidth) {
        final int len = str.length();
        if (len == 0) {
            return 0;
        }
        final float[] advances = lookup(str).charAdvances;
        float width = 0;
        int k = 0;
        for (; k < len; ++k) {
            char c = str.charAt(k);
            if (c == '\n') {
                return k;
            }
            if (c == '\u00a7' && k < len - 1) {
                int extLen = TextLayoutEngine.extendedFormatLength(str, k);
                k += extLen > 0 ? extLen - 1 : 1;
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

    private BreakIterator getLineBreaker() {
        Locale locale = icyllis.modernui.ModernUI.getSelectedLocale();
        int lb = sLineBreakStyle;
        int lw = sLineBreakWordStyle;
        if (mLineBreaker == null || lb != mBreakerLbStyle || lw != mBreakerLwStyle || !locale.equals(mBreakerLocale)) {
            ULocale.Builder builder = new ULocale.Builder().setLocale(ULocale.forLocale(locale));
            String lbVal = switch (lb) {
                case LineBreakConfig.LINE_BREAK_STYLE_LOOSE -> "loose";
                case LineBreakConfig.LINE_BREAK_STYLE_NORMAL -> "normal";
                case LineBreakConfig.LINE_BREAK_STYLE_STRICT -> "strict";
                default -> null;
            };
            if (lbVal != null) {
                builder.setUnicodeLocaleKeyword("lb", lbVal);
            }
            if (lw == LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE) {
                builder.setUnicodeLocaleKeyword("lw", "phrase");
            }
            mLineBreaker = BreakIterator.getLineInstance(builder.build());
            mBreakerLbStyle = lb;
            mBreakerLwStyle = lw;
            mBreakerLocale = locale;
        }
        return mLineBreaker;
    }

    @Override
    public synchronized int findLineBreak(@Nonnull String text, int limit) {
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
        BreakIterator breaker = getLineBreaker();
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
                (cp >= 0xE0020 && cp <= 0xE007F);
    }

    // ---- diagnostics ----

    @Override
    public synchronized int getCacheSize() {
        return mCache.size();
    }

    @Override
    public synchronized int getAtlasCount() {
        return mGlyphManager.getAtlasCount();
    }

    @Override
    public int getResLevel() {
        return mResLevel;
    }

    public synchronized void dumpLayoutCache() {
        StringBuilder sb = new StringBuilder("ModernTextEngine LayoutCache (size=");
        sb.append(mCache.size()).append(", resLevel=").append(mResLevel).append(")\n");
        int shown = 0;
        for (var entry : mCache.entrySet()) {
            if (shown++ >= 24) {
                sb.append("... (").append(mCache.size() - 24).append(" more)\n");
                break;
            }
            sb.append("  \"").append(entry.getKey().replace('\n', ' '))
                    .append("\" -> glyphs=").append(entry.getValue().glyphCount)
                    .append(", adv=").append(String.format(Locale.ROOT, "%.2f", entry.getValue().advance))
                    .append('\n');
        }
        ModernUI.LOGGER.info(MARKER, sb.toString());
    }

    @Override
    public synchronized void onDebugDump(@NonNull PrintWriter pw) {
        pw.printf("ModernTextEngine: Enabled=%b, ResLevel=%d, CacheSize=%d, SDF_Fill=%b, SDF_Stroke=%b%n",
                TextLayoutEngine.sEnabled, mResLevel, mCache.size(),
                ModernTextShader.isFillAvailable(), ModernTextShader.isStrokeAvailable());
        mGlyphManager.dumpInfo(pw);
    }
}
