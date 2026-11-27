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

import icyllis.modernui.mc.ModernUI;

import java.lang.reflect.Method;

/**
 * Safe runtime reflection bridge for Iris-compatible shader mods (such as Demonica/Actinium
 * or Oculus/Iris backports). Supports both modern {@code net.irisshaders.iris.api.v0.IrisApi}
 * and legacy {@code net.coderbot.iris.api.v0.IrisApi}.
 */
public final class IrisApiIntegration {

    private static volatile boolean sInitialized;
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
            if (!tryBind("net.irisshaders.iris.api.v0.IrisApi")) {
                tryBind("net.coderbot.iris.api.v0.IrisApi");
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

    /**
     * Returns whether an Iris-compatible shader API is present.
     */
    public static boolean isIrisApiLoaded() {
        init();
        return sIrisApiInstance != null && sIsShaderPackInUse != null;
    }

    /**
     * Returns whether an Iris-compatible shader pack is currently active.
     */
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
