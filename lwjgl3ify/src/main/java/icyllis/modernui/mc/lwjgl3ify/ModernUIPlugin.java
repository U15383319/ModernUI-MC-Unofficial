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

package icyllis.modernui.mc.lwjgl3ify;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import org.spongepowered.asm.mixin.Mixins;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Early loading plugin for the LWJGL3ify 3.x (Java 21/25 + SDL3 + Modern UI 3.13.0) edition.
 * Registers both the shared Minecraft 1.7.10 early mixins and the LWJGL3ify framework mixins.
 */
@IFMLLoadingPlugin.Name("ModernUIPlugin")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.SortingIndex(1001)
public final class ModernUIPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    private static final List<String> CLIENT_MIXINS = Collections.unmodifiableList(Arrays.asList(
            "AccessShaderGroup",
            "AccessSoundHandler",
            "MixinFontRenderer",
            "MixinGuiChat",
            "MixinGuiNewChat",
            "MixinGuiOptionsRowList",
            "MixinGuiScreen",
            "MixinGuiScrollingList",
            "MixinGuiSlot",
            "MixinGuiTextField",
            "MixinInventoryEffectRenderer",
            "MixinMinecraft",
            "MixinScaledResolution"
    ));

    @Override
    public String getMixinConfig() {
        return "mixins.modernui.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        if (FMLLaunchHandler.side().isClient()) {
            Mixins.addConfiguration("mixins.modernui.lwjgl3ify.json");
            return CLIENT_MIXINS;
        }
        return Collections.emptyList();
    }

    @Override
    public String[] getASMTransformerClass() {
        if (FMLLaunchHandler.side().isClient()) {
            return new String[]{"icyllis.modernui.mc.lwjgl3ify.Lwjgl3AwareTransformer"};
        }
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        if (FMLLaunchHandler.side().isClient() && isDevTestEnabled()) {
            installHiddenSelfTestWindowHook();
        }
    }

    private static boolean isDevTestEnabled() {
        return Boolean.getBoolean("modernui.dev.selfTest")
                || "true".equalsIgnoreCase(System.getenv("MODERNUI_DEV_SELFTEST"))
                || Boolean.getBoolean("modernui.dev.frameworkTest")
                || "true".equalsIgnoreCase(System.getenv("MODERNUI_DEV_FRAMEWORKTEST"));
    }

    private static void installHiddenSelfTestWindowHook() {
        try {
            Class<?> displayEvents = Class.forName("me.eigenraven.lwjgl3ify.api.DisplayEvents");
            Class<?> sdlProperties = Class.forName("org.lwjgl.sdl.SDLProperties");
            Method setBool = sdlProperties.getMethod(
                    "SDL_SetBooleanProperty", int.class, CharSequence.class, boolean.class);
            Method addListener = displayEvents.getMethod("addPreWindowCreateListener", Consumer.class);
            Consumer<Object> listener = ctx -> {
                try {
                    int props = ((Number) ctx.getClass().getMethod("props").invoke(ctx)).intValue();
                    setBool.invoke(null, props, "SDL.window.create.hidden", true);
                } catch (Throwable ignored) {
                }
            };
            addListener.invoke(null, listener);
        } catch (Throwable ignored) {
            // Not running on LWJGL3ify 3.x SDL3
        }
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
