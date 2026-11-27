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

package icyllis.modernui.mc.client.ui;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.client.WindowModeHandler;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The options of the settings center, shared by the native screen ({@link CenterScreen}) and
 * the screen made of Modern UI framework views (Cleanroom). Getters and setters access
 * {@link ModernUIConfig} fields; call {@link ModernUIConfig#apply()} after setting.
 */
public final class SettingsSpec {

    /**
     * A tab of the settings center.
     */
    public static final class Tab {

        /**
         * The translation key of the name.
         */
        public final String key;
        public final List<Item> items = new ArrayList<>();

        Tab(String key) {
            this.key = key;
        }

        Tab add(Item item) {
            items.add(item);
            return this;
        }
    }

    /**
     * An entry of a tab. The translation key {@code key + ".tooltip"} is the description, if exists.
     */
    public abstract static class Item {

        public final String key;

        Item(String key) {
            this.key = key;
        }
    }

    public static final class Category extends Item {

        Category(String key) {
            super(key);
        }
    }

    public static final class BoolItem extends Item {

        public final BooleanSupplier getter;
        public final Consumer<Boolean> setter;

        BoolItem(String key, BooleanSupplier getter, Consumer<Boolean> setter) {
            super(key);
            this.getter = getter;
            this.setter = setter;
        }
    }

    public static final class IntItem extends Item {

        public final int min, max, step;
        public final Supplier<Integer> getter;
        public final Consumer<Integer> setter;

        IntItem(String key, int min, int max, int step, Supplier<Integer> getter, Consumer<Integer> setter) {
            super(key);
            this.min = min;
            this.max = max;
            this.step = step;
            this.getter = getter;
            this.setter = setter;
        }
    }

    public static final class DoubleItem extends Item {

        public final double min, max, step;
        public final int decimals;
        public final DoubleSupplier getter;
        public final DoubleConsumer setter;

        DoubleItem(String key, double min, double max, double step, int decimals,
                   DoubleSupplier getter, DoubleConsumer setter) {
            super(key);
            this.min = min;
            this.max = max;
            this.step = step;
            this.decimals = decimals;
            this.getter = getter;
            this.setter = setter;
        }
    }

    public static final class StringItem extends Item {

        public final Supplier<String> getter;
        public final Consumer<String> setter;

        StringItem(String key, Supplier<String> getter, Consumer<String> setter) {
            super(key);
            this.getter = getter;
            this.setter = setter;
        }
    }

    /**
     * A list of strings, edited as comma separated text.
     */
    public static final class StringListItem extends Item {

        /**
         * Whether the strings are colors (#RRGGBB or #AARRGGBB).
         */
        public final boolean colors;
        public final Supplier<String[]> getter;
        public final Consumer<String[]> setter;

        StringListItem(String key, boolean colors, Supplier<String[]> getter, Consumer<String[]> setter) {
            super(key);
            this.colors = colors;
            this.getter = getter;
            this.setter = setter;
        }
    }

    public static final class EnumItem<E extends Enum<E>> extends Item {

        public final E[] values;
        public final Supplier<E> getter;
        public final Consumer<E> setter;
        public final Function<E, String> namer;

        EnumItem(String key, E[] values, Supplier<E> getter, Consumer<E> setter, Function<E, String> namer) {
            super(key);
            this.values = values;
            this.getter = getter;
            this.setter = setter;
            this.namer = namer;
        }
    }

    /**
     * The local music player.
     */
    public static final class MusicItem extends Item {

        MusicItem() {
            super("modernui.center.tab.music");
        }
    }

    private SettingsSpec() {
    }

    /**
     * Creates the tabs. Call on the main thread, some values depend on the game state
     * (e.g. supported window modes).
     */
    @Nonnull
    public static List<Tab> create() {
        final ModernUIConfig.Screen s = ModernUIConfig.SCREEN;
        final ModernUIConfig.Tooltip t = ModernUIConfig.TOOLTIP;
        final ModernUIConfig.Text x = ModernUIConfig.TEXT;
        final ModernUIConfig.General g = ModernUIConfig.GENERAL;
        List<Tab> tabs = new ArrayList<>();

        tabs.add(new Tab("modernui.config.screen")
                .add(new Category("modernui.center.category.background"))
                .add(new IntItem("modernui.config.screen.animationDuration", 0, 800, 50,
                        () -> s.animationDuration, v -> s.animationDuration = v))
                .add(new StringListItem("modernui.config.screen.backgroundColor", true,
                        () -> s.backgroundColor, v -> s.backgroundColor = v))
                .add(new BoolItem("modernui.config.screen.blurEffect",
                        () -> s.blurEffect, v -> s.blurEffect = v))
                .add(new BoolItem("modernui.config.screen.blurWithBackground",
                        () -> s.blurWithBackground, v -> s.blurWithBackground = v))
                .add(new IntItem("modernui.config.screen.blurRadius", 2, 18, 1,
                        () -> s.blurRadius, v -> s.blurRadius = v))
                .add(new StringListItem("modernui.config.screen.blurBlacklist", false,
                        () -> s.blurBlacklist, v -> s.blurBlacklist = v))
                .add(new Category("modernui.center.category.window"))
                .add(new EnumItem<>("modernui.config.screen.windowMode", WindowModeHandler.getSupportedModes(),
                        () -> s.windowMode, v -> s.windowMode = v, WindowModeHandler.WindowMode::getDisplayName))
                .add(new IntItem("modernui.config.screen.framerateInactive", 0, 255, 5,
                        () -> s.framerateInactive, v -> s.framerateInactive = v))
                .add(new IntItem("modernui.config.screen.framerateMinimized", 0, 255, 5,
                        () -> s.framerateMinimized, v -> s.framerateMinimized = v))
                .add(new DoubleItem("modernui.config.screen.masterVolumeInactive", 0, 1, 0.05, 2,
                        () -> s.masterVolumeInactive, v -> s.masterVolumeInactive = v))
                .add(new DoubleItem("modernui.config.screen.masterVolumeMinimized", 0, 1, 0.05, 2,
                        () -> s.masterVolumeMinimized, v -> s.masterVolumeMinimized = v))
                .add(new BoolItem("modernui.config.screen.inventoryPause",
                        () -> s.inventoryPause, v -> s.inventoryPause = v)));

        tabs.add(new Tab("modernui.config.tooltip")
                .add(new Category("modernui.center.category.tooltipStyle"))
                .add(new BoolItem("modernui.config.tooltip.enable",
                        () -> t.enable, v -> t.enable = v))
                .add(new BoolItem("modernui.config.tooltip.roundedShape",
                        () -> t.roundedShape, v -> t.roundedShape = v))
                .add(new BoolItem("modernui.config.tooltip.centerTitle",
                        () -> t.centerTitle, v -> t.centerTitle = v))
                .add(new BoolItem("modernui.config.tooltip.titleBreak",
                        () -> t.titleBreak, v -> t.titleBreak = v))
                .add(new BoolItem("modernui.config.tooltip.exactPositioning",
                        () -> t.exactPositioning, v -> t.exactPositioning = v))
                .add(new IntItem("modernui.config.tooltip.arrowScrollFactor", 0, 180, 5,
                        () -> t.arrowScrollFactor, v -> t.arrowScrollFactor = v))
                .add(new Category("modernui.center.category.tooltipColors"))
                .add(new StringListItem("modernui.config.tooltip.colorFill", true,
                        () -> t.colorFill, v -> t.colorFill = v))
                .add(new StringListItem("modernui.config.tooltip.colorStroke", true,
                        () -> t.colorStroke, v -> t.colorStroke = v))
                .add(new BoolItem("modernui.config.tooltip.adaptiveColors",
                        () -> t.adaptiveColors, v -> t.adaptiveColors = v))
                .add(new IntItem("modernui.config.tooltip.borderCycleTime", 0, 5000, 100,
                        () -> t.borderCycleTime, v -> t.borderCycleTime = v))
                .add(new Category("modernui.center.category.tooltipShape"))
                .add(new DoubleItem("modernui.config.tooltip.borderWidth", 0.5, 2.5, 0.05, 2,
                        () -> t.borderWidth, v -> t.borderWidth = v))
                .add(new DoubleItem("modernui.config.tooltip.cornerRadius", 0, 8, 0.5, 1,
                        () -> t.cornerRadius, v -> t.cornerRadius = v))
                .add(new DoubleItem("modernui.config.tooltip.shadowRadius", 0, 32, 1, 0,
                        () -> t.shadowRadius, v -> t.shadowRadius = v))
                .add(new DoubleItem("modernui.config.tooltip.shadowOpacity", 0, 1, 0.05, 2,
                        () -> t.shadowOpacity, v -> t.shadowOpacity = v)));

        tabs.add(new Tab("modernui.config.text")
                .add(new Category("modernui.center.category.font"))
                .add(new BoolItem("modernui.config.text.enable",
                        () -> x.enable, v -> x.enable = v))
                .add(new StringItem("modernui.config.text.firstFontFamily",
                        () -> x.firstFontFamily, v -> x.firstFontFamily = v))
                .add(new StringListItem("modernui.config.text.fallbackFontFamilyList", false,
                        () -> x.fallbackFontFamilyList, v -> x.fallbackFontFamilyList = v))
                .add(new StringListItem("modernui.config.text.fontRegistrationList", false,
                        () -> x.fontRegistrationList, v -> x.fontRegistrationList = v))
                .add(new BoolItem("modernui.config.text.colorEmoji",
                        () -> x.colorEmoji, v -> x.colorEmoji = v))
                .add(new BoolItem("modernui.config.text.antiAliasing",
                        () -> x.antiAliasing, v -> x.antiAliasing = v))
                .add(new BoolItem("modernui.config.text.autoHinting",
                        () -> x.autoHinting, v -> x.autoHinting = v))
                .add(new Category("modernui.center.category.textLayout"))
                .add(new DoubleItem("modernui.config.text.baseFontSize", 6.5, 9.5, 0.5, 1,
                        () -> x.baseFontSize, v -> x.baseFontSize = v))
                .add(new DoubleItem("modernui.config.text.baselineShift", 4, 10, 0.5, 1,
                        () -> x.baselineShift, v -> x.baselineShift = v))
                .add(new DoubleItem("modernui.config.text.shadowOffset", 0.2, 2, 0.1, 1,
                        () -> x.shadowOffset, v -> x.shadowOffset = v))
                .add(new IntItem("modernui.config.text.cacheLifespan", 2, 15, 1,
                        () -> x.cacheLifespan, v -> x.cacheLifespan = v)));

        tabs.add(new Tab("modernui.config.general")
                .add(new Category("modernui.center.category.extension"))
                .add(new BoolItem("modernui.config.general.ding",
                        () -> g.ding, v -> g.ding = v))
                .add(new StringItem("modernui.config.general.dingSound",
                        () -> g.dingSound, v -> g.dingSound = v))
                .add(new DoubleItem("modernui.config.general.dingVolume", 0, 1, 0.05, 2,
                        () -> g.dingVolume, v -> g.dingVolume = v))
                .add(new BoolItem("modernui.config.general.zoom",
                        () -> g.zoom, v -> g.zoom = v))
                .add(new BoolItem("modernui.config.general.smoothScrolling",
                        () -> g.smoothScrolling, v -> g.smoothScrolling = v))
                .add(new BoolItem("modernui.config.general.textFieldUndo",
                        () -> g.textFieldUndo, v -> g.textFieldUndo = v))
                .add(new BoolItem("modernui.config.general.guiScaleSlider",
                        () -> g.guiScaleSlider, v -> g.guiScaleSlider = v))
                .add(new BoolItem("modernui.config.general.emojiShortcodes",
                        () -> g.emojiShortcodes, v -> g.emojiShortcodes = v)));
        if (ModernUI.sFrameworkSettingsFactory != null) {
            // the framework is available (Cleanroom)
            tabs.get(tabs.size() - 1).add(new BoolItem("modernui.config.general.nativeSettings",
                    () -> g.nativeSettings, v -> g.nativeSettings = v));
        }

        tabs.add(new Tab("modernui.center.tab.music")
                .add(new MusicItem()));

        return Collections.unmodifiableList(tabs);
    }
}
