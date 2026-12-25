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

import icyllis.modernui.mc.client.ChatEmojiCompleter;
import icyllis.modernui.mc.client.ClientEventHandler;
import icyllis.modernui.mc.text.EmojiData;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Transforms emoji shortcodes (Slack/Discord style, e.g. {@code :smile:}) to emoji while typing
 * in chat and shows an interactive autocomplete popup for partial shortcodes.
 */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends GuiScreen {

    @Shadow
    protected GuiTextField inputField;

    @Unique
    private final ChatEmojiCompleter modernUI$emojiCompleter = new ChatEmojiCompleter();

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void onKeyTypedHead(char typedChar, int keyCode, CallbackInfo ci) {
        if (ClientEventHandler.sEmojiShortcodes && inputField != null
                && modernUI$emojiCompleter.onKeyTyped(inputField, keyCode)) {
            ci.cancel();
        }
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void onKeyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (!ClientEventHandler.sEmojiShortcodes || inputField == null) {
            return;
        }
        // don't redo the transformation after undo/redo
        if ((keyCode == Keyboard.KEY_Z || keyCode == Keyboard.KEY_Y) && GuiScreen.isCtrlKeyDown()) {
            modernUI$emojiCompleter.update(inputField);
            return;
        }
        final String text = inputField.getText();
        if (!text.startsWith("/") && text.indexOf(':') >= 0) {
            EmojiData data = EmojiData.getInstance();
            if (data != null) {
                String replaced = data.replaceShortcodes(text);
                if (!replaced.equals(text)) {
                    int cursor = inputField.getCursorPosition() + replaced.length() - text.length();
                    inputField.setText(replaced);
                    inputField.setCursorPosition(Math.max(0, Math.min(cursor, inputField.getText().length())));
                }
            }
        }
        modernUI$emojiCompleter.update(inputField);
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (ClientEventHandler.sEmojiShortcodes && inputField != null) {
            modernUI$emojiCompleter.draw(inputField, fontRenderer, mouseX, mouseY, width);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (ClientEventHandler.sEmojiShortcodes && inputField != null
                && modernUI$emojiCompleter.onMouseClicked(inputField, mouseX, mouseY, mouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void onHandleMouseInput(CallbackInfo ci) {
        if (!ClientEventHandler.sEmojiShortcodes || !modernUI$emojiCompleter.isVisible()) {
            return;
        }
        int dWheel = Mouse.getEventDWheel();
        if (dWheel != 0 && mc != null && mc.displayWidth > 0 && mc.displayHeight > 0) {
            int mouseX = Mouse.getEventX() * width / mc.displayWidth;
            int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
            if (modernUI$emojiCompleter.onMouseWheel(mouseX, mouseY, dWheel)) {
                ci.cancel();
            }
        }
    }
}
