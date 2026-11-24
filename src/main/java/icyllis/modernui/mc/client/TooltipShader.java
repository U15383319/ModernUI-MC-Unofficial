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

import icyllis.modernui.mc.ModernUI;
import org.lwjgl.opengl.GL20;

/**
 * The GLSL 1.20 program that draws the rounded tooltip background, border and shadow
 * in a single pass, using a signed distance field of the rounded rectangle.
 */
final class TooltipShader {

    private static int sProgram;
    // true if failed to create, then never try again
    private static boolean sFailed;

    static int uPushData0;
    static int uPushData1;
    static int uPushData2;
    static int uPushData3;
    static int uPushData4;
    static int uPushData5;

    private TooltipShader() {
    }

    /**
     * @return the program, or 0 if not supported
     */
    static int getProgram() {
        if (sProgram != 0 || sFailed) {
            return sProgram;
        }
        try {
            int program = GLShaderUtil.createProgram(
                    "/assets/modernui/shaders/tooltip.vsh", "/assets/modernui/shaders/tooltip.fsh");
            uPushData0 = GL20.glGetUniformLocation(program, "u_PushData0");
            uPushData1 = GL20.glGetUniformLocation(program, "u_PushData1");
            uPushData2 = GL20.glGetUniformLocation(program, "u_PushData2");
            uPushData3 = GL20.glGetUniformLocation(program, "u_PushData3");
            uPushData4 = GL20.glGetUniformLocation(program, "u_PushData4");
            uPushData5 = GL20.glGetUniformLocation(program, "u_PushData5");
            sProgram = program;
        } catch (Throwable t) {
            sFailed = true;
            ModernUI.LOGGER.error(ModernUI.MARKER,
                    "Failed to create rounded tooltip shader, fallback to rectangular tooltip", t);
        }
        return sProgram;
    }
}
