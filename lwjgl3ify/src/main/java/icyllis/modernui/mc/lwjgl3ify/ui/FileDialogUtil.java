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

import icyllis.modernui.core.Core;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.UIManager;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.nio.ByteBuffer;
import java.util.function.Consumer;

/**
 * Native OS file picker backed by SDL3 {@link SDLDialog}, avoiding extra native libraries.
 */
@Lwjgl3Aware
public final class FileDialogUtil {

    private FileDialogUtil() {
    }

    /**
     * Opens a native single-file chooser dialog on the main thread and delivers the chosen
     * file path (or {@code null} if cancelled/failed) to {@code callback} on the UI thread.
     *
     * @param filterName    human-readable filter name (e.g. {@code "TrueType/OpenType Fonts"})
     * @param filterPattern semicolon-separated extensions without dots (e.g. {@code "ttf;otf;ttc;otc"})
     * @param defaultDir    optional starting directory path
     * @param callback      invoked on the UI thread with the selected path or {@code null}
     */
    public static void openFile(@Nonnull String filterName,
                                @Nonnull String filterPattern,
                                @Nullable String defaultDir,
                                @Nonnull Consumer<String> callback) {
        Core.postOnMainThread(() -> {
            long window = 0L;
            try {
                window = SDLVideo.SDL_GL_GetCurrentWindow();
            } catch (Throwable ignored) {
            }
            final ByteBuffer nameBuf = MemoryUtil.memUTF8(filterName, true);
            final ByteBuffer patBuf = MemoryUtil.memUTF8(filterPattern, true);
            final SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.malloc(1);
            filters.get(0).set(nameBuf, patBuf);

            final SDL_DialogFileCallback[] holder = new SDL_DialogFileCallback[1];
            holder[0] = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
                String chosen = null;
                try {
                    if (filelist != MemoryUtil.NULL) {
                        long firstPtr = MemoryUtil.memGetAddress(filelist);
                        if (firstPtr != MemoryUtil.NULL) {
                            chosen = MemoryUtil.memUTF8Safe(firstPtr);
                        }
                    }
                } catch (Throwable t) {
                    ModernUI.LOGGER.warn(UIManager.MARKER, "Failed reading file dialog result", t);
                } finally {
                    filters.free();
                    MemoryUtil.memFree(nameBuf);
                    MemoryUtil.memFree(patBuf);
                    holder[0].free();
                }
                final String result = chosen;
                Core.postOnUiThread(() -> callback.accept(result));
            });

            try {
                SDLDialog.SDL_ShowOpenFileDialog(holder[0], MemoryUtil.NULL, window, filters, defaultDir, false);
            } catch (Throwable t) {
                ModernUI.LOGGER.warn(UIManager.MARKER, "Failed to open SDL file dialog", t);
                filters.free();
                MemoryUtil.memFree(nameBuf);
                MemoryUtil.memFree(patBuf);
                holder[0].free();
                Core.postOnUiThread(() -> callback.accept(null));
            }
        });
    }
}
