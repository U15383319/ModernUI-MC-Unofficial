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

import cpw.mods.fml.client.IModGuiFactory;
import icyllis.modernui.mc.ModernUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

import java.util.Set;

/**
 * Opens the Modern UI settings center (Material 3 on LWJGL3ify, Classic on Forge)
 * from the mod list "Config" button in Forge 1.7.10.
 */
public class ModernUIGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return SettingsRedirectScreen.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    /**
     * Lightweight trampoline screen instantiated by Forge 1.7.10's {@code GuiModList} via
     * reflection ({@code new SettingsRedirectScreen(GuiScreen parent)}), immediately redirecting
     * to {@link ModernUI#createSettingsScreen(GuiScreen)}.
     */
    public static final class SettingsRedirectScreen extends GuiScreen {

        private final GuiScreen mParent;

        public SettingsRedirectScreen(GuiScreen parent) {
            mParent = parent;
        }

        @Override
        public void initGui() {
            mc.displayGuiScreen(ModernUI.createSettingsScreen(mParent));
        }
    }
}
