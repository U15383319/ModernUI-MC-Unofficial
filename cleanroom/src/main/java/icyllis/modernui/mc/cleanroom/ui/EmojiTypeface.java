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

package icyllis.modernui.mc.cleanroom.ui;

import icyllis.arc3d.sketch.Glyph;
import icyllis.arc3d.sketch.Mask;
import icyllis.arc3d.sketch.PathBuilder;
import icyllis.arc3d.sketch.ScalerContext;
import icyllis.arc3d.sketch.StrikeDesc;
import icyllis.arc3d.sketch.Typeface;
import icyllis.modernui.graphics.text.EmojiFont;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.UIManager;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * An Arc3D typeface of color emoji images, for {@link EmojiFont} of the framework. The framework
 * lays out emoji with glyph IDs that index the image files; this typeface rasterizes the images
 * (Google Noto Color Emoji, bundled for the text engine) as ARGB glyphs at the requested size.
 */
public final class EmojiTypeface extends Typeface {

    // see FrameworkFonts, the metrics of the emoji font, in units of the base
    static final int SIZE = 72;
    static final int ASCENT = 56;
    static final int SPACING = 4;
    static final int BASE = 64;

    private static final String PATH = "/assets/modernui/emoji/";

    private final EmojiFont mFont;

    public EmojiTypeface(@Nonnull EmojiFont font) {
        mFont = font;
    }

    @Override
    protected ScalerContext onCreateScalerContext(StrikeDesc desc) {
        return new Context(this, desc);
    }

    @Override
    protected void onFilterStrikeDesc(StrikeDesc.Lookup desc) {
        // images are not positioned at subpixels
        desc.setFlags(desc.getFlags() & ~StrikeDesc.kSubpixelPositioning_Flag);
    }

    @Nullable
    private BufferedImage loadImage(int glyphId) {
        final String name;
        try {
            name = mFont.getFileName(glyphId);
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
        try (InputStream stream = EmojiTypeface.class.getResourceAsStream(PATH + name + ".png")) {
            return stream != null ? ImageIO.read(stream) : null;
        } catch (Exception e) {
            ModernUI.LOGGER.warn(UIManager.MARKER, "Failed to load emoji image {}", name, e);
            return null;
        }
    }

    private static final class Context extends ScalerContext {

        // the emoji size and ascent in device pixels
        private final float mSize;
        private final float mAscent;

        Context(EmojiTypeface typeface, StrikeDesc desc) {
            super(typeface, desc);
            float textSize = desc.getTextSize() * Math.abs(desc.getPostScaleY());
            mSize = textSize * SIZE / BASE;
            mAscent = textSize * ASCENT / BASE;
        }

        @Override
        protected GlyphMetrics generateMetrics(Glyph glyph) {
            GlyphMetrics metrics = new GlyphMetrics(Mask.kARGB32_Format);
            // color images have no outline
            metrics.mNeverRequestPath = true;
            metrics.mLeft = 0;
            metrics.mTop = -mAscent;
            metrics.mRight = mSize;
            metrics.mBottom = mSize - mAscent;
            return metrics;
        }

        @Override
        protected void generateImage(Glyph glyph, Object imageBase, long imageAddress) {
            final int width = glyph.getWidth();
            final int height = glyph.getHeight();
            final int[] dst = (int[]) imageBase;
            BufferedImage source = ((EmojiTypeface) getTypeface()).loadImage(glyph.getGlyphID());
            if (source == null) {
                java.util.Arrays.fill(dst, 0, width * height, 0);
                return;
            }
            // area averaging gives good quality when scaling down
            Image scaled = source.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING);
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = image.createGraphics();
            g.drawImage(scaled, 0, 0, null);
            g.dispose();
            int[] argb = image.getRGB(0, 0, width, height, null, 0, width);
            // getRGB returns non-premultiplied ARGB, the atlas wants premultiplied ARGB ints
            // (Arc3D samples the RGBA texture as BGRA, i.e. little-endian ARGB)
            for (int i = 0; i < argb.length; i++) {
                int c = argb[i];
                int a = c >>> 24;
                int r = (c >> 16) & 0xFF;
                int gr = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                if (a != 0xFF) {
                    r = (r * a + 127) / 255;
                    gr = (gr * a + 127) / 255;
                    b = (b * a + 127) / 255;
                }
                dst[i] = (a << 24) | (r << 16) | (gr << 8) | b;
            }
        }

        @Override
        protected boolean generatePath(@Nonnull Glyph glyph, @Nonnull PathBuilder dst) {
            return false;
        }
    }
}
