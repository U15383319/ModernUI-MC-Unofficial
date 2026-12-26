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

package icyllis.modernui.mc.text;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.GLShaderUtil;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

/**
 * Manages the GLSL 1.20 SDF text fill and stroke shaders for LWJGL3ify 1.7.10.
 */
@Lwjgl3Aware
final class ModernTextShader {

    private static int sFillProgram;
    private static int sFillTextureLoc;
    private static int sFillLightmapLoc;
    private static int sFillLightmapEnabledLoc;
    private static int sFillFogEnabledLoc;
    private static boolean sFillFailed;

    private static int sStrokeProgram;
    private static int sStrokeTextureLoc;
    private static int sStrokeLightmapLoc;
    private static int sStrokeTexelSizeLoc;
    private static int sStrokeLightmapEnabledLoc;
    private static int sStrokeFogEnabledLoc;
    private static boolean sStrokeFailed;

    private ModernTextShader() {
    }

    static boolean isFillAvailable() {
        return getFillProgram() != 0;
    }

    static boolean isStrokeAvailable() {
        return getStrokeProgram() != 0;
    }

    private static int getFillProgram() {
        if (sFillProgram != 0 || sFillFailed) {
            return sFillProgram;
        }
        try {
            int p = GLShaderUtil.createProgram(
                    "/assets/modernui/shaders/text_sdf.vsh",
                    "/assets/modernui/shaders/text_sdf_fill.fsh");
            sFillTextureLoc = GL20.glGetUniformLocation(p, "u_Texture");
            sFillLightmapLoc = GL20.glGetUniformLocation(p, "u_Lightmap");
            sFillLightmapEnabledLoc = GL20.glGetUniformLocation(p, "u_LightmapEnabled");
            sFillFogEnabledLoc = GL20.glGetUniformLocation(p, "u_FogEnabled");
            sFillProgram = p;
        } catch (Throwable t) {
            sFillFailed = true;
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to compile SDF fill text shader", t);
        }
        return sFillProgram;
    }

    private static int getStrokeProgram() {
        if (sStrokeProgram != 0 || sStrokeFailed) {
            return sStrokeProgram;
        }
        try {
            int p = GLShaderUtil.createProgram(
                    "/assets/modernui/shaders/text_sdf.vsh",
                    "/assets/modernui/shaders/text_sdf_stroke.fsh");
            sStrokeTextureLoc = GL20.glGetUniformLocation(p, "u_Texture");
            sStrokeLightmapLoc = GL20.glGetUniformLocation(p, "u_Lightmap");
            sStrokeTexelSizeLoc = GL20.glGetUniformLocation(p, "u_TexelSize");
            sStrokeLightmapEnabledLoc = GL20.glGetUniformLocation(p, "u_LightmapEnabled");
            sStrokeFogEnabledLoc = GL20.glGetUniformLocation(p, "u_FogEnabled");
            sStrokeProgram = p;
        } catch (Throwable t) {
            sStrokeFailed = true;
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to compile SDF stroke text shader", t);
        }
        return sStrokeProgram;
    }

    /**
     * Binds the SDF fill shader if available.
     *
     * @return true if the shader was bound
     */
    static boolean useFill() {
        int p = getFillProgram();
        if (p == 0) {
            return false;
        }
        boolean lightmap = isLightmapEnabled();
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GL20.glUseProgram(p);
        if (sFillTextureLoc >= 0) {
            GL20.glUniform1i(sFillTextureLoc, 0);
        }
        if (sFillLightmapLoc >= 0) {
            GL20.glUniform1i(sFillLightmapLoc, 1);
        }
        if (sFillLightmapEnabledLoc >= 0) {
            GL20.glUniform1i(sFillLightmapEnabledLoc, lightmap ? 1 : 0);
        }
        if (sFillFogEnabledLoc >= 0) {
            GL20.glUniform1i(sFillFogEnabledLoc, fog ? 1 : 0);
        }
        return true;
    }

    /**
     * Binds the SDF stroke shader if available.
     *
     * @param atlasWidth  glyph atlas texture width in pixels
     * @param atlasHeight glyph atlas texture height in pixels
     * @return true if the shader was bound
     */
    static boolean useStroke(int atlasWidth, int atlasHeight) {
        int p = getStrokeProgram();
        if (p == 0 || atlasWidth <= 0 || atlasHeight <= 0) {
            return false;
        }
        boolean lightmap = isLightmapEnabled();
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GL20.glUseProgram(p);
        if (sStrokeTextureLoc >= 0) {
            GL20.glUniform1i(sStrokeTextureLoc, 0);
        }
        if (sStrokeLightmapLoc >= 0) {
            GL20.glUniform1i(sStrokeLightmapLoc, 1);
        }
        if (sStrokeTexelSizeLoc >= 0) {
            GL20.glUniform2f(sStrokeTexelSizeLoc, 1.0f / atlasWidth, 1.0f / atlasHeight);
        }
        if (sStrokeLightmapEnabledLoc >= 0) {
            GL20.glUniform1i(sStrokeLightmapEnabledLoc, lightmap ? 1 : 0);
        }
        if (sStrokeFogEnabledLoc >= 0) {
            GL20.glUniform1i(sStrokeFogEnabledLoc, fog ? 1 : 0);
        }
        return true;
    }

    private static boolean isLightmapEnabled() {
        int prevActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean enabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GL13.glActiveTexture(prevActive);
        return enabled;
    }
}
