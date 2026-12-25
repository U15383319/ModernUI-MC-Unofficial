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

package icyllis.modernui.mc.client;

import cpw.mods.fml.common.Loader;
import icyllis.modernui.mc.ModernUI;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Safe runtime reflection bridge for Angelica / Iris-compatible shader mods on Minecraft 1.7.10.
 */
public final class IrisApiIntegration {

    private static volatile boolean sInitialized;
    private static boolean sHasAngelica;
    private static Object sIrisApiInstance;
    private static Method sIsShaderPackInUse;
    private static Field sAngelicaEnableZoom;
    private static Field sAngelicaEnableFontRenderer;
    private static Field sAngelicaEnableHudCaching;
    private static Field sAngelicaEnableIris;

    private IrisApiIntegration() {
    }

    private static void init() {
        if (sInitialized) {
            return;
        }
        synchronized (IrisApiIntegration.class) {
            if (sInitialized) {
                return;
            }
            try {
                sHasAngelica = Loader.isModLoaded("angelica");
            } catch (Throwable ignored) {
            }
            if (!tryBind("net.irisshaders.iris.api.v0.IrisApi")) {
                tryBind("net.coderbot.iris.api.v0.IrisApi");
            }
            if (sHasAngelica) {
                bindAngelicaConfig();
                ModernUI.LOGGER.info(ModernUI.MARKER,
                        "Angelica detected (irisApi={}, enableIris={}, enableFontRenderer={}, enableHudCaching={}, enableZoom={})",
                        sIrisApiInstance != null,
                        readBool(sAngelicaEnableIris, false),
                        readBool(sAngelicaEnableFontRenderer, false),
                        readBool(sAngelicaEnableHudCaching, false),
                        readBool(sAngelicaEnableZoom, true));
            }
            sInitialized = true;
        }
    }

    private static void bindAngelicaConfig() {
        try {
            Class<?> cfg = Class.forName(
                    "com.gtnewhorizons.angelica.config.AngelicaConfig",
                    false,
                    IrisApiIntegration.class.getClassLoader());
            sAngelicaEnableZoom = tryField(cfg, "enableZoom");
            sAngelicaEnableFontRenderer = tryField(cfg, "enableFontRenderer");
            sAngelicaEnableHudCaching = tryField(cfg, "enableHudCaching");
            sAngelicaEnableIris = tryField(cfg, "enableIris");
        } catch (Throwable ignored) {
        }
    }

    private static Field tryField(Class<?> clazz, String name) {
        try {
            return clazz.getField(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean readBool(Field field, boolean fallback) {
        if (field == null) {
            return fallback;
        }
        try {
            return field.getBoolean(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static boolean tryBind(String className) {
        try {
            Class<?> clazz = Class.forName(className, false, IrisApiIntegration.class.getClassLoader());
            Method getInstance = clazz.getMethod("getInstance");
            Object instance = getInstance.invoke(null);
            Method isShaderPackInUse = clazz.getMethod("isShaderPackInUse");
            if (instance != null) {
                sIrisApiInstance = instance;
                sIsShaderPackInUse = isShaderPackInUse;
                ModernUI.LOGGER.info(ModernUI.MARKER, "Iris API detected ({})", className);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isAngelicaLoaded() {
        init();
        return sHasAngelica;
    }

    public static boolean isAngelicaZoomEnabled() {
        init();
        return sHasAngelica && readBool(sAngelicaEnableZoom, true);
    }

    public static boolean isAngelicaFontRendererEnabled() {
        init();
        return sHasAngelica && readBool(sAngelicaEnableFontRenderer, false);
    }

    public static boolean isAngelicaHudCachingEnabled() {
        init();
        return sHasAngelica && readBool(sAngelicaEnableHudCaching, false);
    }

    public static boolean isIrisApiLoaded() {
        init();
        return sIrisApiInstance != null && sIsShaderPackInUse != null;
    }

    public static boolean isShaderPackInUse() {
        init();
        Object instance = sIrisApiInstance;
        Method method = sIsShaderPackInUse;
        if (instance != null && method != null) {
            try {
                return Boolean.TRUE.equals(method.invoke(instance));
            } catch (Throwable ignored) {
            }
        }
        return false;
    }
}
