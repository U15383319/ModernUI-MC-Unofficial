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

import icyllis.modernui.core.Core;
import icyllis.modernui.core.Handler;
import icyllis.modernui.mc.cleanroom.ModernUIFrameworkConfig;
import icyllis.modernui.resources.AssetManager;
import icyllis.modernui.resources.ResourcesImpl;
import icyllis.modernui.resources.ResourcesLoader;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import org.jetbrains.annotations.ApiStatus;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Bridges Minecraft 1.12.2 resource reloads to Modern UI 3.13 {@link ResourcesLoader}
 * and {@link ImageStore}.
 */
@ApiStatus.Internal
public class ResourcesStore implements IResourceManagerReloadListener {

    private static final ResourcesStore INSTANCE = new ResourcesStore();

    private volatile Map<String, ResourcesLoader> mLoadersByMod = Collections.emptyMap();

    private ResourcesStore() {
    }

    public static ResourcesStore getInstance() {
        return INSTANCE;
    }

    @Override
    public void onResourceManagerReload(@Nonnull IResourceManager resourceManager) {
        ImageStore.getInstance().clear();

        final Map<String, ResourcesLoader> oldLoaders = mLoadersByMod;
        var listeners = MuiModApi.snapOnUpdateLoaderListeners();
        var result = new HashMap<String, ResourcesLoader>();

        for (var e : listeners) {
            var modid = e.getKey();
            try {
                var newLoader = e.getValue().onUpdateLoader(oldLoaders.get(modid), resourceManager);
                if (newLoader != null) {
                    result.put(modid, newLoader);
                }
            } catch (Throwable t) {
                ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to update ResourcesLoader for mod {}", modid, t);
            }
        }

        Handler handler = Core.getUiHandlerAsync();
        if (result.equals(oldLoaders)) {
            if (handler != null) {
                handler.post(() -> ModernUIFrameworkConfig.applyThemeOnUiThread(
                        ModernUIFrameworkConfig.VIEW.theme, false));
            }
            return;
        }
        mLoadersByMod = result;
        if (handler != null) {
            handler.post(() -> {
                var ctx = icyllis.modernui.ModernUI.getInstance();
                if (ctx == null) {
                    return;
                }
                var ab = new AssetManager.Builder();
                result.values().forEach(ab::addLoader);
                var resources = ctx.getResources();
                resources.getImpl().clearAllCaches();
                resources.setImpl(new ResourcesImpl(
                        ab.build(), resources.getDisplayMetrics(), resources.getConfiguration()));
                ModernUIFrameworkConfig.applyThemeOnUiThread(
                        ModernUIFrameworkConfig.VIEW.theme, true);
            });
        }
    }
}
