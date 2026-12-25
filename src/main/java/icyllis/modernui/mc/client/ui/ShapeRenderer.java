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

package icyllis.modernui.mc.client.ui;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.GLShaderUtil;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Draws anti-aliased rounded rectangles and circles with a signed distance field shader.
 */
public final class ShapeRenderer {

    private static int sProgram;
    private static boolean sFailed;
    private static int uShape;
    private static int uColor;

    private ShapeRenderer() {
    }

    private static int getProgram() {
        if (sProgram != 0 || sFailed) {
            return sProgram;
        }
        try {
            int program = GLShaderUtil.createProgram(
                    "/assets/modernui/shaders/shape.vsh", "/assets/modernui/shaders/shape.fsh");
            uShape = GL20.glGetUniformLocation(program, "u_Shape");
            uColor = GL20.glGetUniformLocation(program, "u_Color");
            sProgram = program;
        } catch (Throwable t) {
            sFailed = true;
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to create shape shader, fallback to rectangles", t);
        }
        return sProgram;
    }

    public static void roundRect(float left, float top, float right, float bottom, float radius, int color) {
        draw(left, top, right, bottom, radius, 0, color);
    }

    public static void roundRectStroke(float left, float top, float right, float bottom, float radius,
                                       float strokeWidth, int color) {
        draw(left, top, right, bottom, radius, Math.max(strokeWidth, 0.0001f), color);
    }

    public static void circle(float cx, float cy, float radius, int color) {
        draw(cx - radius, cy - radius, cx + radius, cy + radius, radius, 0, color);
    }

    public static void rect(float left, float top, float right, float bottom, int color) {
        if ((color >>> 24) == 0 || right <= left || bottom <= top) {
            return;
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator tess = Tessellator.instance;
        int a = color >>> 24, r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF;
        tess.startDrawingQuads();
        tess.setColorRGBA(r, g, b, a);
        tess.addVertex(left, bottom, 0.0);
        tess.addVertex(right, bottom, 0.0);
        tess.addVertex(right, top, 0.0);
        tess.addVertex(left, top, 0.0);
        tess.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void draw(float left, float top, float right, float bottom,
                             float radius, float stroke, int color) {
        if ((color >>> 24) == 0 || right <= left || bottom <= top) {
            return;
        }
        final int program = getProgram();
        if (program == 0) {
            if (stroke > 0) {
                rect(left, top, right, top + stroke, color);
                rect(left, bottom - stroke, right, bottom, color);
                rect(left, top + stroke, left + stroke, bottom - stroke, color);
                rect(right - stroke, top + stroke, right, bottom - stroke, color);
            } else {
                rect(left, top, right, bottom, color);
            }
            return;
        }
        float halfWidth = (right - left) / 2f;
        float halfHeight = (bottom - top) / 2f;
        radius = Math.min(radius, Math.min(halfWidth, halfHeight));

        final int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL20.glUseProgram(program);
        GL20.glUniform4f(uShape, halfWidth, halfHeight, radius, stroke);
        GL20.glUniform4f(uColor, (color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f,
                (color & 0xFF) / 255f, (color >>> 24) / 255f);

        GL11.glPushMatrix();
        GL11.glTranslatef(left + halfWidth, top + halfHeight, 0.0f);
        float ex = halfWidth + 1;
        float ey = halfHeight + 1;
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertex(-ex, ey, 0.0);
        tess.addVertex(ex, ey, 0.0);
        tess.addVertex(ex, -ey, 0.0);
        tess.addVertex(-ex, -ey, 0.0);
        tess.draw();
        GL11.glPopMatrix();

        GL20.glUseProgram(prevProgram);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    public static int alpha(int color, float alpha) {
        int a = Math.round((color >>> 24) * Math.max(0, Math.min(alpha, 1)));
        return (color & 0xFFFFFF) | (a << 24);
    }
}
