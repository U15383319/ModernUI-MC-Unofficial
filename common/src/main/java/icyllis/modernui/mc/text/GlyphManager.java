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
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.annotation.Nonnull;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Rasterizes glyphs with Java AWT and packs them into alpha-only (1 byte per pixel)
 * OpenGL texture atlases. All methods must be called on the render thread.
 */
public final class GlyphManager {

    /**
     * A glyph image in an atlas. Offsets and sizes are in device pixels, offsets are
     * relative to the pen position on the baseline.
     */
    public static final class GlyphInfo {

        public static final GlyphInfo EMPTY = new GlyphInfo(0, 0, 0, 0, 0, 0, 0, 0, 0);

        public final int texture;
        public final int offsetX;
        public final int offsetY;
        public final int width;
        public final int height;
        public final float u0;
        public final float v0;
        public final float u1;
        public final float v1;

        GlyphInfo(int texture, int offsetX, int offsetY, int width, int height,
                  float u0, float v0, float u1, float v1) {
            this.texture = texture;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.width = width;
            this.height = height;
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
        }
    }

    private static final int ATLAS_SIZE = 1024;
    // transparent border around each glyph, for linear sampling
    private static final int PADDING = 1;
    // 4px transparent border around each emoji so 3-level mipmaps (0..2) never bleed between neighbors
    private static final int EMOJI_PADDING = 4;
    private static final int EMOJI_MAX_MIP_LEVEL = 2;

    private static final class Atlas {

        final int texture;
        final int padding;
        int cursorX;
        int cursorY;
        int rowHeight;

        Atlas(int texture, int padding) {
            this.texture = texture;
            this.padding = padding;
            this.cursorX = padding;
            this.cursorY = padding;
        }
    }

    private final List<Atlas> mAtlases = new ArrayList<>();
    // RGBA atlases for emoji
    private final List<Atlas> mColorAtlases = new ArrayList<>();
    // Nearest-filtered RGBA atlases for resource-pack bitmap fonts
    private final List<Atlas> mBitmapAtlases = new ArrayList<>();
    // (size, id) -> emoji
    private final Long2ObjectOpenHashMap<GlyphInfo> mEmojis = new Long2ObjectOpenHashMap<>();
    // codePoint -> resource-pack bitmap glyph (width/height in source texels, offsetY in GUI px)
    private final Long2ObjectOpenHashMap<GlyphInfo> mBitmaps = new Long2ObjectOpenHashMap<>();
    // font size -> (font index, style, glyph code) -> glyph
    private final HashMap<Float, Long2ObjectOpenHashMap<GlyphInfo>> mGlyphs = new HashMap<>();

    private BufferedImage mImage;
    private Graphics2D mGraphics;
    private ByteBuffer mUploadBuffer;

    private FontRenderContext mFrc;
    private boolean mAntiAliasing;

    GlyphManager() {
    }

    void setRenderContext(@Nonnull FontRenderContext frc, boolean antiAliasing) {
        mFrc = frc;
        mAntiAliasing = antiAliasing;
        if (mGraphics != null) {
            applyHints(mGraphics);
        }
    }

    private void applyHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, mAntiAliasing
                ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, mAntiAliasing
                ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, mFrc.usesFractionalMetrics()
                ? RenderingHints.VALUE_FRACTIONALMETRICS_ON : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static long key(int fontIndex, int style, int glyphCode) {
        return ((long) fontIndex << 40) | ((long) style << 32) | (glyphCode & 0xFFFFFFFFL);
    }

    /**
     * Returns the glyph image, rasterize it if absent.
     *
     * @param font the derived font of the given font index and style
     */
    @Nonnull
    public GlyphInfo lookupGlyph(@Nonnull Font font, int fontIndex, int style, int glyphCode) {
        long key = key(fontIndex, style, glyphCode);
        Long2ObjectOpenHashMap<GlyphInfo> glyphs = mGlyphs.computeIfAbsent(font.getSize2D(),
                __ -> new Long2ObjectOpenHashMap<>());
        GlyphInfo glyph = glyphs.get(key);
        if (glyph == null) {
            try {
                glyph = rasterize(font, glyphCode);
            } catch (Throwable t) {
                ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to rasterize glyph {} of {}",
                        glyphCode, font, t);
                glyph = GlyphInfo.EMPTY;
            }
            glyphs.put(key, glyph);
        }
        return glyph;
    }

    @Nonnull
    private GlyphInfo rasterize(@Nonnull Font font, int glyphCode) {
        GlyphVector vector = font.createGlyphVector(mFrc, new int[]{glyphCode});
        Rectangle bounds = vector.getGlyphPixelBounds(0, mFrc, 0, 0);
        if (bounds.width <= 0 || bounds.height <= 0) {
            return GlyphInfo.EMPTY;
        }
        final int width = bounds.width + PADDING * 2;
        final int height = bounds.height + PADDING * 2;
        if (width > ATLAS_SIZE / 2 || height > ATLAS_SIZE / 2) {
            // too large, very unlikely
            return GlyphInfo.EMPTY;
        }
        ensureImage(width, height);

        Graphics2D g = mGraphics;
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, width, height);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(Color.WHITE);
        g.drawGlyphVector(vector, PADDING - bounds.x, PADDING - bounds.y);

        // upload as RGBA8 (255, 255, 255, alpha) to match vanilla font textures so GLSL shaders
        // (OptiFine/Iris) sample RGB=(1,1,1) instead of (0,0,0) from GL_ALPHA8
        ByteBuffer buffer = mUploadBuffer;
        buffer.clear();
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            mImage.getRGB(0, y, width, 1, row, 0, width);
            for (int x = 0; x < width; x++) {
                buffer.put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF).put((byte) (row[x] >>> 24));
            }
        }
        buffer.flip();

        Atlas atlas = allocate(mAtlases, width, height, false, true, false, PADDING);
        int x = atlas.cursorX;
        int y = atlas.cursorY;
        atlas.cursorX += width + PADDING;
        atlas.rowHeight = Math.max(atlas.rowHeight, height);

        GlStateManager.bindTexture(atlas.texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, width, height,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);

        final float inv = 1.0f / ATLAS_SIZE;
        return new GlyphInfo(atlas.texture,
                bounds.x - PADDING, bounds.y - PADDING, width, height,
                x * inv, y * inv, (x + width) * inv, (y + height) * inv);
    }

    private void ensureImage(int width, int height) {
        if (mImage == null || mImage.getWidth() < width || mImage.getHeight() < height) {
            int w = Math.max(width, mImage == null ? 128 : mImage.getWidth());
            int h = Math.max(height, mImage == null ? 128 : mImage.getHeight());
            if (mGraphics != null) {
                mGraphics.dispose();
            }
            mImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            mGraphics = mImage.createGraphics();
            applyHints(mGraphics);
            mUploadBuffer = GLAllocation.createDirectByteBuffer(w * h * 4);
        }
    }

    @Nonnull
    private static Atlas allocate(List<Atlas> atlases, int width, int height,
                                  boolean color, boolean linear, boolean mipmap, int padding) {
        Atlas atlas = atlases.isEmpty() ? null : atlases.get(atlases.size() - 1);
        if (atlas != null) {
            if (atlas.cursorX + width + padding > ATLAS_SIZE) {
                // next row (align cursorY to 4px when mipmapped so sub-levels align cleanly)
                atlas.cursorX = padding;
                int nextY = atlas.cursorY + atlas.rowHeight + padding;
                if (mipmap) {
                    nextY = (nextY + 3) & ~3;
                }
                atlas.cursorY = nextY;
                atlas.rowHeight = 0;
            }
            if (atlas.cursorY + height + padding <= ATLAS_SIZE) {
                return atlas;
            }
        }
        atlas = new Atlas(createTexture(color, linear, mipmap), padding);
        atlases.add(atlas);
        ModernUI.LOGGER.debug(ModernUI.MARKER, "Created {} atlas #{}", color ? "color" : "glyph", atlases.size());
        return atlas;
    }

    /**
     * Uploads and caches a resource-pack bitmap glyph (nearest-filtered).
     * Returned {@link GlyphInfo#width} and {@link GlyphInfo#height} are in source texels;
     * {@link GlyphInfo#offsetY} is in GUI pixels relative to the baseline.
     */
    @Nonnull
    public GlyphInfo lookupBitmapGlyph(@Nonnull VanillaBitmapFont bitmapFont, int codePoint) {
        long key = codePoint & 0xFFFFFFFFL;
        GlyphInfo glyph = mBitmaps.get(key);
        if (glyph == null) {
            try {
                VanillaBitmapFont.BitmapGlyphData data = bitmapFont.getGlyphData(codePoint);
                if (data == null || data.width <= 0 || data.height <= 0
                        || data.width > ATLAS_SIZE / 2 || data.height > ATLAS_SIZE / 2) {
                    glyph = GlyphInfo.EMPTY;
                } else {
                    ByteBuffer buffer = GLAllocation.createDirectByteBuffer(data.width * data.height * 4);
                    for (int argb : data.argb) {
                        buffer.put((byte) (argb >> 16))
                                .put((byte) (argb >> 8))
                                .put((byte) argb)
                                .put((byte) (argb >>> 24));
                    }
                    buffer.flip();

                    Atlas atlas = allocate(mBitmapAtlases, data.width, data.height, true, false, false, PADDING);
                    int x = atlas.cursorX;
                    int y = atlas.cursorY;
                    atlas.cursorX += data.width + PADDING;
                    atlas.rowHeight = Math.max(atlas.rowHeight, data.height);

                    GlStateManager.bindTexture(atlas.texture);
                    GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                    GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
                    GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                    GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                    GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, data.width, data.height,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);

                    final float inv = 1.0f / ATLAS_SIZE;
                    glyph = new GlyphInfo(atlas.texture,
                            0, Math.round(data.offsetY), data.width, data.height,
                            x * inv, y * inv, (x + data.width) * inv, (y + data.height) * inv);
                }
            } catch (Throwable t) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to upload bitmap glyph U+{}",
                        Integer.toHexString(codePoint), t);
                glyph = GlyphInfo.EMPTY;
            }
            mBitmaps.put(key, glyph);
        }
        return glyph;
    }

    /**
     * Returns the emoji image scaled to the given size in device pixels, load it if absent.
     *
     * @param id      emoji id
     * @param size    image size in device pixels
     * @param offsetX offset of the image from pen position, in device pixels
     * @param offsetY offset of the image from baseline, in device pixels
     */
    @Nonnull
    public GlyphInfo lookupEmoji(@Nonnull EmojiData data, int id, int size, int offsetX, int offsetY) {
        long key = ((long) size << 32) | (id & 0xFFFFFFFFL);
        GlyphInfo glyph = mEmojis.get(key);
        if (glyph == null) {
            try {
                glyph = rasterizeEmoji(data, id, size, offsetX, offsetY);
            } catch (Throwable t) {
                ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to load emoji {}", data.getFileName(id), t);
                glyph = GlyphInfo.EMPTY;
            }
            mEmojis.put(key, glyph);
        }
        return glyph;
    }

    @Nonnull
    private GlyphInfo rasterizeEmoji(@Nonnull EmojiData data, int id, int size, int offsetX, int offsetY)
            throws Exception {
        BufferedImage image;
        try (InputStream stream = data.openImage(id)) {
            if (stream == null) {
                return GlyphInfo.EMPTY;
            }
            image = ImageIO.read(stream);
        }
        if (image == null || size <= 0 || size > ATLAS_SIZE / 4) {
            return GlyphInfo.EMPTY;
        }
        // downscale by halves for quality, then to the exact size
        int w = image.getWidth();
        while (w / 2 >= size) {
            w /= 2;
            image = scale(image, w);
        }
        if (w != size) {
            image = scale(image, size);
        }
        // Align cell dimensions to a multiple of 4 so mip levels 0, 1, 2 align to exact texels
        final int width = (size + EMOJI_PADDING * 2 + 3) & ~3;
        final int height = width;
        int[] level0 = new int[width * height];
        int[] row = new int[size];
        for (int y = 0; y < size; y++) {
            image.getRGB(0, y, size, 1, row, 0, size);
            System.arraycopy(row, 0, level0, (y + EMOJI_PADDING) * width + EMOJI_PADDING, size);
        }

        Atlas atlas = allocate(mColorAtlases, width, height, true, true, true, EMOJI_PADDING);
        int x = atlas.cursorX;
        int y = atlas.cursorY;
        atlas.cursorX += width + EMOJI_PADDING;
        atlas.rowHeight = Math.max(atlas.rowHeight, height);

        GlStateManager.bindTexture(atlas.texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);

        uploadRgbaMip(0, x, y, width, height, level0);
        int[] level1 = downsample2x2(level0, width, height);
        int w1 = width >> 1;
        int h1 = height >> 1;
        uploadRgbaMip(1, x >> 1, y >> 1, w1, h1, level1);
        int[] level2 = downsample2x2(level1, w1, h1);
        uploadRgbaMip(2, x >> 2, y >> 2, w1 >> 1, h1 >> 1, level2);

        final float inv = 1.0f / ATLAS_SIZE;
        // Expose tight (size + 2px) bounds inside the padded mip cell so quad geometry matches previous metrics
        final int tightPad = PADDING;
        final int drawX = x + EMOJI_PADDING - tightPad;
        final int drawY = y + EMOJI_PADDING - tightPad;
        final int drawSize = size + tightPad * 2;
        return new GlyphInfo(atlas.texture,
                offsetX - tightPad, offsetY - tightPad, drawSize, drawSize,
                drawX * inv, drawY * inv, (drawX + drawSize) * inv, (drawY + drawSize) * inv);
    }

    private static void uploadRgbaMip(int level, int x, int y, int width, int height, int[] argb) {
        ByteBuffer buffer = GLAllocation.createDirectByteBuffer(width * height * 4);
        for (int pixel : argb) {
            buffer.put((byte) (pixel >> 16))
                    .put((byte) (pixel >> 8))
                    .put((byte) pixel)
                    .put((byte) (pixel >>> 24));
        }
        buffer.flip();
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, x, y, width, height,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
    }

    /**
     * Alpha-weighted 2x2 box filter to prevent dark fringes around transparent emoji edges.
     */
    @Nonnull
    private static int[] downsample2x2(int[] src, int srcW, int srcH) {
        int dstW = srcW >> 1;
        int dstH = srcH >> 1;
        int[] dst = new int[dstW * dstH];
        for (int y = 0; y < dstH; y++) {
            int sy = y << 1;
            int row0 = sy * srcW;
            int row1 = (sy + 1) * srcW;
            int dstRow = y * dstW;
            for (int x = 0; x < dstW; x++) {
                int sx = x << 1;
                int p0 = src[row0 + sx];
                int p1 = src[row0 + sx + 1];
                int p2 = src[row1 + sx];
                int p3 = src[row1 + sx + 1];
                int a0 = p0 >>> 24;
                int a1 = p1 >>> 24;
                int a2 = p2 >>> 24;
                int a3 = p3 >>> 24;
                int aSum = a0 + a1 + a2 + a3;
                if (aSum == 0) {
                    dst[dstRow + x] = 0;
                } else {
                    int r = (((p0 >> 16) & 0xFF) * a0 + ((p1 >> 16) & 0xFF) * a1
                            + ((p2 >> 16) & 0xFF) * a2 + ((p3 >> 16) & 0xFF) * a3 + (aSum >> 1)) / aSum;
                    int g = (((p0 >> 8) & 0xFF) * a0 + ((p1 >> 8) & 0xFF) * a1
                            + ((p2 >> 8) & 0xFF) * a2 + ((p3 >> 8) & 0xFF) * a3 + (aSum >> 1)) / aSum;
                    int b = ((p0 & 0xFF) * a0 + (p1 & 0xFF) * a1
                            + (p2 & 0xFF) * a2 + (p3 & 0xFF) * a3 + (aSum >> 1)) / aSum;
                    int a = (aSum + 2) >> 2;
                    dst[dstRow + x] = (a << 24) | (r << 16) | (g << 8) | b;
                }
            }
        }
        return dst;
    }

    @Nonnull
    private static BufferedImage scale(@Nonnull BufferedImage src, int size) {
        // premultiplied, so transparent pixels don't darken the edges when filtering
        BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        return dst;
    }

    private static int createTexture(boolean color, boolean linear, boolean mipmap) {
        int texture = GlStateManager.generateTexture();
        GlStateManager.bindTexture(texture);
        int minFilter = mipmap ? GL11.GL_LINEAR_MIPMAP_LINEAR : (linear ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        int magFilter = linear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, minFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, magFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        int maxLevel = mipmap ? EMOJI_MAX_MIP_LEVEL : 0;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, maxLevel);
        // initialize to transparent (white RGB for monochrome glyph atlas to avoid dark linear-filter fringes)
        ByteBuffer init = GLAllocation.createDirectByteBuffer(ATLAS_SIZE * ATLAS_SIZE * 4);
        if (!color) {
            for (int i = 0; i < ATLAS_SIZE * ATLAS_SIZE; i++) {
                init.put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF).put((byte) 0);
            }
            init.flip();
        }
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        for (int level = 0; level <= maxLevel; level++) {
            int dim = ATLAS_SIZE >> level;
            init.position(0);
            init.limit(dim * dim * 4);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, dim, dim, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, init);
        }
        return texture;
    }

    public int getAtlasCount() {
        return mAtlases.size() + mColorAtlases.size() + mBitmapAtlases.size();
    }

    /**
     * Deletes all textures, glyphs, and CPU rasterization scratch buffers.
     */
    public void clear() {
        for (Atlas atlas : mAtlases) {
            GlStateManager.deleteTexture(atlas.texture);
        }
        for (Atlas atlas : mColorAtlases) {
            GlStateManager.deleteTexture(atlas.texture);
        }
        for (Atlas atlas : mBitmapAtlases) {
            GlStateManager.deleteTexture(atlas.texture);
        }
        mAtlases.clear();
        mColorAtlases.clear();
        mBitmapAtlases.clear();
        mGlyphs.clear();
        mEmojis.clear();
        mBitmaps.clear();
        if (mGraphics != null) {
            mGraphics.dispose();
            mGraphics = null;
        }
        mImage = null;
        mUploadBuffer = null;
    }
}
