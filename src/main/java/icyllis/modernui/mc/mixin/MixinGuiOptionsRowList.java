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

package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.client.GuiScaleSlider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionsRowList;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Changes the GUI scale option in video settings to a slider.
 */
@Mixin(GuiOptionsRowList.class)
public abstract class MixinGuiOptionsRowList {

    @Inject(method = "func_148182_a", at = @At("HEAD"), cancellable = true)
    private void onCreateButton(Minecraft mc, int x, int y, GameSettings.Options options,
                                CallbackInfoReturnable<GuiButton> cir) {
        if (options == GameSettings.Options.GUI_SCALE && ClientEventHandler.sGuiScaleSlider) {
            cir.setReturnValue(new GuiScaleSlider(options.returnEnumOrdinal(), x, y));
        }
    }
}
