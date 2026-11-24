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
import icyllis.modernui.mc.text.EmojiData;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Transform emoji shortcodes (Slack/Discord style, e.g. :smile:) to emoji while typing in chat.
 */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat {

    @Shadow
    protected GuiTextField inputField;

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void onKeyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (!ClientEventHandler.sEmojiShortcodes || inputField == null) {
            return;
        }
        // don't redo the transformation after undo/redo
        if ((keyCode == Keyboard.KEY_Z || keyCode == Keyboard.KEY_Y) && GuiScreen.isCtrlKeyDown()) {
            return;
        }
        final String text = inputField.getText();
        if (text.startsWith("/") || text.indexOf(':') < 0) {
            return;
        }
        EmojiData data = EmojiData.getInstance();
        if (data == null) {
            return;
        }
        String replaced = data.replaceShortcodes(text);
        if (!replaced.equals(text)) {
            int cursor = inputField.getCursorPosition() + replaced.length() - text.length();
            inputField.setText(replaced);
            inputField.setCursorPosition(Math.max(0, Math.min(cursor, inputField.getText().length())));
        }
    }
}
