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

package icyllis.modernui.mc.cleanroom.ui;

import icyllis.modernui.core.Context;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.View;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * A Minecraft screen that shows views of the Modern UI framework, and forwards input to them.
 */
public class MuiScreen extends GuiScreen {

    @Nullable
    private final GuiScreen mPrevious;
    private final Function<Context, View> mContent;
    @Nullable
    private final Runnable mOnClosed;
    private boolean mOpened;

    /**
     * @param previous the screen to return to when closed
     * @param content  creates the content view on the UI thread
     */
    public MuiScreen(@Nullable GuiScreen previous, @Nonnull Function<Context, View> content) {
        this(previous, content, null);
    }

    /**
     * @param onClosed called on the main thread after the screen is closed, and after the views
     *                 have lost focus (e.g. pending text input is committed)
     */
    public MuiScreen(@Nullable GuiScreen previous, @Nonnull Function<Context, View> content,
                     @Nullable Runnable onClosed) {
        mPrevious = previous;
        mContent = content;
        mOnClosed = onClosed;
    }

    @Nullable
    public GuiScreen getPreviousScreen() {
        return mPrevious;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        UIManager manager = UIManager.getInstance();
        if (!mOpened && manager != null) {
            mOpened = true;
            manager.onScreenOpened(this, mContent);
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        // the content is created again if this screen is shown again (e.g. back from a sub screen)
        mOpened = false;
        UIManager manager = UIManager.getInstance();
        if (manager != null) {
            manager.onScreenClosed(this, mOnClosed);
        } else if (mOnClosed != null) {
            mOnClosed.run();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // the same background as the native settings center; without a world, Minecraft doesn't
        // clear the framebuffer, so it must be filled
        if (mc.world != null) {
            drawDefaultBackground();
        } else {
            drawRect(0, 0, width, height, 0xFF191A1C);
        }
        UIManager manager = UIManager.getInstance();
        if (manager != null) {
            manager.render(true);
        }
    }

    @Override
    public void handleMouseInput() {
        UIManager manager = UIManager.getInstance();
        if (manager == null) {
            return;
        }
        final float x = Mouse.getEventX();
        final float y = mc.displayHeight - Mouse.getEventY() - 1;
        final int button = Mouse.getEventButton();
        final int wheel = Mouse.getEventDWheel();
        if (button != -1) {
            manager.onMouseButton(x, y, button, Mouse.getEventButtonState(), getModifiers());
        } else if (wheel != 0) {
            manager.onScroll(x, y, Math.signum(wheel), getModifiers());
        } else {
            manager.onCursorMove(x, y);
        }
    }

    /**
     * Feeds a synthetic mouse event, used by the development self test.
     */
    public void injectMouse(float x, float y, int button, boolean pressed) {
        UIManager manager = UIManager.getInstance();
        if (manager != null) {
            manager.onCursorMove(x, y);
            if (button >= 0) {
                manager.onMouseButton(x, y, button, pressed, 0);
            }
        }
    }

    /**
     * Feeds a synthetic key event, used by the development self test.
     */
    public void injectKey(int lwjglKey, char ch) {
        injectKey(lwjglKey, ch, 0);
    }

    /**
     * Feeds a synthetic key event with modifiers ({@link KeyEvent#META_CTRL_ON} etc.).
     */
    public void injectKey(int lwjglKey, char ch, int mods) {
        UIManager manager = UIManager.getInstance();
        if (manager != null) {
            if (lwjglKey != Keyboard.KEY_NONE) {
                int key = KeyMapper.toGlfw(lwjglKey);
                manager.onKey(key, lwjglKey, true, false, mods);
                manager.onKey(key, lwjglKey, false, false, mods);
            }
            if (ch >= ' ') {
                manager.onCharTyped(ch);
            }
        }
    }

    @Override
    public void handleKeyboardInput() {
        UIManager manager = UIManager.getInstance();
        if (manager == null) {
            if (Keyboard.getEventKeyState() && Keyboard.getEventKey() == Keyboard.KEY_ESCAPE) {
                mc.displayGuiScreen(mPrevious);
            }
            return;
        }
        final int key = Keyboard.getEventKey();
        final char ch = Keyboard.getEventCharacter();
        final boolean down = Keyboard.getEventKeyState();
        if (key != Keyboard.KEY_NONE) {
            manager.onKey(KeyMapper.toGlfw(key), key, down, Keyboard.isRepeatEvent(), getModifiers());
        }
        if ((down || key == Keyboard.KEY_NONE) && ch >= ' ') {
            manager.onCharTyped(ch);
        }
        mc.dispatchKeypresses();
    }

    private static int getModifiers() {
        int mods = 0;
        if (isShiftKeyDown()) {
            mods |= KeyEvent.META_SHIFT_ON;
        }
        if (isCtrlKeyDown()) {
            mods |= KeyEvent.META_CTRL_ON;
        }
        if (isAltKeyDown()) {
            mods |= KeyEvent.META_ALT_ON;
        }
        return mods;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
