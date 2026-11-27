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
import icyllis.modernui.mc.cleanroom.ui.KeyMapper;
import icyllis.modernui.view.KeyEvent;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Container;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.util.Objects;

/**
 * Container screen that hosts a Modern UI {@link Fragment} alongside a Minecraft 1.12.2 {@link Container}.
 *
 * @param <T> the container type
 * @see SimpleScreen
 */
public class MenuScreen<T extends Container> extends GuiContainer implements MuiScreen {

    private final UIManager mHost;
    private final Fragment mFragment;
    @Nullable
    private final ScreenCallback mCallback;

    public MenuScreen(@Nonnull Fragment fragment, @Nullable ScreenCallback callback, @Nonnull T container) {
        super(container);
        mHost = UIManager.getInstance();
        mFragment = Objects.requireNonNull(fragment);
        mCallback = callback != null ? callback :
                fragment instanceof ScreenCallback cbk ? cbk : null;
    }

    @SuppressWarnings("unchecked")
    @Nonnull
    public T getContainer() {
        return (T) inventorySlots;
    }

    @Override
    public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);
        mHost.initScreen(this);
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        Keyboard.enableRepeatEvents(false);
        mHost.removed(this);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        // Modern UI views draw the container background
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ScreenCallback callback = getCallback();
        if (callback == null || callback.hasDefaultBackground()) {
            drawDefaultBackground();
        }
        mHost.render(mouseX, mouseY, partialTicks);
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    @Override
    public boolean doesGuiPauseGame() {
        ScreenCallback callback = getCallback();
        return callback != null && callback.isPauseScreen();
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
        return null;
    }

    @Override
    public boolean isMenuScreen() {
        return true;
    }

    @Override
    public void onBackPressed() {
        mHost.getOnBackPressedDispatcher().onBackPressed();
    }

    @Override
    public void handleMouseInput() throws IOException {
        final float x = Mouse.getEventX();
        final float y = mc.displayHeight - Mouse.getEventY() - 1;
        final int button = Mouse.getEventButton();
        final int wheel = Mouse.getEventDWheel();
        final int mods = SimpleScreen.getModifiers();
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
        super.handleMouseInput();
    }

    @Override
    public void handleKeyboardInput() throws IOException {
        final int key = Keyboard.getEventKey();
        final char ch = Keyboard.getEventCharacter();
        final boolean down = Keyboard.getEventKeyState();
        final int mods = SimpleScreen.getModifiers();
        if (key != Keyboard.KEY_NONE) {
            int glfwKey = KeyMapper.toGlfw(key);
            mHost.onPreKeyInput(glfwKey, key, down, Keyboard.isRepeatEvent(), mods);
            mHost.onKey(glfwKey, key, down, Keyboard.isRepeatEvent(), mods);
        }
        if ((down || key == Keyboard.KEY_NONE) && ch >= ' ') {
            mHost.onCharTyped(ch);
        }
        if (!mHost.isEditingText()) {
            // allow container hotbar/drop keys, while ESC/inventory close goes through UIManager back dispatcher
            if (key != Keyboard.KEY_ESCAPE && key != mc.gameSettings.keyBindInventory.getKeyCode()) {
                super.handleKeyboardInput();
            } else {
                mc.dispatchKeypresses();
            }
        } else {
            mc.dispatchKeypresses();
        }
    }
}
