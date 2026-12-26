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

import icyllis.arc3d.engine.Engine;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.graphics.Bitmap;
import icyllis.modernui.graphics.BitmapFactory;
import icyllis.modernui.mc.ModernUI;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjgl.system.MemoryUtil;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

/**
 * LWJGL3ify glyph manager mirroring upstream {@code GlyphManager}: manages dynamic
 * {@link ModernFontAtlas} instances (A8/R8 glyph atlas with 2px SDF border, mipmapped
 * 72x72 color emoji atlas, and RGBA bitmap font atlas) and width-bucketed obfuscated
 * {@link FastCharSet} caches.
 */
@RenderThread
@Lwjgl3Aware
public final class ModernGlyphManager {

    public static final Marker MARKER = MarkerManager.getMarker("Glyph");

    /**
     * 2px transparent border around every A8 glyph for bilinear + SDF stroke sampling.
     */
    public static final int GLYPH_BORDER = 2;
    public static final int IMAGE_SIZE = 256;

    // Upstream emoji texture design (72x72 PNGs)
    public static final int EMOJI_SIZE = 72;
    public static final int EMOJI_ASCENT = 56;
    public static final int EMOJI_SPACING = 4;
    public static final int EMOJI_BASE = 64;

    private static final char[] FAST_CHAR_SEED =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();

    /**
     * Width-bucketed list of baked glyphs for {@code §k} obfuscated rendering.
     */
    public static final class FastCharSet {
        public final List<ModernBakedGlyph> glyphs = new ArrayList<>();
    }

    private static final class GlyphStrike {
        final int strikeId;
        final Int2ObjectOpenHashMap<FastCharSet> fastCharMap = new Int2ObjectOpenHashMap<>(1);
        boolean preloaded;

        GlyphStrike(int strikeId) {
            this.strikeId = strikeId;
        }
    }

    private ModernFontAtlas mFontAtlas;
    private ModernFontAtlas mEmojiAtlas;
    private ModernFontAtlas mBitmapAtlas;

    private final HashMap<Font, GlyphStrike> mFontTable = new HashMap<>();
    private final Random mRandom = new Random();

    private BufferedImage mImage;
    private Graphics2D mGraphics;
    private int[] mImageData;
    private ByteBuffer mImageBuffer;

    private FontRenderContext mFrc;
    private boolean mAntiAliasing = true;
    private boolean mFractionalMetrics = false;

    private long mLastPurgeNanos;

    public ModernGlyphManager() {
        // Defer scratch BufferedImage / native ByteBuffer allocation until the first glyph is rasterized.
    }

    private void ensureScratch() {
        if (mImage != null && mGraphics != null && mImageBuffer != null) {
            return;
        }
        if (mGraphics != null) {
            mGraphics.dispose();
        }
        mImage = new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_ARGB);
        mGraphics = mImage.createGraphics();
        applyHints();
        mImageData = new int[IMAGE_SIZE * IMAGE_SIZE];
        if (mImageBuffer == null) {
            mImageBuffer = MemoryUtil.memAlloc(IMAGE_SIZE * IMAGE_SIZE);
        }
    }

    private void releaseScratch() {
        if (mGraphics != null) {
            mGraphics.dispose();
            mGraphics = null;
        }
        mImage = null;
        mImageData = null;
        if (mImageBuffer != null) {
            MemoryUtil.memFree(mImageBuffer);
            mImageBuffer = null;
        }
    }

    public void setRenderContext(boolean antiAliasing, boolean fractionalMetrics) {
        mAntiAliasing = antiAliasing;
        mFractionalMetrics = fractionalMetrics;
        mFrc = new FontRenderContext(null, antiAliasing, fractionalMetrics);
        applyHints();
    }

    private void applyHints() {
        if (mGraphics == null) {
            return;
        }
        mGraphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, mAntiAliasing
                ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        mGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, mAntiAliasing
                ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
        mGraphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, mFractionalMetrics
                ? RenderingHints.VALUE_FRACTIONALMETRICS_ON : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        mGraphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        mGraphics.setBackground(new Color(0, 0, 0, 0));
    }

    @NonNull
    public FontRenderContext getFontRenderContext() {
        if (mFrc == null) {
            setRenderContext(mAntiAliasing, mFractionalMetrics);
        }
        return mFrc;
    }

    private GlyphStrike getStrike(@NonNull Font font) {
        return mFontTable.computeIfAbsent(font, __ -> new GlyphStrike(mFontTable.size() + 1));
    }

    private static long glyphKey(int strikeId, int glyphCode) {
        return ((long) strikeId << 32) | (glyphCode & 0xFFFFFFFFL);
    }

    @Nullable
    public ModernBakedGlyph lookupOutlineGlyph(@NonNull Font font, int glyphCode) {
        GlyphStrike strike = getStrike(font);
        long key = glyphKey(strike.strikeId, glyphCode);
        if (mFontAtlas == null) {
            mFontAtlas = new ModernFontAtlas(Engine.MASK_FORMAT_A8, GLYPH_BORDER, true);
        }
        ModernBakedGlyph glyph = mFontAtlas.getGlyph(key);
        if (glyph != null && !glyph.isBaked()) {
            return cacheOutlineGlyph(font, strike, glyphCode, glyph, key);
        }
        return glyph;
    }

    @Nullable
    private ModernBakedGlyph cacheOutlineGlyph(@NonNull Font font, @NonNull GlyphStrike strike,
                                               int glyphCode, @NonNull ModernBakedGlyph glyph, long key) {
        try {
            FontRenderContext frc = getFontRenderContext();
            GlyphVector vector = font.createGlyphVector(frc, new int[]{glyphCode});
            Rectangle bounds = vector.getPixelBounds(frc, 0, 0);
            if (bounds.width <= 0 || bounds.height <= 0) {
                mFontAtlas.setNoPixels(key);
                return null;
            }
            int bw = bounds.width + GLYPH_BORDER * 2;
            int bh = bounds.height + GLYPH_BORDER * 2;
            if (bw > IMAGE_SIZE || bh > IMAGE_SIZE) {
                mFontAtlas.setNoPixels(key);
                return null;
            }
            glyph.x = bounds.x;
            glyph.y = bounds.y;
            glyph.width = (short) bounds.width;
            glyph.height = (short) bounds.height;

            ensureScratch();
            Graphics2D g = mGraphics;
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, bw, bh);
            g.setComposite(AlphaComposite.SrcOver);
            g.setColor(Color.WHITE);
            g.drawGlyphVector(vector, GLYPH_BORDER - bounds.x, GLYPH_BORDER - bounds.y);

            mImage.getRGB(0, 0, bw, bh, mImageData, 0, bw);
            mImageBuffer.clear();
            final int total = bw * bh;
            for (int i = 0; i < total; i++) {
                mImageBuffer.put((byte) (mImageData[i] >>> 24));
            }
            mImageBuffer.flip();

            if (!mFontAtlas.stitch(glyph, mImageBuffer)) {
                glyph.x = ModernBakedGlyph.UNBAKED;
                return null;
            }
            int bucket = computeWidthBucket(glyph, font.getSize2D());
            strike.fastCharMap.computeIfAbsent(bucket, __ -> new FastCharSet()).glyphs.add(glyph);
            return glyph;
        } catch (Throwable t) {
            ModernUI.LOGGER.error(MARKER, "Failed to rasterize glyph {} of {}", glyphCode, font, t);
            mFontAtlas.setNoPixels(key);
            return null;
        }
    }

    private static int computeWidthBucket(@NonNull ModernBakedGlyph glyph, float fontSize) {
        return Math.max(1, Math.round(glyph.width * 8.0f / Math.max(fontSize, 1.0f)));
    }

    /**
     * Picks a random obfuscated glyph with a matching visual width bucket for {@code §k}.
     */
    @Nullable
    public ModernBakedGlyph lookupObfuscatedGlyph(@NonNull Font font, @NonNull ModernBakedGlyph original) {
        GlyphStrike strike = getStrike(font);
        if (!strike.preloaded) {
            strike.preloaded = true;
            GlyphVector vec = font.createGlyphVector(getFontRenderContext(), FAST_CHAR_SEED);
            int n = vec.getNumGlyphs();
            for (int i = 0; i < n; i++) {
                lookupOutlineGlyph(font, vec.getGlyphCode(i));
            }
        }
        int bucket = computeWidthBucket(original, font.getSize2D());
        FastCharSet set = strike.fastCharMap.get(bucket);
        if (set == null || set.glyphs.isEmpty()) {
            // fallback to nearest non-empty bucket
            int bestDiff = Integer.MAX_VALUE;
            for (var entry : strike.fastCharMap.int2ObjectEntrySet()) {
                if (!entry.getValue().glyphs.isEmpty()) {
                    int diff = Math.abs(entry.getIntKey() - bucket);
                    if (diff < bestDiff) {
                        bestDiff = diff;
                        set = entry.getValue();
                    }
                }
            }
        }
        if (set == null || set.glyphs.isEmpty()) {
            return original;
        }
        return set.glyphs.get(mRandom.nextInt(set.glyphs.size()));
    }

    @Nullable
    public ModernBakedGlyph lookupEmoji(@NonNull EmojiData data, int emojiId) {
        if (emojiId <= 0) {
            return null;
        }
        if (mEmojiAtlas == null) {
            mEmojiAtlas = new ModernFontAtlas(Engine.MASK_FORMAT_ARGB, 0, true);
        }
        long key = emojiId & 0xFFFFFFFFL;
        ModernBakedGlyph glyph = mEmojiAtlas.getGlyph(key);
        if (glyph != null && !glyph.isBaked()) {
            return cacheEmoji(data, emojiId, glyph, key);
        }
        return glyph;
    }

    @Nullable
    private ModernBakedGlyph cacheEmoji(@NonNull EmojiData data, int emojiId,
                                        @NonNull ModernBakedGlyph glyph, long key) {
        var opts = new BitmapFactory.Options();
        opts.inPreferredFormat = Bitmap.Format.RGBA_8888;
        try (InputStream stream = data.openImage(emojiId)) {
            if (stream == null) {
                mEmojiAtlas.setNoPixels(key);
                return null;
            }
            try (Bitmap bitmap = BitmapFactory.decodeStream(stream, opts)) {
                if (bitmap == null || bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) {
                    mEmojiAtlas.setNoPixels(key);
                    return null;
                }
                int w = bitmap.getWidth();
                int h = bitmap.getHeight();
                glyph.x = 0;
                glyph.y = -EMOJI_ASCENT;
                glyph.width = (short) w;
                glyph.height = (short) h;
                ByteBuffer pixels = MemoryUtil.memByteBuffer(bitmap.getAddress(), (int) bitmap.getSize());
                if (!mEmojiAtlas.stitch(glyph, pixels)) {
                    glyph.x = ModernBakedGlyph.UNBAKED;
                    return null;
                }
                return glyph;
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(MARKER, "Failed to decode emoji {}", data.getFileName(emojiId), t);
            mEmojiAtlas.setNoPixels(key);
            return null;
        }
    }

    @Nullable
    public ModernBakedGlyph lookupBitmapGlyph(@NonNull VanillaBitmapFont bitmapFont, int codePoint) {
        if (mBitmapAtlas == null) {
            mBitmapAtlas = new ModernFontAtlas(Engine.MASK_FORMAT_ARGB, 0, false);
        }
        long key = codePoint & 0xFFFFFFFFL;
        ModernBakedGlyph glyph = mBitmapAtlas.getGlyph(key);
        if (glyph != null && !glyph.isBaked()) {
            VanillaBitmapFont.BitmapGlyphData data = bitmapFont.getGlyphData(codePoint);
            if (data == null || data.width <= 0 || data.height <= 0) {
                mBitmapAtlas.setNoPixels(key);
                return null;
            }
            glyph.x = 0;
            glyph.y = Math.round(data.offsetY);
            glyph.width = (short) data.width;
            glyph.height = (short) data.height;
            glyph.bitmapAdvance = data.advance;
            ByteBuffer pixels = toRgbaBuffer(data);
            try {
                if (!mBitmapAtlas.stitch(glyph, pixels)) {
                    glyph.x = ModernBakedGlyph.UNBAKED;
                    return null;
                }
            } finally {
                MemoryUtil.memFree(pixels);
            }
        }
        return glyph;
    }

    @NonNull
    private static ByteBuffer toRgbaBuffer(@NonNull VanillaBitmapFont.BitmapGlyphData data) {
        ByteBuffer buf = MemoryUtil.memAlloc(data.width * data.height * 4);
        for (int argb : data.argb) {
            buf.put((byte) (argb >> 16));
            buf.put((byte) (argb >> 8));
            buf.put((byte) argb);
            buf.put((byte) (argb >>> 24));
        }
        buf.flip();
        return buf;
    }

    @Nullable
    public ModernFontAtlas getFontAtlas() {
        return mFontAtlas;
    }

    @Nullable
    public ModernFontAtlas getEmojiAtlas() {
        return mEmojiAtlas;
    }

    @Nullable
    public ModernFontAtlas getBitmapAtlas() {
        return mBitmapAtlas;
    }

    public int getAtlasCount() {
        int c = 0;
        if (mFontAtlas != null && mFontAtlas.getTextureId() != 0) c++;
        if (mEmojiAtlas != null && mEmojiAtlas.getTextureId() != 0) c++;
        if (mBitmapAtlas != null && mBitmapAtlas.getTextureId() != 0) c++;
        return c;
    }

    public void onEndRenderTick() {
        long now = System.nanoTime();
        if (now - mLastPurgeNanos >= 20_000_000_000L) {
            mLastPurgeNanos = now;
            compact();
        }
    }

    public void compact() {
        boolean evicted = false;
        if (mFontAtlas != null && mFontAtlas.compact()) {
            evicted = true;
        }
        if (mEmojiAtlas != null && mEmojiAtlas.compact()) {
            evicted = true;
        }
        if (mBitmapAtlas != null && mBitmapAtlas.compact()) {
            evicted = true;
        }
        if (evicted) {
            for (GlyphStrike strike : mFontTable.values()) {
                for (FastCharSet set : strike.fastCharMap.values()) {
                    set.glyphs.removeIf(g -> !g.isBaked());
                }
            }
        }
    }

    public void reload() {
        if (mFontAtlas != null) {
            mFontAtlas.close();
            mFontAtlas = null;
        }
        if (mEmojiAtlas != null) {
            mEmojiAtlas.close();
            mEmojiAtlas = null;
        }
        if (mBitmapAtlas != null) {
            mBitmapAtlas.close();
            mBitmapAtlas = null;
        }
        for (GlyphStrike strike : mFontTable.values()) {
            strike.fastCharMap.clear();
        }
        mFontTable.clear();
    }

    /**
     * Releases all GPU atlases, cached strikes, and CPU/native scratch buffers when the
     * Modern Text Engine is disabled.
     */
    public void shutdown() {
        reload();
        releaseScratch();
    }

    public void dumpInfo(@NonNull PrintWriter pw) {
        if (mFontAtlas != null) {
            mFontAtlas.dumpInfo(pw, "FontAtlas");
        }
        if (mEmojiAtlas != null) {
            mEmojiAtlas.dumpInfo(pw, "EmojiAtlas");
        }
        if (mBitmapAtlas != null) {
            mBitmapAtlas.dumpInfo(pw, "BitmapAtlas");
        }
    }

    public void dumpAtlasesToDisk() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "screenshots");
        if (mFontAtlas != null) {
            mFontAtlas.dumpToPng(new File(dir, "modernui_atlas_font.png"));
        }
        if (mEmojiAtlas != null) {
            mEmojiAtlas.dumpToPng(new File(dir, "modernui_atlas_emoji.png"));
        }
        if (mBitmapAtlas != null) {
            mBitmapAtlas.dumpToPng(new File(dir, "modernui_atlas_bitmap.png"));
        }
    }
}
