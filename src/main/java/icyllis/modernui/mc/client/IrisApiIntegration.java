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

import java.lang.reflect.Method;

/**
 * Safe runtime reflection bridge for Angelica / Iris-compatible shader mods on Minecraft 1.7.10.
 */
public final class IrisApiIntegration {

    private static volatile boolean sInitialized;
    private static boolean sHasAngelica;
    private static Object sIrisApiInstance;
    private static Method sIsShaderPackInUse;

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
                ModernUI.LOGGER.info(ModernUI.MARKER, "Angelica detected (irisApi={})", sIrisApiInstance != null);
            }
            sInitialized = true;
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
