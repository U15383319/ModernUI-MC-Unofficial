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

import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Helpers to create GLSL programs from shader sources in the mod jar.
 */
public final class GLShaderUtil {

    private GLShaderUtil() {
    }

    /**
     * Creates a program from vertex and fragment shader resources.
     *
     * @throws IllegalStateException if not supported or failed to compile/link
     */
    public static int createProgram(@Nonnull String vertPath, @Nonnull String fragPath) throws IOException {
        if (!OpenGlHelper.shadersSupported || !GLContext.getCapabilities().OpenGL20) {
            throw new IllegalStateException("OpenGL 2.0 is not supported");
        }
        int vert = compile(GL20.GL_VERTEX_SHADER, read(vertPath));
        int frag;
        try {
            frag = compile(GL20.GL_FRAGMENT_SHADER, read(fragPath));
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
            throw new IllegalStateException("Failed to link program " + fragPath + ": " + log);
        }
        return program;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Failed to compile shader: " + log);
        }
        return shader;
    }

    @Nonnull
    private static String read(@Nonnull String path) throws IOException {
        try (InputStream stream = GLShaderUtil.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing resource " + path);
            }
            return IOUtils.toString(stream, StandardCharsets.UTF_8);
        }
    }
}
