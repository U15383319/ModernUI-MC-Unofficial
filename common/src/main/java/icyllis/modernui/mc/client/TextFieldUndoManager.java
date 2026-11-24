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

import javax.annotation.Nullable;
import java.util.ArrayDeque;

/**
 * A simple undo/redo history for a single-line text field. Each operation stores
 * the whole text before and after the change, which is cheap for short text fields.
 * Continuous typing is merged into one operation.
 */
public final class TextFieldUndoManager {

    private static final int MAX_HISTORY = 100;
    // typing that happens within this period after the previous one is merged
    private static final long MERGE_WINDOW_MILLIS = 1000;

    public static final class Edit {

        final String oldText;
        final int oldCursor;
        String newText;
        int newCursor;
        boolean insert;
        long time;

        Edit(String oldText, int oldCursor, String newText, int newCursor, boolean insert, long time) {
            this.oldText = oldText;
            this.oldCursor = oldCursor;
            this.newText = newText;
            this.newCursor = newCursor;
            this.insert = insert;
            this.time = time;
        }

        public String getOldText() {
            return oldText;
        }

        public int getOldCursor() {
            return oldCursor;
        }

        public String getNewText() {
            return newText;
        }

        public int getNewCursor() {
            return newCursor;
        }
    }

    private final ArrayDeque<Edit> mUndoStack = new ArrayDeque<>();
    private final ArrayDeque<Edit> mRedoStack = new ArrayDeque<>();

    private boolean mInUndo;

    public boolean isInUndo() {
        return mInUndo;
    }

    public void setInUndo(boolean inUndo) {
        mInUndo = inUndo;
    }

    /**
     * Records a text change.
     */
    public void record(String oldText, int oldCursor, String newText, int newCursor) {
        if (mInUndo || oldText.equals(newText)) {
            return;
        }
        final long now = System.currentTimeMillis();
        // a single insertion without removing anything, typing
        final boolean insert = newText.length() > oldText.length() &&
                newCursor > 0 && newCursor <= newText.length() &&
                isPureInsertion(oldText, newText, newCursor);
        final Edit last = mUndoStack.peekLast();
        if (insert && last != null && last.insert &&
                now - last.time <= MERGE_WINDOW_MILLIS &&
                last.newText.equals(oldText) && last.newCursor == oldCursor &&
                !endsWithWhitespace(oldText, oldCursor)) {
            last.newText = newText;
            last.newCursor = newCursor;
            last.time = now;
        } else {
            mUndoStack.addLast(new Edit(oldText, oldCursor, newText, newCursor, insert, now));
            if (mUndoStack.size() > MAX_HISTORY) {
                mUndoStack.removeFirst();
            }
        }
        mRedoStack.clear();
    }

    private static boolean isPureInsertion(String oldText, String newText, int newCursor) {
        int inserted = newText.length() - oldText.length();
        int start = newCursor - inserted;
        return start >= 0 &&
                newText.regionMatches(0, oldText, 0, start) &&
                newText.regionMatches(newCursor, oldText, start, oldText.length() - start);
    }

    private static boolean endsWithWhitespace(String text, int cursor) {
        return cursor > 0 && cursor <= text.length() && Character.isWhitespace(text.charAt(cursor - 1));
    }

    /**
     * Pops an operation to undo, the caller applies its old state.
     */
    @Nullable
    public Edit undo() {
        Edit edit = mUndoStack.pollLast();
        if (edit != null) {
            mRedoStack.addLast(edit);
        }
        return edit;
    }

    /**
     * Pops an operation to redo, the caller applies its new state.
     */
    @Nullable
    public Edit redo() {
        Edit edit = mRedoStack.pollLast();
        if (edit != null) {
            // don't merge redone typing with later typing
            edit.time = 0;
            mUndoStack.addLast(edit);
        }
        return edit;
    }

    public void clear() {
        mUndoStack.clear();
        mRedoStack.clear();
    }
}
