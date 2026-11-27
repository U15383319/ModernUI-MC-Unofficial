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

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.input.Keyboard.*;

/**
 * Maps LWJGL 2 key codes (used by Minecraft 1.12.2) to GLFW key codes (used by the framework).
 */
public final class KeyMapper {

    private static final int[] TABLE = new int[256];

    static {
        java.util.Arrays.fill(TABLE, GLFW_KEY_UNKNOWN);
        int[][] pairs = {
                {KEY_ESCAPE, GLFW_KEY_ESCAPE},
                {KEY_1, GLFW_KEY_1}, {KEY_2, GLFW_KEY_2}, {KEY_3, GLFW_KEY_3}, {KEY_4, GLFW_KEY_4},
                {KEY_5, GLFW_KEY_5}, {KEY_6, GLFW_KEY_6}, {KEY_7, GLFW_KEY_7}, {KEY_8, GLFW_KEY_8},
                {KEY_9, GLFW_KEY_9}, {KEY_0, GLFW_KEY_0},
                {KEY_MINUS, GLFW_KEY_MINUS}, {KEY_EQUALS, GLFW_KEY_EQUAL},
                {KEY_BACK, GLFW_KEY_BACKSPACE}, {KEY_TAB, GLFW_KEY_TAB},
                {KEY_Q, GLFW_KEY_Q}, {KEY_W, GLFW_KEY_W}, {KEY_E, GLFW_KEY_E}, {KEY_R, GLFW_KEY_R},
                {KEY_T, GLFW_KEY_T}, {KEY_Y, GLFW_KEY_Y}, {KEY_U, GLFW_KEY_U}, {KEY_I, GLFW_KEY_I},
                {KEY_O, GLFW_KEY_O}, {KEY_P, GLFW_KEY_P},
                {KEY_LBRACKET, GLFW_KEY_LEFT_BRACKET}, {KEY_RBRACKET, GLFW_KEY_RIGHT_BRACKET},
                {KEY_RETURN, GLFW_KEY_ENTER}, {KEY_LCONTROL, GLFW_KEY_LEFT_CONTROL},
                {KEY_A, GLFW_KEY_A}, {KEY_S, GLFW_KEY_S}, {KEY_D, GLFW_KEY_D}, {KEY_F, GLFW_KEY_F},
                {KEY_G, GLFW_KEY_G}, {KEY_H, GLFW_KEY_H}, {KEY_J, GLFW_KEY_J}, {KEY_K, GLFW_KEY_K},
                {KEY_L, GLFW_KEY_L},
                {KEY_SEMICOLON, GLFW_KEY_SEMICOLON}, {KEY_APOSTROPHE, GLFW_KEY_APOSTROPHE},
                {KEY_GRAVE, GLFW_KEY_GRAVE_ACCENT}, {KEY_LSHIFT, GLFW_KEY_LEFT_SHIFT},
                {KEY_BACKSLASH, GLFW_KEY_BACKSLASH},
                {KEY_Z, GLFW_KEY_Z}, {KEY_X, GLFW_KEY_X}, {KEY_C, GLFW_KEY_C}, {KEY_V, GLFW_KEY_V},
                {KEY_B, GLFW_KEY_B}, {KEY_N, GLFW_KEY_N}, {KEY_M, GLFW_KEY_M},
                {KEY_COMMA, GLFW_KEY_COMMA}, {KEY_PERIOD, GLFW_KEY_PERIOD}, {KEY_SLASH, GLFW_KEY_SLASH},
                {KEY_RSHIFT, GLFW_KEY_RIGHT_SHIFT}, {KEY_MULTIPLY, GLFW_KEY_KP_MULTIPLY},
                {KEY_LMENU, GLFW_KEY_LEFT_ALT}, {KEY_SPACE, GLFW_KEY_SPACE},
                {KEY_CAPITAL, GLFW_KEY_CAPS_LOCK},
                {KEY_F1, GLFW_KEY_F1}, {KEY_F2, GLFW_KEY_F2}, {KEY_F3, GLFW_KEY_F3}, {KEY_F4, GLFW_KEY_F4},
                {KEY_F5, GLFW_KEY_F5}, {KEY_F6, GLFW_KEY_F6}, {KEY_F7, GLFW_KEY_F7}, {KEY_F8, GLFW_KEY_F8},
                {KEY_F9, GLFW_KEY_F9}, {KEY_F10, GLFW_KEY_F10}, {KEY_F11, GLFW_KEY_F11},
                {KEY_F12, GLFW_KEY_F12},
                {KEY_NUMLOCK, GLFW_KEY_NUM_LOCK}, {KEY_SCROLL, GLFW_KEY_SCROLL_LOCK},
                {KEY_NUMPAD7, GLFW_KEY_KP_7}, {KEY_NUMPAD8, GLFW_KEY_KP_8}, {KEY_NUMPAD9, GLFW_KEY_KP_9},
                {KEY_SUBTRACT, GLFW_KEY_KP_SUBTRACT},
                {KEY_NUMPAD4, GLFW_KEY_KP_4}, {KEY_NUMPAD5, GLFW_KEY_KP_5}, {KEY_NUMPAD6, GLFW_KEY_KP_6},
                {KEY_ADD, GLFW_KEY_KP_ADD},
                {KEY_NUMPAD1, GLFW_KEY_KP_1}, {KEY_NUMPAD2, GLFW_KEY_KP_2}, {KEY_NUMPAD3, GLFW_KEY_KP_3},
                {KEY_NUMPAD0, GLFW_KEY_KP_0}, {KEY_DECIMAL, GLFW_KEY_KP_DECIMAL},
                {KEY_NUMPADENTER, GLFW_KEY_KP_ENTER}, {KEY_RCONTROL, GLFW_KEY_RIGHT_CONTROL},
                {KEY_DIVIDE, GLFW_KEY_KP_DIVIDE}, {KEY_RMENU, GLFW_KEY_RIGHT_ALT},
                {KEY_PAUSE, GLFW_KEY_PAUSE},
                {KEY_HOME, GLFW_KEY_HOME}, {KEY_UP, GLFW_KEY_UP}, {KEY_PRIOR, GLFW_KEY_PAGE_UP},
                {KEY_LEFT, GLFW_KEY_LEFT}, {KEY_RIGHT, GLFW_KEY_RIGHT}, {KEY_END, GLFW_KEY_END},
                {KEY_DOWN, GLFW_KEY_DOWN}, {KEY_NEXT, GLFW_KEY_PAGE_DOWN},
                {KEY_INSERT, GLFW_KEY_INSERT}, {KEY_DELETE, GLFW_KEY_DELETE},
                {KEY_LMETA, GLFW_KEY_LEFT_SUPER}, {KEY_RMETA, GLFW_KEY_RIGHT_SUPER},
        };
        for (int[] pair : pairs) {
            TABLE[pair[0]] = pair[1];
        }
    }

    private KeyMapper() {
    }

    public static int toGlfw(int lwjglKey) {
        if (lwjglKey >= 0 && lwjglKey < TABLE.length) {
            return TABLE[lwjglKey];
        }
        return GLFW_KEY_UNKNOWN;
    }
}
