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

package icyllis.modernui.mc.lwjgl3ify.ui;

import icyllis.modernui.graphics.text.Emoji;
import icyllis.modernui.graphics.text.EmojiFont;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.text.FontCollection;
import icyllis.modernui.mc.text.TextLayoutEngine;
import icyllis.modernui.text.Typeface;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The default typeface of framework views: the color emoji font, then the font families of
 * the text engine config (first font family and fallbacks). Fonts registered for the text engine
 * (registration list, resource packs, {@code config/ModernUI/fonts}) are registered here too.
 */
public final class FrameworkFonts {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Modern UI Font Loader");
        t.setDaemon(true);
        return t;
    });

    private static volatile Typeface sTypeface;
    private static volatile FontFamily sFirstFontFamily;
    private static volatile List<String> sFamilyNames = List.of();
    // lazily created, on the loader thread
    private static EmojiFont sEmojiFont;
    private static boolean sEmojiFontLoaded;
    private static volatile boolean sBundledFontsRegistered;
    private static final Set<String> sRegisteredFiles = ConcurrentHashMap.newKeySet();

    private FrameworkFonts() {
    }

    /**
     * @return the loaded typeface, or the default one if not loaded yet
     */
    @Nonnull
    public static Typeface getTypeface() {
        Typeface typeface = sTypeface;
        return typeface != null ? typeface : Typeface.SANS_SERIF;
    }

    /**
     * @return the first resolved non-emoji font family, or null if none
     */
    @Nullable
    public static FontFamily getFirstFontFamily() {
        return sFirstFontFamily;
    }

    /**
     * @return the names of font families in the typeface, for logging
     */
    @Nonnull
    public static List<String> getFamilyNames() {
        return sFamilyNames;
    }

    /**
     * Loads the typeface from the current config in background, call on the main thread.
     */
    @Nonnull
    public static CompletableFuture<Typeface> reload() {
        final ModernUIConfig.Text x = ModernUIConfig.TEXT;
        final String first = x.firstFontFamily;
        final String[] fallbacks = x.fallbackFontFamilyList.clone();
        final String[] registrations = x.fontRegistrationList.clone();
        final boolean colorEmoji = x.colorEmoji;
        final List<File> sources = TextLayoutEngine.getFontSources(registrations);
        return CompletableFuture.supplyAsync(() -> load(first, fallbacks, sources, colorEmoji), EXECUTOR)
                .whenComplete((typeface, e) -> {
                    if (e != null) {
                        ModernUI.LOGGER.error(UIManager.MARKER, "Failed to load framework fonts", e);
                    }
                });
    }

    @Nonnull
    private static Typeface load(String first, String[] fallbacks, List<File> sources, boolean colorEmoji) {
        long start = System.nanoTime();
        registerBundledFonts();
        for (File file : FontCollection.listFontFiles(sources)) {
            register(file);
        }
        Set<FontFamily> families = new LinkedHashSet<>();
        if (colorEmoji) {
            EmojiFont emojiFont = getEmojiFont();
            if (emojiFont != null) {
                families.add(new FontFamily(emojiFont));
            }
        }
        FontFamily firstResolved = null;
        Set<String> names = new LinkedHashSet<>();
        names.add(first);
        names.addAll(Arrays.asList(fallbacks));
        for (String name : names) {
            FontFamily family = findFamily(name);
            if (family != null) {
                if (firstResolved == null) {
                    firstResolved = family;
                }
                families.add(family);
            }
        }
        Typeface typeface = Typeface.createTypeface(families.toArray(new FontFamily[0]));
        List<String> familyNames = new ArrayList<>();
        for (FontFamily family : families) {
            familyNames.add(family.getFamilyName());
        }
        sFirstFontFamily = firstResolved;
        sFamilyNames = List.copyOf(familyNames);
        sTypeface = typeface;
        ModernUI.LOGGER.info(UIManager.MARKER, "Loaded framework typeface in {}ms: {}",
                (System.nanoTime() - start) / 1000000, familyNames);
        return typeface;
    }

    private static void registerBundledFonts() {
        if (sBundledFontsRegistered) {
            return;
        }
        sBundledFontsRegistered = true;
        for (String resource : FontCollection.BUNDLED_FONT_RESOURCES) {
            try (InputStream stream = FrameworkFonts.class.getResourceAsStream(resource)) {
                if (stream == null) {
                    continue;
                }
                for (FontFamily family : FontFamily.createFamilies(stream, /*register*/ true)) {
                    ModernUI.LOGGER.info(UIManager.MARKER, "Registered bundled framework font family \"{}\" from {}",
                            family.getFamilyName(), resource);
                }
            } catch (Exception e) {
                ModernUI.LOGGER.warn(UIManager.MARKER, "Failed to register bundled framework font {}", resource, e);
            }
        }
    }

    private static void register(File file) {
        String path;
        try {
            path = file.getCanonicalPath();
        } catch (Exception e) {
            path = file.getAbsolutePath();
        }
        if (!sRegisteredFiles.add(path)) {
            return;
        }
        try {
            for (FontFamily family : FontFamily.createFamilies(file, /*register*/ true)) {
                ModernUI.LOGGER.info(UIManager.MARKER, "Registered framework font family \"{}\" from {}",
                        family.getFamilyName(), path);
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(UIManager.MARKER, "Failed to register font file {}", path, e);
        }
    }

    /**
     * Finds a font family by a font file path, a family name or an alias (case-insensitive).
     */
    @Nullable
    private static FontFamily findFamily(@Nullable String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        value = value.trim();
        File file = new File(value.replace('\\', '/'));
        if (file.isFile()) {
            try {
                return FontFamily.createFamily(file, /*register*/ false);
            } catch (Exception ignored) {
            }
        }
        FontFamily family = FontFamily.getSystemFontWithAlias(value);
        if (family != null) {
            return family;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        for (var entry : FontFamily.getSystemFontAliases().entrySet()) {
            if (entry.getKey().toLowerCase(Locale.ROOT).equals(lower)) {
                return FontFamily.getSystemFontMap().get(entry.getValue());
            }
        }
        for (FontFamily f : FontFamily.getSystemFontMap().values()) {
            if (f.getFamilyName().toLowerCase(Locale.ROOT).equals(lower)) {
                return f;
            }
        }
        return null;
    }

    /**
     * Creates the emoji font from the bundled emoji images. The keys of sequences require
     * VS16 for emoji that are not presented as emoji by default (e.g. U+2764 heavy black heart),
     * the same as the text engine.
     */
    @Nullable
    private static EmojiFont getEmojiFont() {
        if (sEmojiFontLoaded) {
            return sEmojiFont;
        }
        sEmojiFontLoaded = true;
        var map = new Object2IntOpenHashMap<CharSequence>();
        var files = new ArrayList<String>();
        var coverage = new IntOpenHashSet();
        try (InputStream stream = FrameworkFonts.class.getResourceAsStream("/assets/modernui/emoji/index.txt")) {
            if (stream == null) {
                ModernUI.LOGGER.warn(UIManager.MARKER, "No emoji images");
                return null;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            String line;
            LINES:
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] codes = line.split("_");
                int[] cps = new int[codes.length * 2];
                int n = 0;
                for (int i = 0; i < codes.length; i++) {
                    int c;
                    try {
                        c = Integer.parseInt(codes[i], 16);
                    } catch (NumberFormatException e) {
                        continue LINES;
                    }
                    if (!Character.isValidCodePoint(c)) {
                        continue LINES;
                    }
                    boolean emoji = Emoji.isEmoji(c);
                    if (i == 0 && !emoji) {
                        continue LINES;
                    }
                    cps[n++] = c;
                    // require VS16 for color emoji, otherwise it is text
                    if (emoji && !Emoji.isEmojiPresentation(c)) {
                        cps[n++] = Emoji.VARIATION_SELECTOR_16;
                    }
                }
                String sequence = new String(cps, 0, n);
                if (!map.containsKey(sequence)) {
                    // 1-based glyph ID
                    map.put(sequence, map.size() + 1);
                    files.add(line);
                    for (int i = 0; i < n; i++) {
                        coverage.add(cps[i]);
                    }
                }
            }
        } catch (Exception e) {
            ModernUI.LOGGER.error(UIManager.MARKER, "Failed to load emoji index", e);
            return null;
        }
        sEmojiFont = new EmojiFont("Google Noto Color Emoji", coverage,
                EmojiTypeface.SIZE, EmojiTypeface.ASCENT, EmojiTypeface.SPACING, EmojiTypeface.BASE,
                map, files);
        ModernUI.LOGGER.info(UIManager.MARKER, "Created framework emoji font with {} sequences", map.size());
        return sEmojiFont;
    }
}
