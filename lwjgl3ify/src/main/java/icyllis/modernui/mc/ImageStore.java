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

import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.graphics.BitmapFactory;
import icyllis.modernui.graphics.Image;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.function.BiFunction;

/**
 * Loads and caches {@link Image} textures from Minecraft 1.7.10 mod/resource-pack resources.
 * Registered as the factory for {@link Image#create(String, String)}.
 */
public class ImageStore implements BiFunction<String, String, Image> {

    private static final ImageStore INSTANCE = new ImageStore();

    private final Object mLock = new Object();
    private HashMap<ResourceLocation, WeakReference<Image>> mImages = new HashMap<>();

    private ImageStore() {
    }

    public static ImageStore getInstance() {
        return INSTANCE;
    }

    @ApiStatus.Internal
    public void clear() {
        synchronized (mLock) {
            for (var entry : mImages.values()) {
                var image = entry.get();
                if (image != null) {
                    image.close();
                }
            }
            mImages = new HashMap<>();
        }
    }

    /**
     * Get or create a texture image from the given resource location.
     * Call on the UI thread.
     */
    @Nullable
    public Image getOrCreate(@NonNull ResourceLocation location) {
        synchronized (mLock) {
            var imageRef = mImages.get(location);
            Image image;
            if (imageRef != null && (image = imageRef.get()) != null && !image.isClosed()) {
                return image;
            }
        }
        try (InputStream stream = openStream(location)) {
            if (stream == null) {
                return null;
            }
            try (var bitmap = BitmapFactory.decodeStream(stream)) {
                var newImage = Image.createTextureFromBitmap(bitmap);
                synchronized (mLock) {
                    var imageRef = mImages.get(location);
                    Image image;
                    if (imageRef != null && (image = imageRef.get()) != null && !image.isClosed()) {
                        if (newImage != null) {
                            newImage.close();
                        }
                        return image;
                    }
                    if (newImage != null) {
                        mImages.put(location, new WeakReference<>(newImage));
                        return newImage;
                    }
                }
            }
        } catch (Exception e) {
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to load image {}", location, e);
        }
        return null;
    }

    @Nullable
    private static InputStream openStream(@NonNull ResourceLocation location) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.getResourceManager() != null) {
            try {
                IResource resource = mc.getResourceManager().getResource(location);
                if (resource != null) {
                    return resource.getInputStream();
                }
            } catch (Exception ignored) {
            }
        }
        return ImageStore.class.getResourceAsStream(
                "/assets/" + location.getResourceDomain() + "/" + location.getResourcePath());
    }

    /**
     * Legacy {@link Image#create(String, String)} factory: looks under {@code textures/<path>}.
     */
    @Nullable
    @Override
    public Image apply(@NonNull String namespace, @NonNull String path) {
        String resolved = path.startsWith("textures/") ? path : "textures/" + path;
        return getOrCreate(new ResourceLocation(namespace, resolved));
    }
}
