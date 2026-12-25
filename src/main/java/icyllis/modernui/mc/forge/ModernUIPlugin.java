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

package icyllis.modernui.mc.forge;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Early loading plugin registering Modern UI's Minecraft 1.7.10 client mixins via UniMixins.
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
            return CLIENT_MIXINS;
        }
        return Collections.emptyList();
    }

    @Override
    public String[] getASMTransformerClass() {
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
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
