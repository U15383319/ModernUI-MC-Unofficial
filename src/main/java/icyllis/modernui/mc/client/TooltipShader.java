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
import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * The GLSL 1.20 program that draws the rounded tooltip background, border and shadow
 * in a single pass, using a signed distance field of the rounded rectangle.
 */
final class TooltipShader {

    private static final String VERT = "/assets/modernui/shaders/tooltip.vsh";
    private static final String FRAG = "/assets/modernui/shaders/tooltip.fsh";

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
            ContextCapabilities caps = GLContext.getCapabilities();
            if (!OpenGlHelper.shadersSupported || !caps.OpenGL20) {
                throw new IllegalStateException("OpenGL 2.0 is not supported");
            }
            int vert = compile(GL20.GL_VERTEX_SHADER, read(VERT));
            int frag;
            try {
                frag = compile(GL20.GL_FRAGMENT_SHADER, read(FRAG));
            } catch (RuntimeException e) {
                GL20.glDeleteShader(vert);
                throw e;
            }
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vert);
            GL20.glAttachShader(program, frag);
            GL20.glLinkProgram(program);
            GL20.glDetachShader(program, vert);
            GL20.glDetachShader(program, frag);
            GL20.glDeleteShader(vert);
            GL20.glDeleteShader(frag);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                String log = GL20.glGetProgramInfoLog(program, 8192);
                GL20.glDeleteProgram(program);
                throw new IllegalStateException("Failed to link tooltip program: " + log);
            }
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

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Failed to compile tooltip shader: " + log);
        }
        return shader;
    }

    private static String read(String path) throws IOException {
        try (InputStream stream = TooltipShader.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing resource " + path);
            }
            return IOUtils.toString(stream, StandardCharsets.UTF_8);
        }
    }
}
