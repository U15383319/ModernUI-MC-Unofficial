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
import icyllis.modernui.mc.client.TextFieldUndoManager;
import icyllis.modernui.mc.text.GraphemeUtil;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds Ctrl+Z / Ctrl+Y undo/redo, grapheme-safe cursor movement/deletion, and blink reset.
 */
@Mixin(GuiTextField.class)
public abstract class MixinGuiTextField {

    @Shadow
    private String text;

    @Shadow
    private int cursorPosition;

    @Shadow
    private int selectionEnd;

    @Shadow
    private int cursorCounter;

    @Shadow
    private boolean isFocused;

    @Shadow
    public abstract void setCursorPosition(int pos);

    @Shadow
    public abstract void setSelectionPos(int position);

    @Unique
    private final TextFieldUndoManager modernUI$undoManager = new TextFieldUndoManager();

    @Unique
    private int modernUI$editDepth;
    @Unique
    private String modernUI$oldText;
    @Unique
    private int modernUI$oldCursor;

    @Inject(method = {"setText", "writeText", "deleteFromCursor"}, at = @At("HEAD"))
    private void onPreEdit(CallbackInfo ci) {
        if (modernUI$editDepth++ == 0) {
            modernUI$oldText = text;
            modernUI$oldCursor = cursorPosition;
        }
    }

    @Inject(method = {"setText", "writeText", "deleteFromCursor"}, at = @At("RETURN"))
    private void onPostEdit(CallbackInfo ci) {
        if (--modernUI$editDepth <= 0) {
            modernUI$editDepth = 0;
            String oldText = modernUI$oldText;
            modernUI$oldText = null;
            if (oldText != null && !oldText.equals(text)) {
                modernUI$undoManager.record(oldText, modernUI$oldCursor, text, cursorPosition);
            }
        }
    }

    @ModifyVariable(method = "setCursorPosition", at = @At("HEAD"), argsOnly = true)
    private int onSetCursorPositionSnap(int pos) {
        return GraphemeUtil.snap(text, pos, pos > cursorPosition);
    }

    @ModifyVariable(method = "setSelectionPos", at = @At("HEAD"), argsOnly = true)
    private int onSetSelectionPosSnap(int position) {
        return GraphemeUtil.snap(text, position, position > selectionEnd);
    }

    @ModifyVariable(method = "deleteFromCursor", at = @At("HEAD"), argsOnly = true)
    private int onDeleteFromCursorSnap(int num) {
        if (num == 0 || selectionEnd != cursorPosition) {
            return num;
        }
        int target = GraphemeUtil.snap(text, cursorPosition + num, num > 0);
        return target - cursorPosition;
    }

    @Inject(method = "setCursorPosition", at = @At("RETURN"))
    private void onSetCursorPosition(int pos, CallbackInfo ci) {
        cursorCounter = 0;
    }

    @Inject(method = "textboxKeyTyped", at = @At("HEAD"), cancellable = true)
    private void onKeyTyped(char typedChar, int keyCode, CallbackInfoReturnable<Boolean> cir) {
        if (!isFocused || !ClientEventHandler.sTextFieldUndo) {
            return;
        }
        boolean altDown = Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
        if ((keyCode == Keyboard.KEY_Z || keyCode == Keyboard.KEY_Y) &&
                GuiScreen.isCtrlKeyDown() && !altDown) {
            final boolean redo = keyCode == Keyboard.KEY_Y || GuiScreen.isShiftKeyDown();
            TextFieldUndoManager.Edit edit = redo
                    ? modernUI$undoManager.redo()
                    : modernUI$undoManager.undo();
            if (edit != null) {
                if (redo) {
                    modernUI$apply(edit.getNewText(), edit.getNewCursor());
                } else {
                    modernUI$apply(edit.getOldText(), edit.getOldCursor());
                }
            }
            cir.setReturnValue(true);
        }
    }

    @Unique
    private void modernUI$apply(String value, int cursor) {
        modernUI$undoManager.setInUndo(true);
        try {
            text = value;
            cursor = Math.max(0, Math.min(cursor, value.length()));
            setCursorPosition(cursor);
            setSelectionPos(cursor);
        } finally {
            modernUI$undoManager.setInUndo(false);
        }
    }
}
