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

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import icyllis.modernui.mc.ModernUI;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Registers optional mod compatibility mixins via UniMixins late mixin loading.
 */
@LateMixin
public final class ModernUILateMixins implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.modernui.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        if (!FMLLaunchHandler.side().isClient()) {
            return Collections.emptyList();
        }
        List<String> mixins = new ArrayList<>();
        boolean hasNEI = loadedMods.contains("NotEnoughItems");
        boolean hasCCC = loadedMods.contains("CodeChickenCore");
        ClassLoader cl = ModernUILateMixins.class.getClassLoader();
        if (hasNEI && cl.getResource("codechicken/nei/guihook/GuiContainerManager.class") != null) {
            mixins.add("MixinGuiContainerManager");
        }
        if ((hasNEI || hasCCC) && cl.getResource("codechicken/lib/gui/GuiDraw.class") != null) {
            mixins.add("MixinGuiDraw");
        }
        if (loadedMods.contains("modularui")) {
            if (cl.getResource("com/gtnewhorizons/modularui/common/internal/wrapper/ModularGui.class") != null) {
                mixins.add("MixinModularUI1Gui");
            }
            if (cl.getResource("com/gtnewhorizons/modularui/api/drawable/GuiHelper.class") != null) {
                mixins.add("MixinModularUI1GuiHelper");
            }
        }
        if (loadedMods.contains("modularui2")
                && cl.getResource("com/cleanroommc/modularui/drawable/GuiDraw.class") != null) {
            mixins.add("MixinModularUI2GuiDraw");
        }
        if (loadedMods.contains("Waila")
                && cl.getResource("mcp/mobius/waila/overlay/OverlayRenderer.class") != null) {
            mixins.add("MixinWailaOverlayRenderer");
        }
        if (loadedMods.contains("Thaumcraft")
                && cl.getResource("thaumcraft/client/lib/UtilsFX.class") != null) {
            mixins.add("MixinThaumcraftUtilsFX");
        }
        if (loadedMods.contains("betterquesting")
                && cl.getResource("betterquesting/api/utils/RenderUtils.class") != null) {
            mixins.add("MixinBetterQuestingRenderUtils");
        }
        if (loadedMods.contains("Forestry")
                && cl.getResource("forestry/core/gui/GuiUtil.class") != null) {
            mixins.add("MixinForestryGuiUtil");
        }
        if (loadedMods.contains("TConstruct")
                && cl.getResource("tconstruct/smeltery/gui/SmelteryGui.class") != null) {
            mixins.add("MixinSmelteryGui");
        }
        if (loadedMods.contains("Mantle")
                && cl.getResource("mantle/client/SmallFontRenderer.class") != null) {
            mixins.add("MixinMantleSmallFontRenderer");
        }
        if (loadedMods.contains("journeymap")) {
            if (cl.getResource("journeymap/client/ui/component/JmUI.class") != null) {
                mixins.add("MixinJourneyMap5JmUI");
            }
            if (cl.getResource("journeymap/client/ui/component/screens/JmUI.class") != null) {
                mixins.add("MixinJourneyMapJmUI");
            }
            if (cl.getResource("journeymap/client/ui/component/screens/JmUILegacy.class") != null) {
                mixins.add("MixinJourneyMapJmUILegacy");
            }
        }
        if (loadedMods.contains("Botania")
                && cl.getResource("vazkii/botania/client/core/helper/RenderHelper.class") != null) {
            mixins.add("MixinBotaniaRenderHelper");
        }
        if ((loadedMods.contains("CoFHCore") || loadedMods.contains("CoFHLib"))
                && cl.getResource("cofh/lib/gui/GuiBase.class") != null) {
            mixins.add("MixinCoFHGuiBase");
        }
        if (loadedMods.contains("endercore")) {
            if (cl.getResource("com/enderio/core/client/gui/GuiContainerBase.class") != null) {
                mixins.add("MixinEnderCoreGuiContainerBase");
            }
            if (cl.getResource("com/enderio/core/client/gui/GuiScreenBase.class") != null) {
                mixins.add("MixinEnderCoreGuiScreenBase");
            }
        }
        if (loadedMods.contains("BuildCraft|Core")
                && cl.getResource("buildcraft/core/lib/gui/GuiBuildCraft.class") != null) {
            mixins.add("MixinBuildCraftGui");
        }
        if (loadedMods.contains("IC2")
                && cl.getResource("ic2/core/util/GuiTooltipHelper.class") != null) {
            mixins.add("MixinIC2GuiTooltipHelper");
        }
        if (loadedMods.contains("DraconicEvolution")
                && cl.getResource("com/brandon3055/draconicevolution/client/utils/GuiHelper.class") != null) {
            mixins.add("MixinDraconicGuiHelper");
        }
        if (!mixins.isEmpty()) {
            ModernUI.LOGGER.info(ModernUI.MARKER, "Enabled late compatibility mixins: {}", mixins);
        }
        return mixins;
    }
}
