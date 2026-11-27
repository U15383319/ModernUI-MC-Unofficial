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

import icyllis.arc3d.core.Rect2i;
import icyllis.arc3d.core.RectanglePacker;
import icyllis.arc3d.engine.Engine;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.graphics.Bitmap;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.text.TextUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Dynamic resizing OpenGL font texture atlas backed by Arc3D's {@link RectanglePacker},
 * matching upstream {@code ModernFontAtlas}.
 * <p>
 * Starts at 1024x1024 (2x2 chunks of 512x512) and doubles height/width alternately up to
 * 4096x4096 (RGBA) or 8192x8192 (A8/R8 swizzled).
 */
@RenderThread
public final class ModernFontAtlas {

    public static final int CHUNK_SIZE = 512;

    /**
     * When true, A8 direct-mask rendering uses linear filtering instead of nearest.
     * SDF rendering always temporarily forces linear filtering.
     */
    public static volatile boolean sLinearSamplingA8Atlas = false;

    private record Chunk(int x, int y, RectanglePacker packer) {
    }

    private final Long2ObjectOpenHashMap<ModernBakedGlyph> mGlyphs = new Long2ObjectOpenHashMap<>();
    private final List<Chunk> mChunks = new ArrayList<>();
    private final Rect2i mRect = new Rect2i();

    private final int mMaskFormat;
    private final int mBorderWidth;
    private final int mMaxTextureSize;
    private final boolean mLinearSampling;
    private final boolean mUseMipmaps;

    private int mTexture;
    private int mWidth;
    private int mHeight;
    private int mLastCompactChunkIndex;

    public ModernFontAtlas(int maskFormat, int borderWidth, boolean linearSampling) {
        mMaskFormat = maskFormat;
        mBorderWidth = borderWidth;
        int glMax = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        mMaxTextureSize = Math.min(Math.max(glMax, 1024),
                maskFormat == Engine.MASK_FORMAT_A8 ? 8192 : 4096);
        mLinearSampling = linearSampling;
        mUseMipmaps = linearSampling && maskFormat == Engine.MASK_FORMAT_ARGB;
    }

    public int getMaskFormat() {
        return mMaskFormat;
    }

    public int getTextureId() {
        return mTexture;
    }

    public int getWidth() {
        return mWidth;
    }

    public int getHeight() {
        return mHeight;
    }

    public int getGlyphCount() {
        int count = 0;
        for (ModernBakedGlyph g : mGlyphs.values()) {
            if (g != null && g.isBaked()) {
                count++;
            }
        }
        return count;
    }

    public int getChunkCount() {
        return mChunks.size();
    }

    public double getCoverage() {
        if (mChunks.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (Chunk c : mChunks) {
            sum += c.packer.getCoverage();
        }
        return sum / mChunks.size();
    }

    public long getMemorySize() {
        return (long) mWidth * mHeight * (mMaskFormat == Engine.MASK_FORMAT_A8 ? 1L : 4L);
    }

    @Nullable
    public ModernBakedGlyph getGlyph(long key) {
        return mGlyphs.computeIfAbsent(key, __ -> new ModernBakedGlyph());
    }

    public void setNoPixels(long key) {
        mGlyphs.put(key, null);
    }

    /**
     * Packs and uploads a glyph into this atlas, resizing dynamically if full.
     *
     * @param glyph  baked glyph with width/height set (excluding border)
     * @param pixels pixel buffer including {@code mBorderWidth} on all 4 sides
     * @return true if stitched successfully
     */
    public boolean stitch(@NonNull ModernBakedGlyph glyph, @NonNull ByteBuffer pixels) {
        if (mTexture == 0) {
            if (!resize()) {
                return false;
            }
        }
        final int w = glyph.width + mBorderWidth * 2;
        final int h = glyph.height + mBorderWidth * 2;
        var rect = mRect;
        rect.set(0, 0, w, h);

        boolean inserted = tryInsert(rect);
        if (!inserted) {
            if (resize()) {
                rect.set(0, 0, w, h);
                inserted = tryInsert(rect);
            }
        }
        if (!inserted) {
            return false;
        }

        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, mTexture);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

        if (mMaskFormat == Engine.MASK_FORMAT_A8) {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0,
                    rect.x(), rect.y(), rect.width(), rect.height(),
                    GL11.GL_ALPHA, GL11.GL_UNSIGNED_BYTE, pixels);
        } else {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0,
                    rect.x(), rect.y(), rect.width(), rect.height(),
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            if (mUseMipmaps) {
                uploadMipLevel1(rect.x(), rect.y(), rect.width(), rect.height(), pixels);
            }
        }
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);

        // exclude transparent border from UVs
        glyph.u1 = (float) (rect.left() + mBorderWidth) / mWidth;
        glyph.v1 = (float) (rect.top() + mBorderWidth) / mHeight;
        glyph.u2 = (float) (rect.right() - mBorderWidth) / mWidth;
        glyph.v2 = (float) (rect.bottom() - mBorderWidth) / mHeight;
        return true;
    }

    private void uploadMipLevel1(int x, int y, int w, int h, @NonNull ByteBuffer level0) {
        int mw = w >> 1;
        int mh = h >> 1;
        if (mw <= 0 || mh <= 0) {
            return;
        }
        ByteBuffer mip = MemoryUtil.memAlloc(mw * mh * 4);
        try {
            int base = level0.position();
            for (int my = 0; my < mh; my++) {
                int sy = my << 1;
                for (int mx = 0; mx < mw; mx++) {
                    int sx = mx << 1;
                    int rSum = 0, gSum = 0, bSum = 0, aSum = 0;
                    for (int dy = 0; dy < 2; dy++) {
                        for (int dx = 0; dx < 2; dx++) {
                            int idx = base + ((sy + dy) * w + (sx + dx)) * 4;
                            int r = level0.get(idx) & 0xFF;
                            int g = level0.get(idx + 1) & 0xFF;
                            int b = level0.get(idx + 2) & 0xFF;
                            int a = level0.get(idx + 3) & 0xFF;
                            // alpha-weighted mean avoids dark halo on transparent edges
                            rSum += r * a;
                            gSum += g * a;
                            bSum += b * a;
                            aSum += a;
                        }
                    }
                    int outA = (aSum + 2) >> 2;
                    if (aSum > 0) {
                        mip.put((byte) (rSum / aSum));
                        mip.put((byte) (gSum / aSum));
                        mip.put((byte) (bSum / aSum));
                        mip.put((byte) outA);
                    } else {
                        mip.put((byte) 0).put((byte) 0).put((byte) 0).put((byte) 0);
                    }
                }
            }
            mip.flip();
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 1,
                    x >> 1, y >> 1, mw, mh,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, mip);
        } finally {
            MemoryUtil.memFree(mip);
        }
    }

    private boolean tryInsert(@NonNull Rect2i rect) {
        for (int i = 0; i < mChunks.size(); i++) {
            Chunk chunk = mChunks.get(i);
            if (chunk.packer.addRect(rect)) {
                rect.offset(chunk.x, chunk.y);
                return true;
            }
        }
        return false;
    }

    private boolean resize() {
        if (mTexture == 0) {
            mWidth = mHeight = CHUNK_SIZE * 2; // 1024x1024
            mTexture = createTexture(mWidth, mHeight);
            for (int x = 0; x < mWidth; x += CHUNK_SIZE) {
                for (int y = 0; y < mHeight; y += CHUNK_SIZE) {
                    mChunks.add(new Chunk(x, y, RectanglePacker.make(CHUNK_SIZE, CHUNK_SIZE)));
                }
            }
            return true;
        }

        final int oldWidth = mWidth;
        final int oldHeight = mHeight;
        if (oldWidth >= mMaxTextureSize && oldHeight >= mMaxTextureSize) {
            ModernUI.LOGGER.warn(ModernGlyphManager.MARKER,
                    "Font atlas reached max texture size {}x{} (format={})", mWidth, mHeight, mMaskFormat);
            return false;
        }

        final boolean vertical;
        if (mHeight != mWidth) {
            mWidth <<= 1;
            for (int x = mWidth / 2; x < mWidth; x += CHUNK_SIZE) {
                for (int y = 0; y < mHeight; y += CHUNK_SIZE) {
                    mChunks.add(new Chunk(x, y, RectanglePacker.make(CHUNK_SIZE, CHUNK_SIZE)));
                }
            }
            vertical = false;
        } else {
            mHeight <<= 1;
            for (int x = 0; x < mWidth; x += CHUNK_SIZE) {
                for (int y = mHeight / 2; y < mHeight; y += CHUNK_SIZE) {
                    mChunks.add(new Chunk(x, y, RectanglePacker.make(CHUNK_SIZE, CHUNK_SIZE)));
                }
            }
            vertical = true;
        }

        int newTexture = createTexture(mWidth, mHeight);
        copyTexture(mTexture, newTexture, oldWidth, oldHeight, mMaskFormat == Engine.MASK_FORMAT_A8);
        GlStateManager.deleteTexture(mTexture);
        mTexture = newTexture;

        if (mUseMipmaps) {
            int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, mTexture);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        }

        for (ModernBakedGlyph glyph : mGlyphs.values()) {
            if (glyph == null || !glyph.isBaked()) {
                continue;
            }
            if (vertical) {
                glyph.v1 *= 0.5f;
                glyph.v2 *= 0.5f;
            } else {
                glyph.u1 *= 0.5f;
                glyph.u2 *= 0.5f;
            }
        }
        ModernUI.LOGGER.debug(ModernGlyphManager.MARKER,
                "Resized font atlas (format={}) to {}x{}", mMaskFormat, mWidth, mHeight);
        return true;
    }

    private int createTexture(int width, int height) {
        int tex = GlStateManager.generateTexture();
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);

        boolean linear = mLinearSampling && (sLinearSamplingA8Atlas || mMaskFormat == Engine.MASK_FORMAT_ARGB);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        if (mUseMipmaps) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 1);
        } else {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                    linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER,
                    linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        }

        int bpp = mMaskFormat == Engine.MASK_FORMAT_A8 ? 1 : 4;
        ByteBuffer zeros = MemoryUtil.memCalloc(width * height * bpp);
        try {
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            if (mMaskFormat == Engine.MASK_FORMAT_A8) {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_ALPHA8, width, height, 0,
                        GL11.GL_ALPHA, GL11.GL_UNSIGNED_BYTE, zeros);
            } else {
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, zeros);
                if (mUseMipmaps) {
                    int mw = width >> 1;
                    int mh = height >> 1;
                    zeros.limit(mw * mh * 4);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 1, GL11.GL_RGBA8, mw, mh, 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, zeros);
                }
            }
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        } finally {
            MemoryUtil.memFree(zeros);
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
        return tex;
    }

    private static void copyTexture(int srcTex, int dstTex, int width, int height, boolean isA8) {
        int bpp = isA8 ? 1 : 4;
        int format = isA8 ? GL11.GL_ALPHA : GL11.GL_RGBA;
        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * bpp);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, srcTex);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, format, GL11.GL_UNSIGNED_BYTE, pixels);

            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, dstTex);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, width, height,
                    format, GL11.GL_UNSIGNED_BYTE, pixels);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            MemoryUtil.memFree(pixels);
        }
    }

    /**
     * Applies linear or nearest filtering to the currently bound atlas texture.
     */
    public void applyFilter(boolean forceLinear) {
        if (mTexture == 0 || mUseMipmaps) {
            return;
        }
        int mode = (forceLinear || (mLinearSampling && sLinearSamplingA8Atlas))
                ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, mode);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, mode);
    }

    /**
     * Evicts one chunk when the atlas has reached maximum size and high coverage.
     */
    public boolean compact() {
        if (mWidth < mMaxTextureSize || mHeight < mMaxTextureSize || mChunks.isEmpty()) {
            return false;
        }
        if (getCoverage() < 0.85) {
            return false;
        }
        int idx = Math.floorMod(mLastCompactChunkIndex++, mChunks.size());
        Chunk chunk = mChunks.get(idx);
        chunk.packer.clear();

        float uMin = (float) chunk.x / mWidth;
        float vMin = (float) chunk.y / mHeight;
        float uMax = (float) (chunk.x + CHUNK_SIZE) / mWidth;
        float vMax = (float) (chunk.y + CHUNK_SIZE) / mHeight;

        int evicted = 0;
        for (ModernBakedGlyph glyph : mGlyphs.values()) {
            if (glyph != null && glyph.isBaked()) {
                if (glyph.u1 >= uMin && glyph.u2 <= uMax && glyph.v1 >= vMin && glyph.v2 <= vMax) {
                    glyph.x = ModernBakedGlyph.UNBAKED;
                    evicted++;
                }
            }
        }
        // clear chunk pixels to zero
        int bpp = mMaskFormat == Engine.MASK_FORMAT_A8 ? 1 : 4;
        ByteBuffer zeros = MemoryUtil.memCalloc(CHUNK_SIZE * CHUNK_SIZE * bpp);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, mTexture);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            if (mMaskFormat == Engine.MASK_FORMAT_A8) {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, chunk.x, chunk.y, CHUNK_SIZE, CHUNK_SIZE,
                        GL11.GL_ALPHA, GL11.GL_UNSIGNED_BYTE, zeros);
            } else {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, chunk.x, chunk.y, CHUNK_SIZE, CHUNK_SIZE,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, zeros);
            }
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            MemoryUtil.memFree(zeros);
        }
        ModernUI.LOGGER.debug(ModernGlyphManager.MARKER,
                "Compacted font atlas chunk #{}, evicted {} glyphs", idx, evicted);
        return evicted > 0;
    }

    public void dumpInfo(@NonNull PrintWriter pw, @NonNull String name) {
        pw.printf("%s: %dx%d, Chunks=%d, Glyphs=%d, Coverage=%.1f%%, Memory=%s%n",
                name, mWidth, mHeight, mChunks.size(), getGlyphCount(),
                getCoverage() * 100.0, TextUtils.binaryCompact(getMemorySize()));
    }

    public void dumpToPng(@NonNull File outFile) {
        if (mTexture == 0 || mWidth <= 0 || mHeight <= 0) {
            return;
        }
        boolean isA8 = mMaskFormat == Engine.MASK_FORMAT_A8;
        Bitmap bitmap = Bitmap.createBitmap(mWidth, mHeight,
                isA8 ? Bitmap.Format.GRAY_8 : Bitmap.Format.RGBA_8888);
        try (bitmap) {
            int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, mTexture);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0,
                    isA8 ? GL11.GL_ALPHA : GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, bitmap.getAddress());
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex);
            File parent = outFile.getParentFile();
            if (parent != null) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            bitmap.saveToFile(Bitmap.SaveFormat.PNG, 0, outFile);
            ModernUI.LOGGER.info(ModernGlyphManager.MARKER, "Saved atlas dump to {}", outFile.getAbsolutePath());
        } catch (IOException e) {
            ModernUI.LOGGER.warn(ModernGlyphManager.MARKER, "Failed to dump atlas {}", outFile, e);
        }
    }

    public void close() {
        if (mTexture != 0) {
            GlStateManager.deleteTexture(mTexture);
            mTexture = 0;
        }
        mGlyphs.clear();
        mChunks.clear();
        mWidth = 0;
        mHeight = 0;
        mLastCompactChunkIndex = 0;
    }
}
