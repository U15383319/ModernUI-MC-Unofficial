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

import icyllis.modernui.mc.text.EmojiData;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.List;

/**
 * Interactive autocomplete popup for {@code :shortcode:} emoji input in {@code GuiChat},
 * mirroring upstream Modern UI's {@code MixinCommandSuggestions} emoji suggestions.
 */
public final class ChatEmojiCompleter {

    private static final int MAX_SUGGESTIONS = 48;
    private static final int MAX_VISIBLE = 8;
    private static final int ROW_HEIGHT = 12;
    private static final int PADDING = 3;

    private List<EmojiData.ShortcodeEntry> mEntries = Collections.emptyList();
    private int mColonIndex = -1;
    private int mTokenEnd = -1;
    private int mSelected;
    private int mScrollOffset;
    private boolean mDismissed;
    private String mLastPrefix = "";

    // Last drawn bounds for mouse interaction
    private int mBoxLeft;
    private int mBoxTop;
    private int mBoxRight;
    private int mBoxBottom;

    public boolean isVisible() {
        return !mDismissed && !mEntries.isEmpty();
    }

    public void dismiss() {
        mDismissed = true;
    }

    /**
     * Recomputes candidate suggestions from the current chat input text and cursor position.
     */
    public void update(@Nonnull GuiTextField inputField) {
        if (!ClientEventHandler.sEmojiShortcodes) {
            clear();
            return;
        }
        String text = inputField.getText();
        int cursor = Math.max(0, Math.min(inputField.getCursorPosition(), text.length()));
        if (text.isEmpty() || text.startsWith("/") || cursor < 2) {
            clear();
            return;
        }
        int i = cursor - 1;
        while (i >= 0 && isShortcodeChar(text.charAt(i))) {
            i--;
        }
        if (i < 0 || text.charAt(i) != ':') {
            clear();
            return;
        }
        // Require start of line or non-word boundary before ':' so URLs/times like 12:30 don't pop up
        if (i > 0 && isWordChar(text.charAt(i - 1))) {
            clear();
            return;
        }
        String prefix = text.substring(i + 1, cursor);
        if (prefix.isEmpty()) {
            clear();
            return;
        }
        if (prefix.equals(mLastPrefix) && mColonIndex == i && mTokenEnd == cursor) {
            return;
        }
        mLastPrefix = prefix;
        mDismissed = false;
        mColonIndex = i;
        mTokenEnd = cursor;

        EmojiData data = EmojiData.getInstance();
        if (data == null) {
            mEntries = Collections.emptyList();
            return;
        }
        mEntries = data.suggestShortcodes(prefix, MAX_SUGGESTIONS);
        mSelected = 0;
        mScrollOffset = 0;
    }

    private void clear() {
        mEntries = Collections.emptyList();
        mColonIndex = -1;
        mTokenEnd = -1;
        mSelected = 0;
        mScrollOffset = 0;
        mDismissed = false;
        mLastPrefix = "";
    }

    private static boolean isShortcodeChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9') || c == '_' || c == '+' || c == '-';
    }

    private static boolean isWordChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9') || c == '_';
    }

    /**
     * Handles keyboard navigation and completion when the popup is visible.
     *
     * @return true if the key event was consumed
     */
    public boolean onKeyTyped(@Nonnull GuiTextField inputField, int keyCode) {
        if (!isVisible()) {
            return false;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            dismiss();
            return true;
        }
        if (keyCode == Keyboard.KEY_UP) {
            moveSelection(-1);
            return true;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            moveSelection(1);
            return true;
        }
        if (keyCode == Keyboard.KEY_TAB || keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            acceptSelection(inputField);
            return true;
        }
        return false;
    }

    /**
     * Handles mouse wheel scrolling when the cursor is over the popup.
     *
     * @return true if the wheel event was consumed
     */
    public boolean onMouseWheel(int mouseX, int mouseY, int dWheel) {
        if (!isVisible() || dWheel == 0 || !isInside(mouseX, mouseY)) {
            return false;
        }
        int visible = Math.min(mEntries.size(), MAX_VISIBLE);
        int maxScroll = Math.max(0, mEntries.size() - visible);
        if (maxScroll == 0) {
            return false;
        }
        int step = dWheel > 0 ? -1 : 1;
        mScrollOffset = Math.max(0, Math.min(mScrollOffset + step, maxScroll));
        if (mSelected < mScrollOffset) {
            mSelected = mScrollOffset;
        } else if (mSelected >= mScrollOffset + visible) {
            mSelected = mScrollOffset + visible - 1;
        }
        return true;
    }

    /**
     * Handles left clicks inside the popup to accept the clicked emoji suggestion.
     *
     * @return true if the click was consumed
     */
    public boolean onMouseClicked(@Nonnull GuiTextField inputField, int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isVisible() || !isInside(mouseX, mouseY)) {
            return false;
        }
        int relY = mouseY - (mBoxTop + PADDING);
        int idx = mScrollOffset + relY / ROW_HEIGHT;
        if (idx >= 0 && idx < mEntries.size()) {
            mSelected = idx;
            acceptSelection(inputField);
            return true;
        }
        return false;
    }

    private boolean isInside(int mouseX, int mouseY) {
        return mouseX >= mBoxLeft && mouseX <= mBoxRight && mouseY >= mBoxTop && mouseY <= mBoxBottom;
    }

    private void moveSelection(int delta) {
        int size = mEntries.size();
        if (size == 0) {
            return;
        }
        mSelected = (mSelected + delta + size) % size;
        int visible = Math.min(size, MAX_VISIBLE);
        if (mSelected < mScrollOffset) {
            mScrollOffset = mSelected;
        } else if (mSelected >= mScrollOffset + visible) {
            mScrollOffset = mSelected - visible + 1;
        }
    }

    private void acceptSelection(@Nonnull GuiTextField inputField) {
        if (mSelected < 0 || mSelected >= mEntries.size()) {
            return;
        }
        String text = inputField.getText();
        if (mColonIndex < 0 || mTokenEnd < mColonIndex || mTokenEnd > text.length()) {
            clear();
            return;
        }
        EmojiData.ShortcodeEntry chosen = mEntries.get(mSelected);
        String newText = text.substring(0, mColonIndex) + chosen.sequence + text.substring(mTokenEnd);
        int newCursor = mColonIndex + chosen.sequence.length();
        inputField.setText(newText);
        inputField.setCursorPosition(Math.min(newCursor, inputField.getText().length()));
        clear();
    }

    /**
     * Draws the autocomplete popup above the chat input box.
     */
    public void draw(@Nonnull GuiTextField inputField, @Nonnull FontRenderer font,
                     int mouseX, int mouseY, int screenWidth) {
        if (!isVisible()) {
            return;
        }
        final int total = mEntries.size();
        final int visible = Math.min(total, MAX_VISIBLE);

        int maxWidth = 0;
        for (int i = 0; i < visible; i++) {
            EmojiData.ShortcodeEntry entry = mEntries.get(mScrollOffset + i);
            int w = font.getStringWidth(entry.sequence + " :" + entry.shortcode + ":");
            if (w > maxWidth) {
                maxWidth = w;
            }
        }
        final boolean hasScrollbar = total > visible;
        final int boxWidth = maxWidth + PADDING * 2 + (hasScrollbar ? 6 : 2);
        final int boxHeight = visible * ROW_HEIGHT + PADDING * 2;

        // Anchor horizontally at the ':' position in the input field
        String text = inputField.getText();
        int prefixEnd = Math.max(0, Math.min(mColonIndex, text.length()));
        int anchorX = inputField.x + font.getStringWidth(text.substring(0, prefixEnd));
        int left = Math.max(4, Math.min(anchorX, screenWidth - boxWidth - 4));
        int bottom = inputField.y - 4;
        int top = Math.max(4, bottom - boxHeight);

        mBoxLeft = left;
        mBoxTop = top;
        mBoxRight = left + boxWidth;
        mBoxBottom = top + boxHeight;

        // Hover updates selection for immediate visual feedback
        if (isInside(mouseX, mouseY)) {
            int hoverIdx = mScrollOffset + (mouseY - (top + PADDING)) / ROW_HEIGHT;
            if (hoverIdx >= mScrollOffset && hoverIdx < mScrollOffset + visible) {
                mSelected = hoverIdx;
            }
        }

        GlStateManager.disableDepth();
        // Border & translucent dark background matching Modern UI palette
        Gui.drawRect(mBoxLeft - 1, mBoxTop - 1, mBoxRight + 1, mBoxBottom + 1, 0xCC6EA8D8);
        Gui.drawRect(mBoxLeft, mBoxTop, mBoxRight, mBoxBottom, 0xE6101218);

        int contentRight = mBoxRight - (hasScrollbar ? 5 : 1);
        for (int i = 0; i < visible; i++) {
            int idx = mScrollOffset + i;
            int rowY = mBoxTop + PADDING + i * ROW_HEIGHT;
            boolean selected = (idx == mSelected);
            if (selected) {
                Gui.drawRect(mBoxLeft + 1, rowY, contentRight, rowY + ROW_HEIGHT, 0x6680B8E8);
            }
            EmojiData.ShortcodeEntry entry = mEntries.get(idx);
            String label = entry.sequence + " :" + entry.shortcode + ":";
            font.drawStringWithShadow(label, mBoxLeft + PADDING, rowY + 2, selected ? 0xFFFFFFFF : 0xFFD0D4DC);
        }

        if (hasScrollbar) {
            int trackTop = mBoxTop + PADDING;
            int trackHeight = visible * ROW_HEIGHT;
            int thumbHeight = Math.max(10, trackHeight * visible / total);
            int maxScroll = total - visible;
            int thumbY = trackTop + (trackHeight - thumbHeight) * mScrollOffset / maxScroll;
            Gui.drawRect(mBoxRight - 3, trackTop, mBoxRight - 1, trackTop + trackHeight, 0x33FFFFFF);
            Gui.drawRect(mBoxRight - 3, thumbY, mBoxRight - 1, thumbY + thumbHeight, 0xAAFFFFFF);
        }
        GlStateManager.enableDepth();
    }
}
