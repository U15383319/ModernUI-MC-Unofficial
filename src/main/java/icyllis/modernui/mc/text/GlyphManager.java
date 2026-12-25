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
import net.minecraft.client.renderer.GLAllocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.annotation.Nonnull;
import javax.imageio.ImageIO;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Rasterizes glyphs with Java AWT and packs them into RGBA8 OpenGL texture atlases.
 * All methods must be called on the render thread.
 */
public final class GlyphManager {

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
    private static final int PADDING = 1;

    private static final class Atlas {

        final int texture;
        int cursorX = PADDING;
        int cursorY = PADDING;
        int rowHeight;

        Atlas(int texture) {
            this.texture = texture;
        }
    }

    private final List<Atlas> mAtlases = new ArrayList<>();
    private final List<Atlas> mColorAtlases = new ArrayList<>();
    private final List<Atlas> mBitmapAtlases = new ArrayList<>();
    private final HashMap<Long, GlyphInfo> mEmojis = new HashMap<>();
    private final HashMap<Long, GlyphInfo> mBitmaps = new HashMap<>();
    private final HashMap<Float, HashMap<Long, GlyphInfo>> mGlyphs = new HashMap<>();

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

    @Nonnull
    public GlyphInfo lookupGlyph(@Nonnull Font font, int fontIndex, int style, int glyphCode) {
        long key = key(fontIndex, style, glyphCode);
        HashMap<Long, GlyphInfo> glyphs = mGlyphs.computeIfAbsent(font.getSize2D(),
                k -> new HashMap<Long, GlyphInfo>());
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
            return GlyphInfo.EMPTY;
        }
        ensureImage(width, height);

        Graphics2D g = mGraphics;
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, width, height);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(Color.WHITE);
        g.drawGlyphVector(vector, PADDING - bounds.x, PADDING - bounds.y);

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

        Atlas atlas = allocate(mAtlases, width, height, false, true);
        int x = atlas.cursorX;
        int y = atlas.cursorY;
        atlas.cursorX += width + PADDING;
        atlas.rowHeight = Math.max(atlas.rowHeight, height);

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.texture);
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
    private static Atlas allocate(List<Atlas> atlases, int width, int height, boolean color, boolean linear) {
        Atlas atlas = atlases.isEmpty() ? null : atlases.get(atlases.size() - 1);
        if (atlas != null) {
            if (atlas.cursorX + width + PADDING > ATLAS_SIZE) {
                atlas.cursorX = PADDING;
                atlas.cursorY += atlas.rowHeight + PADDING;
                atlas.rowHeight = 0;
            }
            if (atlas.cursorY + height + PADDING <= ATLAS_SIZE) {
                return atlas;
            }
        }
        atlas = new Atlas(createTexture(color, linear));
        atlases.add(atlas);
        ModernUI.LOGGER.debug(ModernUI.MARKER, "Created {} atlas #{}", color ? "color" : "glyph", atlases.size());
        return atlas;
    }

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

                    Atlas atlas = allocate(mBitmapAtlases, data.width, data.height, true, false);
                    int x = atlas.cursorX;
                    int y = atlas.cursorY;
                    atlas.cursorX += data.width + PADDING;
                    atlas.rowHeight = Math.max(atlas.rowHeight, data.height);

                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.texture);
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
        int w = image.getWidth();
        while (w / 2 >= size) {
            w /= 2;
            image = scale(image, w);
        }
        if (w != size) {
            image = scale(image, size);
        }
        final int width = size + PADDING * 2;
        final int height = size + PADDING * 2;
        ByteBuffer buffer = GLAllocation.createDirectByteBuffer(width * height * 4);
        int[] row = new int[size];
        for (int y = 0; y < height; y++) {
            boolean inside = y >= PADDING && y < PADDING + size;
            if (inside) {
                image.getRGB(0, y - PADDING, size, 1, row, 0, size);
            }
            for (int x = 0; x < width; x++) {
                int argb = 0;
                if (inside && x >= PADDING && x < PADDING + size) {
                    argb = row[x - PADDING];
                }
                buffer.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
            }
        }
        buffer.flip();

        Atlas atlas = allocate(mColorAtlases, width, height, true, true);
        int x = atlas.cursorX;
        int y = atlas.cursorY;
        atlas.cursorX += width + PADDING;
        atlas.rowHeight = Math.max(atlas.rowHeight, height);

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, atlas.texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, width, height,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);

        final float inv = 1.0f / ATLAS_SIZE;
        return new GlyphInfo(atlas.texture,
                offsetX - PADDING, offsetY - PADDING, width, height,
                x * inv, y * inv, (x + width) * inv, (y + height) * inv);
    }

    @Nonnull
    private static BufferedImage scale(@Nonnull BufferedImage src, int size) {
        BufferedImage dst = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, size, size, null);
        g.dispose();
        return dst;
    }

    private static int createTexture(boolean color, boolean linear) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        int filter = linear ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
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
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, ATLAS_SIZE, ATLAS_SIZE, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, init);
        return texture;
    }

    public int getAtlasCount() {
        return mAtlases.size() + mColorAtlases.size() + mBitmapAtlases.size();
    }

    public void clear() {
        for (Atlas atlas : mAtlases) {
            GL11.glDeleteTextures(atlas.texture);
        }
        for (Atlas atlas : mColorAtlases) {
            GL11.glDeleteTextures(atlas.texture);
        }
        for (Atlas atlas : mBitmapAtlases) {
            GL11.glDeleteTextures(atlas.texture);
        }
        mAtlases.clear();
        mColorAtlases.clear();
        mBitmapAtlases.clear();
        mGlyphs.clear();
        mEmojis.clear();
        mBitmaps.clear();
    }
}
