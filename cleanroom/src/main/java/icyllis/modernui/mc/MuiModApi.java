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

package icyllis.modernui.mc;

import icyllis.modernui.annotation.MainThread;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.core.Core;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.MathUtil;
import icyllis.modernui.graphics.text.CharSequenceIterator;
import icyllis.modernui.graphics.text.GraphemeBreak;
import icyllis.modernui.resources.ResourcesLoader;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.inventory.Container;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.PrintWriter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * Public APIs for Minecraft 1.12.2 (Cleanroom) mods that depend on Modern UI.
 * Mirrors upstream Modern UI 3.13 {@code MuiModApi}.
 */
public final class MuiModApi {

    @FunctionalInterface
    public interface OnScreenChangeListener {
        void onScreenChange(@Nullable GuiScreen oldScreen, @Nullable GuiScreen newScreen);
    }

    @FunctionalInterface
    public interface OnWindowResizeListener {
        void onWindowResize(int width, int height, int guiScale, int oldGuiScale);
    }

    @FunctionalInterface
    public interface OnDebugDumpListener {
        void onDebugDump(@Nonnull PrintWriter writer);
    }

    @FunctionalInterface
    public interface OnPreKeyInputListener {
        void onPreKeyInput(int glfwKey, int lwjglKey, boolean pressed, boolean repeat, int mods);
    }

    @FunctionalInterface
    public interface OnUpdateLoaderListener {
        @Nullable
        ResourcesLoader onUpdateLoader(@Nullable ResourcesLoader oldLoader,
                                       @Nonnull IResourceManager resourceManager);
    }

    public static final int RENDER_STAGE_UPDATE = 0;
    public static final int RENDER_STAGE_EXTRACT = 2;
    public static final int RENDER_STAGE_RENDER = 4;
    public static final int RENDER_STAGE_PRESENT = 6;

    @FunctionalInterface
    public interface OnRenderFrameListener {
        void onRenderFrame(long frame, int stage);
    }

    static final CopyOnWriteArrayList<OnScreenChangeListener> sOnScreenChangeListeners =
            new CopyOnWriteArrayList<>();
    static final CopyOnWriteArrayList<OnWindowResizeListener> sOnWindowResizeListeners =
            new CopyOnWriteArrayList<>();
    static final CopyOnWriteArrayList<OnDebugDumpListener> sOnDebugDumpListeners =
            new CopyOnWriteArrayList<>();
    static final CopyOnWriteArrayList<OnPreKeyInputListener> sOnPreKeyInputListeners =
            new CopyOnWriteArrayList<>();
    static final ConcurrentHashMap<String, OnUpdateLoaderListener> sOnUpdateLoaderListeners =
            new ConcurrentHashMap<>();
    static final CopyOnWriteArrayList<OnRenderFrameListener> sOnRenderFrameListeners =
            new CopyOnWriteArrayList<>();

    private static final MuiModApi INSTANCE = new MuiModApi();

    public static final int MAX_GUI_SCALE = 8;

    public static final Pattern EMOJI_SHORTCODE_PATTERN =
            Pattern.compile("(:(\\w|\\+|-)+:)(?=|[!.?]|$)");

    private MuiModApi() {
    }

    public static MuiModApi get() {
        return INSTANCE;
    }

    @MainThread
    public static void openScreen(@Nonnull Fragment fragment) {
        UIManager.getInstance().open(fragment);
    }

    @Nonnull
    public <T extends GuiScreen & MuiScreen> T createScreen(@Nonnull Fragment fragment) {
        return createScreen(fragment, null, null, null);
    }

    @Nonnull
    public <T extends GuiScreen & MuiScreen> T createScreen(@Nonnull Fragment fragment,
                                                            @Nullable ScreenCallback callback) {
        return createScreen(fragment, callback, null, null);
    }

    @Nonnull
    public <T extends GuiScreen & MuiScreen> T createScreen(@Nonnull Fragment fragment,
                                                            @Nullable ScreenCallback callback,
                                                            @Nullable GuiScreen previousScreen) {
        return createScreen(fragment, callback, previousScreen, null);
    }

    @SuppressWarnings("unchecked")
    @Nonnull
    public <T extends GuiScreen & MuiScreen> T createScreen(@Nonnull Fragment fragment,
                                                            @Nullable ScreenCallback callback,
                                                            @Nullable GuiScreen previousScreen,
                                                            @Nullable CharSequence title) {
        return (T) new SimpleScreen(fragment, callback, previousScreen, title);
    }

    @SuppressWarnings("unchecked")
    @Nonnull
    public <T extends Container, U extends GuiScreen & MuiScreen> U createMenuScreen(
            @Nonnull Fragment fragment,
            @Nullable ScreenCallback callback,
            @Nonnull T container) {
        return (U) new MenuScreen<>(fragment, callback, container);
    }

    @RenderThread
    public static long getElapsedTime() {
        return UIManager.getElapsedTime();
    }

    @RenderThread
    public static long getFrameTime() {
        return getFrameTimeNanos() / 1_000_000L;
    }

    @RenderThread
    public static long getFrameTimeNanos() {
        return UIManager.getFrameTimeNanos();
    }

    public static void postToUiThread(@Nonnull Runnable r) {
        Core.postOnUiThread(r);
    }

    public static int calcGuiScales() {
        Minecraft mc = Minecraft.getMinecraft();
        return calcGuiScales(mc.displayWidth, mc.displayHeight);
    }

    public static int calcGuiScales(int framebufferWidth, int framebufferHeight) {
        double w = framebufferWidth / 4.0;
        double h = framebufferHeight / 3.0;
        double base = Math.min(w, h);

        int det = (int) (base / 80);
        int min = 2;
        int max = MathUtil.clamp(det, min, MAX_GUI_SCALE);
        int auto = max;

        return min << 8 | auto << 4 | max;
    }

    public static int offsetByGrapheme(String value, int cursor, int dir) {
        int op;
        if (dir < 0) {
            op = GraphemeBreak.BEFORE;
        } else if (dir == 0) {
            op = GraphemeBreak.AT_OR_BEFORE;
        } else {
            op = GraphemeBreak.AFTER;
        }
        int offset = cursor;
        try {
            offset = Character.offsetByCodePoints(value, cursor, dir);
        } catch (IndexOutOfBoundsException ignored) {
            offset = dir < 0 ? 0 : value.length();
        }
        int grapheme = GraphemeBreak.sUseICU
                ? GraphemeBreak.getTextRunCursorICU(
                new CharSequenceIterator(value, 0, value.length()),
                icyllis.modernui.ModernUI.getSelectedLocale(), cursor, op)
                : GraphemeBreak.getTextRunCursorImpl(null, value, 0, value.length(), cursor, op);
        if (dir > 0) {
            return Math.max(offset, grapheme);
        } else {
            return Math.min(offset, grapheme);
        }
    }

    public static void addOnScreenChangeListener(@Nonnull OnScreenChangeListener listener) {
        sOnScreenChangeListeners.addIfAbsent(listener);
    }

    public static void removeOnScreenChangeListener(@Nonnull OnScreenChangeListener listener) {
        sOnScreenChangeListeners.remove(listener);
    }

    public static void addOnWindowResizeListener(@Nonnull OnWindowResizeListener listener) {
        sOnWindowResizeListeners.addIfAbsent(listener);
    }

    public static void removeOnWindowResizeListener(@Nonnull OnWindowResizeListener listener) {
        sOnWindowResizeListeners.remove(listener);
    }

    public static void addOnDebugDumpListener(@Nonnull OnDebugDumpListener listener) {
        sOnDebugDumpListeners.addIfAbsent(listener);
    }

    public static void removeOnDebugDumpListener(@Nonnull OnDebugDumpListener listener) {
        sOnDebugDumpListeners.remove(listener);
    }

    public static void addOnPreKeyInputListener(@Nonnull OnPreKeyInputListener listener) {
        sOnPreKeyInputListeners.addIfAbsent(listener);
    }

    public static void removeOnPreKeyInputListener(@Nonnull OnPreKeyInputListener listener) {
        sOnPreKeyInputListeners.remove(listener);
    }

    public static void setOnUpdateLoaderListener(@Nonnull String modid,
                                                 @Nullable OnUpdateLoaderListener listener) {
        Objects.requireNonNull(modid);
        if (listener == null) {
            sOnUpdateLoaderListeners.remove(modid);
        } else {
            sOnUpdateLoaderListeners.put(modid, listener);
        }
    }

    public static void addOnRenderFrameListener(@Nonnull OnRenderFrameListener listener) {
        sOnRenderFrameListeners.addIfAbsent(listener);
    }

    public static void removeOnRenderFrameListener(@Nonnull OnRenderFrameListener listener) {
        sOnRenderFrameListeners.remove(listener);
    }

    public static void dispatchOnScreenChange(@Nullable GuiScreen oldScreen, @Nullable GuiScreen newScreen) {
        for (var l : sOnScreenChangeListeners) {
            l.onScreenChange(oldScreen, newScreen);
        }
    }

    public static void dispatchOnWindowResize(int width, int height, int guiScale, int oldGuiScale) {
        for (var l : sOnWindowResizeListeners) {
            l.onWindowResize(width, height, guiScale, oldGuiScale);
        }
    }

    public static void dispatchOnDebugDump(@Nonnull PrintWriter writer) {
        for (var l : sOnDebugDumpListeners) {
            l.onDebugDump(writer);
        }
    }

    public static void dispatchOnPreKeyInput(int glfwKey, int lwjglKey, boolean pressed, boolean repeat, int mods) {
        for (var l : sOnPreKeyInputListeners) {
            l.onPreKeyInput(glfwKey, lwjglKey, pressed, repeat, mods);
        }
    }

    @Nonnull
    public static List<Map.Entry<String, OnUpdateLoaderListener>> snapOnUpdateLoaderListeners() {
        return new ObjectArrayList<>(sOnUpdateLoaderListeners.entrySet());
    }

    public static void dispatchOnRenderFrame(long frame, int stage) {
        for (var l : sOnRenderFrameListeners) {
            l.onRenderFrame(frame, stage);
        }
    }
}
