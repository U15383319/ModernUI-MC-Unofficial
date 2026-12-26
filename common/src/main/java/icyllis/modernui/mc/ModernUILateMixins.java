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

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

/**
 * Registers optional third-party mod compatibility mixins via MixinBooter / Cleanroom
 * late mixin loading with zero hard mod dependencies.
 */
public final class ModernUILateMixins implements ILateMixinLoader {

    private static final String LATE_CONFIG = "mixins.modernui.late.json";

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList(LATE_CONFIG);
    }

    @Override
    public boolean shouldMixinConfigQueue(String mixinConfig) {
        if (!LATE_CONFIG.equals(mixinConfig)) {
            return true;
        }
        if (!FMLLaunchHandler.side().isClient()) {
            return false;
        }
        return Loader.isModLoaded("cofhcore")
                || Loader.isModLoaded("thaumcraft")
                || Loader.isModLoaded("journeymap")
                || Loader.isModLoaded("immersiveengineering")
                || Loader.isModLoaded("mcjtylib");
    }
}
