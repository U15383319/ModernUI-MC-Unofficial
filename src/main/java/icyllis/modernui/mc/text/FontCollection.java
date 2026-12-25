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

import javax.annotation.Nonnull;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * An ordered list of fonts, the first font that can display a code point is used.
 */
public final class FontCollection {

    public static final String[] BUNDLED_FONT_RESOURCES = {
            "/assets/modernui/font/inter-frozen-medium.otf",
            "/assets/modernui/font/inter-frozen-medium-italic.otf",
            "/assets/modernui/font/source-han-sans-cn-medium.otf",
            "/assets/modernui/font/jetbrains-mono-medium.ttf",
            "/assets/modernui/font/muii18ncompat/muii18ncompat.ttf"
    };

    private static final class RegisteredFamily {
        final String displayName;
        final Font[] styles = new Font[4];
        final float[] sizeScales = {1.0f, 1.0f, 1.0f, 1.0f};

        RegisteredFamily(String displayName) {
            this.displayName = displayName;
        }
    }

    private static Set<String> sAvailableFamilies;
    private static boolean sBundledFontsRegistered;
    private static final Map<String, RegisteredFamily> sRegisteredFamilies = new HashMap<>();
    private static final Set<String> sRegisteredFiles = new HashSet<>();

    private final Font[][] mFontStyles;
    private final float[][] mSizeScales;
    private final String[] mNames;
    private final HashMap<Integer, Integer> mFontIndexCache = new HashMap<>();
    private final HashMap<Long, Font> mDerivedFonts = new HashMap<>();

    private FontCollection(Font[][] fontStyles, float[][] sizeScales, String[] names) {
        mFontStyles = fontStyles;
        mSizeScales = sizeScales;
        mNames = names;
    }

    @Nonnull
    private static synchronized Set<String> getAvailableFamilies() {
        if (sAvailableFamilies == null) {
            Set<String> set = new HashSet<>();
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            for (String s : ge.getAvailableFontFamilyNames(Locale.ENGLISH)) {
                set.add(s.toLowerCase(Locale.ROOT));
            }
            for (String s : ge.getAvailableFontFamilyNames()) {
                set.add(s.toLowerCase(Locale.ROOT));
            }
            sAvailableFamilies = set;
        }
        return sAvailableFamilies;
    }

    public static synchronized void registerBundledFonts() {
        if (sBundledFontsRegistered) {
            return;
        }
        sBundledFontsRegistered = true;
        for (String resource : BUNDLED_FONT_RESOURCES) {
            try (InputStream stream = FontCollection.class.getResourceAsStream(resource)) {
                if (stream == null) {
                    continue;
                }
                byte[] bytes = readAllBytes(stream);
                registerFontBytes(bytes, resource);
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to register bundled font {}", resource, e);
            }
        }
    }

    private static void registerFontBytes(@Nonnull byte[] bytes, @Nonnull String sourceLabel) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        ge.registerFont(font);

        float sizeScale = computeT2kCffScaleCompensation(font, bytes);
        int styleSlot = detectStyleSlot(font);

        String rootFamily = font.getFamily(Locale.ROOT);
        String localeFamily = font.getFamily();
        String rootKey = rootFamily.toLowerCase(Locale.ROOT);
        String localeKey = localeFamily.toLowerCase(Locale.ROOT);

        Set<String> available = getAvailableFamilies();
        available.add(rootKey);
        available.add(localeKey);

        RegisteredFamily entry = sRegisteredFamilies.get(rootKey);
        if (entry == null) {
            entry = sRegisteredFamilies.get(localeKey);
        }
        if (entry == null) {
            entry = new RegisteredFamily(rootFamily);
        }
        if (entry.styles[styleSlot] == null) {
            entry.styles[styleSlot] = font;
            entry.sizeScales[styleSlot] = sizeScale;
        }
        sRegisteredFamilies.put(rootKey, entry);
        sRegisteredFamilies.put(localeKey, entry);

        if (sizeScale != 1.0f) {
            ModernUI.LOGGER.info(ModernUI.MARKER,
                    "Registered font family \"{}\" (style={}, scaleFix={}) from {}",
                    rootFamily, styleSlot, sizeScale, sourceLabel);
        } else {
            ModernUI.LOGGER.info(ModernUI.MARKER,
                    "Registered font family \"{}\" from {}", rootFamily, sourceLabel);
        }
    }

    private static int detectStyleSlot(@Nonnull Font font) {
        int style = font.getStyle() & (Font.BOLD | Font.ITALIC);
        String name = font.getFontName(Locale.ROOT).toLowerCase(Locale.ROOT);
        if (name.contains("italic") || name.contains("oblique")) {
            style |= Font.ITALIC;
        }
        if (name.contains("bold") && !name.contains("semibold") && !name.contains("demibold")) {
            style |= Font.BOLD;
        }
        return style;
    }

    private static float computeT2kCffScaleCompensation(@Nonnull Font font, @Nonnull byte[] sfntBytes) {
        int cffUpm = parseCffUnitsPerEm(sfntBytes);
        if (cffUpm <= 0 || cffUpm == 1000) {
            return 1.0f;
        }
        char probe = font.canDisplay('H') ? 'H' : (font.canDisplay('0') ? '0' : 0);
        if (probe == 0) {
            return 1.0f;
        }
        FontRenderContext frc = new FontRenderContext(null, true, false);
        Font testFont = font.deriveFont(Font.PLAIN, 32.0f);
        GlyphVector gv = testFont.createGlyphVector(frc, new char[]{probe});
        Rectangle bounds = gv.getPixelBounds(frc, 0, 0);
        if (bounds.height > 35) {
            return 1000.0f / cffUpm;
        }
        return 1.0f;
    }

    private static int parseCffUnitsPerEm(@Nonnull byte[] data) {
        if (data.length < 12) {
            return -1;
        }
        int numTables = ((data[4] & 0xFF) << 8) | (data[5] & 0xFF);
        if (data.length < 12 + numTables * 16) {
            return -1;
        }
        boolean hasCff = false;
        int headOffset = -1;
        for (int i = 0; i < numTables; i++) {
            int off = 12 + i * 16;
            if (data[off] == 'C' && data[off + 1] == 'F' && data[off + 2] == 'F' && data[off + 3] == ' ') {
                hasCff = true;
            } else if (data[off] == 'h' && data[off + 1] == 'e' && data[off + 2] == 'a' && data[off + 3] == 'd') {
                headOffset = ((data[off + 8] & 0xFF) << 24)
                        | ((data[off + 9] & 0xFF) << 16)
                        | ((data[off + 10] & 0xFF) << 8)
                        | (data[off + 11] & 0xFF);
            }
        }
        if (!hasCff || headOffset < 0 || headOffset + 20 > data.length) {
            return -1;
        }
        return ((data[headOffset + 18] & 0xFF) << 8) | (data[headOffset + 19] & 0xFF);
    }

    @Nonnull
    private static byte[] readAllBytes(@Nonnull InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(4096, in.available()));
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static boolean isFontFile(@Nonnull File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return file.isFile() && (name.endsWith(".ttf") || name.endsWith(".otf") || name.endsWith(".ttc"));
    }

    @Nonnull
    public static List<File> listFontFiles(@Nonnull List<File> sources) {
        List<File> files = new ArrayList<>();
        for (File source : sources) {
            if (source.isDirectory()) {
                File[] children = source.listFiles();
                if (children != null) {
                    for (File child : children) {
                        if (isFontFile(child)) {
                            files.add(child);
                        }
                    }
                }
            } else if (isFontFile(source)) {
                files.add(source);
            }
        }
        return files;
    }

    public static synchronized void registerFonts(@Nonnull List<File> sources) {
        registerBundledFonts();
        List<File> files = listFontFiles(sources);
        if (files.isEmpty()) {
            return;
        }
        for (File file : files) {
            String path;
            try {
                path = file.getCanonicalPath();
            } catch (Exception e) {
                path = file.getAbsolutePath();
            }
            if (!sRegisteredFiles.add(path)) {
                continue;
            }
            try (FileInputStream in = new FileInputStream(file)) {
                registerFontBytes(readAllBytes(in), path);
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to register font file {}", path, e);
            }
        }
    }

    @Nonnull
    public static synchronized FontCollection create(@Nonnull List<String> families) {
        registerBundledFonts();
        List<Font[]> fontStyles = new ArrayList<>();
        List<float[]> sizeScales = new ArrayList<>();
        List<String> names = new ArrayList<>();
        Set<String> available = getAvailableFamilies();
        Set<String> added = new HashSet<>();

        for (String name : families) {
            if (name == null) {
                continue;
            }
            name = name.trim();
            if (name.isEmpty()) {
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (!added.add(lower)) {
                continue;
            }
            if (lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".ttc")) {
                File file = new File(name);
                if (file.isFile()) {
                    try (FileInputStream in = new FileInputStream(file)) {
                        byte[] bytes = readAllBytes(in);
                        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
                        float scale = computeT2kCffScaleCompensation(font, bytes);
                        Font[] slots = new Font[4];
                        float[] scales = {scale, scale, scale, scale};
                        slots[0] = font.deriveFont(Font.PLAIN, 1f);
                        fontStyles.add(slots);
                        sizeScales.add(scales);
                        names.add(font.getFamily(Locale.ROOT));
                    } catch (Exception e) {
                        ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to load font file {}", name, e);
                    }
                }
            } else if (sRegisteredFamilies.containsKey(lower)) {
                RegisteredFamily rf = sRegisteredFamilies.get(lower);
                Font[] slots = new Font[4];
                float[] scales = {1.0f, 1.0f, 1.0f, 1.0f};
                for (int s = 0; s < 4; s++) {
                    if (rf.styles[s] != null) {
                        slots[s] = rf.styles[s].deriveFont(1f);
                        scales[s] = rf.sizeScales[s];
                    }
                }
                if (slots[0] == null) {
                    for (int s = 1; s < 4; s++) {
                        if (slots[s] != null) {
                            slots[0] = slots[s];
                            scales[0] = scales[s];
                            break;
                        }
                    }
                }
                if (slots[0] != null) {
                    fontStyles.add(slots);
                    sizeScales.add(scales);
                    names.add(rf.displayName);
                }
            } else if (available.contains(lower)) {
                Font base = new Font(name, Font.PLAIN, 1);
                Font[] slots = new Font[4];
                slots[0] = base.deriveFont(Font.PLAIN, 1f);
                fontStyles.add(slots);
                sizeScales.add(new float[]{1.0f, 1.0f, 1.0f, 1.0f});
                names.add(base.getFamily(Locale.ROOT));
            }
        }
        Font[] sansSlots = new Font[4];
        sansSlots[0] = new Font(Font.SANS_SERIF, Font.PLAIN, 1);
        fontStyles.add(sansSlots);
        sizeScales.add(new float[]{1.0f, 1.0f, 1.0f, 1.0f});
        names.add(Font.SANS_SERIF);

        ModernUI.LOGGER.info(ModernUI.MARKER, "Text engine font collection: {}", names);
        return new FontCollection(
                fontStyles.toArray(new Font[0][]),
                sizeScales.toArray(new float[0][]),
                names.toArray(new String[0]));
    }

    public int getFontCount() {
        return mFontStyles.length;
    }

    @Nonnull
    public String getFontName(int index) {
        return mNames[index];
    }

    public int getFontIndex(int codePoint) {
        Integer cached = mFontIndexCache.get(codePoint);
        if (cached != null) {
            return cached;
        }
        int index = mFontStyles.length - 1;
        for (int i = 0; i < mFontStyles.length - 1; i++) {
            if (mFontStyles[i][0].canDisplay(codePoint)) {
                index = i;
                break;
            }
        }
        mFontIndexCache.put(codePoint, index);
        return index;
    }

    @Nonnull
    public Font getFont(int index, int style, float size) {
        int s = style & (Font.BOLD | Font.ITALIC);
        long key = ((long) index << 40) | ((long) s << 32) | (Float.floatToIntBits(size) & 0xFFFFFFFFL);
        Font font = mDerivedFonts.get(key);
        if (font == null) {
            Font[] slots = mFontStyles[index];
            float[] scales = mSizeScales[index];
            if (slots[s] != null) {
                font = slots[s].deriveFont(size * scales[s]);
            } else if (s == (Font.BOLD | Font.ITALIC) && slots[Font.ITALIC] != null) {
                font = slots[Font.ITALIC].deriveFont(Font.BOLD, size * scales[Font.ITALIC]);
            } else if (s == (Font.BOLD | Font.ITALIC) && slots[Font.BOLD] != null) {
                font = slots[Font.BOLD].deriveFont(Font.ITALIC, size * scales[Font.BOLD]);
            } else {
                font = slots[0].deriveFont(s, size * scales[0]);
            }
            mDerivedFonts.put(key, font);
        }
        return font;
    }
}
