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

package icyllis.modernui.mc;

import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.mc.lwjgl3ify.ui.KeyMapper;
import icyllis.modernui.view.KeyEvent;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;

/**
 * Base Minecraft 1.7.10 screen that hosts a Modern UI {@link Fragment}.
 *
 * @see MenuScreen
 */
public class SimpleScreen extends GuiScreen implements MuiScreen {

    private final UIManager mHost;
    @Nullable
    private final GuiScreen mPrevious;
    private final Fragment mFragment;
    @Nullable
    private final ScreenCallback mCallback;
    @Nullable
    private final CharSequence mTitle;

    public SimpleScreen(@Nonnull Fragment fragment, @Nullable ScreenCallback callback,
                        @Nullable GuiScreen previous, @Nullable CharSequence title) {
        mHost = UIManager.getInstance();
        mPrevious = previous;
        mFragment = Objects.requireNonNull(fragment);
        mCallback = callback != null ? callback :
                fragment instanceof ScreenCallback cbk ? cbk : null;
        mTitle = title;
    }

    @Nullable
    public CharSequence getTitle() {
        return mTitle;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        mHost.initScreen(this);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        mHost.removed(this);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ScreenCallback callback = getCallback();
        if (callback == null || callback.hasDefaultBackground()) {
            if (mc.theWorld != null) {
                drawDefaultBackground();
            } else {
                drawRect(0, 0, width, height, 0xFF191A1C);
            }
        }
        mHost.render(mouseX, mouseY, partialTicks);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        ScreenCallback callback = getCallback();
        return callback == null || callback.isPauseScreen();
    }

    @Nonnull
    @Override
    public GuiScreen self() {
        return this;
    }

    @Nonnull
    @Override
    public Fragment getFragment() {
        return mFragment;
    }

    @Nullable
    @Override
    public ScreenCallback getCallback() {
        return mCallback;
    }

    @Nullable
    @Override
    public GuiScreen getPreviousScreen() {
        return mPrevious;
    }

    @Override
    public boolean isMenuScreen() {
        return false;
    }

    @Override
    public void onBackPressed() {
        mHost.getOnBackPressedDispatcher().onBackPressed();
    }

    @Override
    public void handleMouseInput() {
        final float x = Mouse.getEventX();
        final float y = mc.displayHeight - Mouse.getEventY() - 1;
        final int button = Mouse.getEventButton();
        final int wheel = Mouse.getEventDWheel();
        final int mods = getModifiers();
        if (button != -1) {
            mHost.onMouseButton(x, y, button, Mouse.getEventButtonState(), mods);
        } else if (wheel != 0) {
            float amount = Math.signum(wheel);
            if ((mods & KeyEvent.META_SHIFT_ON) != 0) {
                mHost.onScroll(x, y, amount, 0, mods);
            } else {
                mHost.onScroll(x, y, 0, amount, mods);
            }
        } else {
            mHost.onCursorMove(x, y);
        }
    }

    @Override
    public void handleKeyboardInput() {
        final int key = Keyboard.getEventKey();
        final char ch = Keyboard.getEventCharacter();
        final boolean down = Keyboard.getEventKeyState();
        final int mods = getModifiers();
        if (key != Keyboard.KEY_NONE) {
            int glfwKey = KeyMapper.toGlfw(key);
            mHost.onPreKeyInput(glfwKey, key, down, Keyboard.isRepeatEvent(), mods);
            mHost.onKey(glfwKey, key, down, Keyboard.isRepeatEvent(), mods);
        }
        if ((down || key == Keyboard.KEY_NONE) && ch >= ' ') {
            mHost.onCharTyped(ch);
        }
        mc.func_152348_aa();
    }

    /**
     * Feeds a synthetic mouse event, used by the development self test.
     */
    public void injectMouse(float x, float y, int button, boolean pressed) {
        mHost.onCursorMove(x, y);
        if (button >= 0) {
            mHost.onMouseButton(x, y, button, pressed, 0);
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
        if (lwjglKey != Keyboard.KEY_NONE) {
            int key = KeyMapper.toGlfw(lwjglKey);
            mHost.onKey(key, lwjglKey, true, false, mods);
            mHost.onKey(key, lwjglKey, false, false, mods);
        }
        if (ch >= ' ') {
            mHost.onCharTyped(ch);
        }
    }

    public static int getModifiers() {
        int mods = 0;
        if (isShiftKeyDown()) {
            mods |= KeyEvent.META_SHIFT_ON;
        }
        if (isCtrlKeyDown()) {
            mods |= KeyEvent.META_CTRL_ON;
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU)) {
            mods |= KeyEvent.META_ALT_ON;
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_LMETA) || Keyboard.isKeyDown(Keyboard.KEY_RMETA)) {
            mods |= KeyEvent.META_SUPER_ON;
        }
        return mods;
    }
}
