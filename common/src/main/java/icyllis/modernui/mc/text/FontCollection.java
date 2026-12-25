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
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import javax.annotation.Nonnull;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * An ordered list of fonts, the first font that can display a code point is used.
 * The last font is always the Java logical font "SansSerif", which is a composite
 * font that covers most scripts (including CJK) on all platforms.
 */
public final class FontCollection {

    /**
     * Classpath locations of OFL-1.1 fonts bundled in the mod JAR (matching upstream ModernUI-MC).
     */
    public static final String[] BUNDLED_FONT_RESOURCES = {
            "/assets/modernui/font/inter-frozen-medium.otf",
            "/assets/modernui/font/inter-frozen-medium-italic.otf",
            "/assets/modernui/font/source-han-sans-cn-medium.otf",
            "/assets/modernui/font/jetbrains-mono-medium.ttf",
            "/assets/modernui/font/muii18ncompat/muii18ncompat.ttf"
    };

    private static Set<String> sAvailableFamilies;
    private static boolean sBundledFontsRegistered;

    private final Font[] mFonts;
    private final String[] mNames;

    // code point -> font index
    private final Int2IntOpenHashMap mFontIndexCache = new Int2IntOpenHashMap();

    // (index, style, size) -> derived font
    private final Long2ObjectOpenHashMap<Font> mDerivedFonts = new Long2ObjectOpenHashMap<>();

    private FontCollection(Font[] fonts, String[] names) {
        mFonts = fonts;
        mNames = names;
        mFontIndexCache.defaultReturnValue(-1);
    }

    /**
     * Returns the lowercase names of installed font families, in English and in the default locale.
     */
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

    // canonical paths of font files that have been registered
    private static final Set<String> sRegisteredFiles = new HashSet<>();

    /**
     * Registers fonts bundled inside {@code assets/modernui/font/} to the local graphics environment.
     */
    public static synchronized void registerBundledFonts() {
        if (sBundledFontsRegistered) {
            return;
        }
        sBundledFontsRegistered = true;
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Set<String> available = getAvailableFamilies();
        for (String resource : BUNDLED_FONT_RESOURCES) {
            try (InputStream stream = FontCollection.class.getResourceAsStream(resource)) {
                if (stream == null) {
                    continue;
                }
                Font font = Font.createFont(Font.TRUETYPE_FONT, stream);
                ge.registerFont(font);
                String family = font.getFamily(Locale.ROOT);
                available.add(family.toLowerCase(Locale.ROOT));
                available.add(font.getFamily().toLowerCase(Locale.ROOT));
                ModernUI.LOGGER.info(ModernUI.MARKER, "Registered bundled font family \"{}\" from {}",
                        family, resource);
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to register bundled font {}", resource, e);
            }
        }
    }

    private static boolean isFontFile(@Nonnull File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return file.isFile() && (name.endsWith(".ttf") || name.endsWith(".otf") || name.endsWith(".ttc"));
    }

    /**
     * Registers font files to the local graphics environment, then their families can be
     * referenced by name. Directories are scanned (not recursively).
     */
    /**
     * Lists font files in the given files and folders (not recursive).
     */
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
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Set<String> available = getAvailableFamilies();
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
            try {
                Font font = Font.createFont(Font.TRUETYPE_FONT, file);
                ge.registerFont(font);
                String family = font.getFamily(Locale.ROOT);
                available.add(family.toLowerCase(Locale.ROOT));
                available.add(font.getFamily().toLowerCase(Locale.ROOT));
                ModernUI.LOGGER.info(ModernUI.MARKER, "Registered font family \"{}\" from {}", family, path);
            } catch (Exception e) {
                ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to register font file {}", path, e);
            }
        }
    }

    /**
     * Creates a font collection from family names or font file paths, missing fonts are skipped.
     */
    @Nonnull
    public static FontCollection create(@Nonnull List<String> families) {
        registerBundledFonts();
        List<Font> fonts = new ArrayList<>();
        List<String> names = new ArrayList<>();
        Set<String> available = getAvailableFamilies();
        Set<String> added = new HashSet<>();
        for (String name : families) {
            if (name == null) {
                continue;
            }
            name = name.trim();
            if (name.isEmpty() || !added.add(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Font font = null;
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".ttf") || lower.endsWith(".otf") || lower.endsWith(".ttc")) {
                File file = new File(name);
                if (file.isFile()) {
                    try {
                        font = Font.createFont(Font.TRUETYPE_FONT, file);
                    } catch (Exception e) {
                        ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to load font file {}", name, e);
                    }
                }
            } else if (available.contains(lower)) {
                font = new Font(name, Font.PLAIN, 1);
            }
            if (font != null) {
                fonts.add(font.deriveFont(Font.PLAIN, 1f));
                names.add(font.getFamily(Locale.ROOT));
            }
        }
        // the logical font always exists, it is a composite font with platform fallbacks
        fonts.add(new Font(Font.SANS_SERIF, Font.PLAIN, 1));
        names.add(Font.SANS_SERIF);
        ModernUI.LOGGER.info(ModernUI.MARKER, "Text engine font collection: {}", names);
        return new FontCollection(fonts.toArray(new Font[0]), names.toArray(new String[0]));
    }

    public int getFontCount() {
        return mFonts.length;
    }

    @Nonnull
    public String getFontName(int index) {
        return mNames[index];
    }

    /**
     * Returns the index of the first font that can display the given code point.
     */
    public int getFontIndex(int codePoint) {
        int index = mFontIndexCache.get(codePoint);
        if (index == -1) {
            index = mFonts.length - 1;
            for (int i = 0; i < mFonts.length - 1; i++) {
                if (mFonts[i].canDisplay(codePoint)) {
                    index = i;
                    break;
                }
            }
            mFontIndexCache.put(codePoint, index);
        }
        return index;
    }

    /**
     * Returns a derived font with the given AWT style and size.
     */
    @Nonnull
    public Font getFont(int index, int style, float size) {
        long key = ((long) index << 40) | ((long) style << 32) | (Float.floatToIntBits(size) & 0xFFFFFFFFL);
        Font font = mDerivedFonts.get(key);
        if (font == null) {
            font = mFonts[index].deriveFont(style, size);
            mDerivedFonts.put(key, font);
        }
        return font;
    }
}
