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
import icyllis.modernui.mc.mixin.AccessShaderGroup;
import icyllis.modernui.mc.mixin.AccessSoundHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.ShaderLinkHelper;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Handles the blur effect and the background color of screens, also the
 * inactive window framerate and volume limits. Client only.
 */
public enum BlurHandler {
    INSTANCE;

    private static final ResourceLocation BLUR_POST_EFFECT =
            new ResourceLocation("shaders/post/modernui_blur.json");
    private static final ResourceLocation RADIAL_BLUR_POST_EFFECT =
            new ResourceLocation("shaders/post/modernui_radial_blur.json");

    public static volatile boolean sBlurEffect;
    public static volatile boolean sBlurWithBackground;
    public static volatile int sBlurRadius;
    public static volatile int sBackgroundDuration;
    public static final int[] sBackgroundColor = new int[4];

    public static volatile int sFramerateInactive;
    public static volatile int sFramerateMinimized;
    public static volatile float sMasterVolumeInactive = 1;
    public static volatile float sMasterVolumeMinimized = 1;

    @Nullable
    public static volatile Predicate<GuiScreen> sShouldBlurScreen;

    private volatile List<Class<?>> mBlacklist = new ArrayList<>();
    private final int[] mBackgroundColor = new int[4];

    private boolean mFadingIn;
    private long mFadeStartMillis;
    private boolean mBlurring;

    @Nullable
    private ShaderGroup mBlurGroup;

    @Nullable
    private ShaderGroup mRadialBlurGroup;

    private float mBlurRadius;
    private boolean mHasScreen;
    private float mVolumeMultiplier = 1;

    public void blur(@Nullable GuiScreen nextScreen) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld == null) {
            mHasScreen = false;
            return;
        }
        boolean hasScreen = nextScreen != null;

        boolean blocked = false;
        if (hasScreen && sBlurEffect) {
            if (ModernUI.areShadersEnabled() || isOpaqueMapScreen(nextScreen)) {
                blocked = true;
            }
            Predicate<GuiScreen> filter = sShouldBlurScreen;
            if (!blocked && filter != null && !filter.test(nextScreen)) {
                blocked = true;
            }
            if (!blocked) {
                final Class<?> t = nextScreen.getClass();
                for (Class<?> c : mBlacklist) {
                    if (c.isAssignableFrom(t)) {
                        blocked = true;
                        break;
                    }
                }
            }
        }

        if (blocked && mBlurring) {
            stopBlur();
            mFadingIn = false;
        }

        if (hasScreen && !mHasScreen) {
            EntityRenderer gr = minecraft.entityRenderer;
            if (!blocked && sBlurEffect && !mBlurring && OpenGlHelper.shadersSupported &&
                    !ModernUI.areShadersEnabled() &&
                    gr.theShaderGroup == null && sBlurRadius >= 1) {
                mBlurring = true;
                if (sBackgroundDuration > 0 && sBlurWithBackground) {
                    mBlurRadius = 1;
                } else {
                    loadBlur();
                    updateRadius(sBlurRadius);
                }
            }
            if (sBackgroundDuration > 0) {
                mFadingIn = true;
                mFadeStartMillis = Minecraft.getSystemTime();
                Arrays.fill(mBackgroundColor, 0);
            } else {
                mFadingIn = false;
                System.arraycopy(sBackgroundColor, 0, mBackgroundColor, 0, 4);
            }
        } else if (!hasScreen) {
            if (mBlurring) {
                stopBlur();
            }
            mFadingIn = false;
        }
        mHasScreen = hasScreen;
    }

    private static boolean isOpaqueMapScreen(@Nonnull GuiScreen screen) {
        String name = screen.getClass().getName();
        return "journeymap.client.ui.fullscreen.Fullscreen".equals(name)
                || "journeymap.client.ui.fullscreen.MapChat".equals(name)
                || "xaero.map.gui.GuiMap".equals(name);
    }

    @Nullable
    private static ShaderGroup loadPostEffect(@Nonnull ResourceLocation location) {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (ShaderLinkHelper.getStaticShaderLinkHelper() == null) {
                ShaderLinkHelper.setNewStaticShaderLinkHelper();
            }
            ShaderGroup group = new ShaderGroup(
                    mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(), location);
            group.createBindFramebuffers(mc.displayWidth, mc.displayHeight);
            mc.entityRenderer.theShaderGroup = group;
            return group;
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to load post shader {}", location, t);
            return null;
        }
    }

    private void loadBlur() {
        if (ModernUI.areShadersEnabled()) {
            return;
        }
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (gr.theShaderGroup == null) {
            mBlurGroup = loadPostEffect(BLUR_POST_EFFECT);
        }
    }

    private void stopBlur() {
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (mBlurGroup != null && gr.theShaderGroup == mBlurGroup) {
            gr.deactivateShader();
        }
        mBlurGroup = null;
        mBlurring = false;
    }

    public boolean toggleRadialBlur() {
        if (!OpenGlHelper.shadersSupported || ModernUI.areShadersEnabled()) {
            return false;
        }
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (mRadialBlurGroup != null && gr.theShaderGroup == mRadialBlurGroup) {
            gr.deactivateShader();
            mRadialBlurGroup = null;
            return false;
        }
        if (mBlurring) {
            stopBlur();
        }
        mRadialBlurGroup = loadPostEffect(RADIAL_BLUR_POST_EFFECT);
        return mRadialBlurGroup != null;
    }

    public boolean isRadialBlurActive() {
        return mRadialBlurGroup != null &&
                Minecraft.getMinecraft().entityRenderer.theShaderGroup == mRadialBlurGroup;
    }

    public void loadBlacklist(@Nullable String[] names) {
        ArrayList<Class<?>> blacklist = new ArrayList<>();
        if (names != null) {
            for (String s : names) {
                if (s == null || s.trim().isEmpty()) {
                    continue;
                }
                try {
                    Class<?> clazz = Class.forName(s.trim(), false, BlurHandler.class.getClassLoader());
                    if (GuiScreen.class.isAssignableFrom(clazz)) {
                        blacklist.add(clazz);
                    } else {
                        ModernUI.LOGGER.warn(ModernUI.MARKER,
                                "Failed to add blur blacklist {}: make sure class is a valid subclass of GuiScreen", s);
                    }
                } catch (ClassNotFoundException | LinkageError e) {
                    ModernUI.LOGGER.warn(ModernUI.MARKER,
                            "Failed to add blur blacklist {}: make sure class name exists", s);
                }
            }
            blacklist.trimToSize();
        }
        mBlacklist = blacklist;
    }

    public void onRenderTick() {
        if (mFadingIn) {
            long elapsed = Minecraft.getSystemTime() - mFadeStartMillis;
            float p = Math.min((float) elapsed / sBackgroundDuration, 1.0f);
            if (mBlurring) {
                updateRadius(Math.max(p * sBlurRadius, 1.0f));
            }
            for (int i = 0; i < 4; i++) {
                mBackgroundColor[i] = ColorUtil.lerpColor(p, 0, sBackgroundColor[i]);
            }
            if (p == 1.0f) {
                mFadingIn = false;
            }
        }
    }

    private void updateRadius(float radius) {
        mBlurRadius = radius;
        ShaderGroup effect = mBlurGroup;
        if (effect == null || effect != Minecraft.getMinecraft().entityRenderer.theShaderGroup) {
            return;
        }
        List<Shader> passes = ((AccessShaderGroup) effect).getListShaders();
        for (Shader s : passes) {
            ShaderUniform uniform = s.getShaderManager().func_147991_a("Progress");
            if (uniform != null) {
                uniform.func_148090_a(radius);
            }
        }
    }

    public void onClientTick() {
        final Minecraft minecraft = Minecraft.getMinecraft();
        float targetVolumeMultiplier;
        if (Display.isActive()) {
            targetVolumeMultiplier = 1;
        } else if (sMasterVolumeMinimized < sMasterVolumeInactive && !Display.isVisible()) {
            targetVolumeMultiplier = sMasterVolumeMinimized;
        } else {
            targetVolumeMultiplier = sMasterVolumeInactive;
        }
        if (mVolumeMultiplier != targetVolumeMultiplier) {
            if (mVolumeMultiplier < targetVolumeMultiplier) {
                mVolumeMultiplier = Math.min(mVolumeMultiplier + 0.5f, targetVolumeMultiplier);
            } else {
                mVolumeMultiplier = Math.max(mVolumeMultiplier - 0.05f, targetVolumeMultiplier);
            }
            float volume = minecraft.gameSettings.getSoundLevel(SoundCategory.MASTER);
            ((AccessSoundHandler) minecraft.getSoundHandler()).getSndManager()
                    .setSoundCategoryVolume(SoundCategory.MASTER, volume * mVolumeMultiplier);
        }
    }

    public float getVolumeMultiplier() {
        return mVolumeMultiplier;
    }

    public static int getInactiveFramerateLimit() {
        if ((sFramerateInactive != 0 || sFramerateMinimized != 0) && !Display.isActive()) {
            if (sFramerateMinimized != 0 &&
                    sFramerateMinimized < sFramerateInactive &&
                    !Display.isVisible()) {
                return sFramerateMinimized;
            } else if (sFramerateInactive != 0) {
                return sFramerateInactive;
            }
        }
        return 0;
    }

    public void drawScreenBackground(@Nonnull GuiScreen screen, int x1, int y1, int x2, int y2) {
        if (mBlurring && ModernUI.areShadersEnabled()) {
            stopBlur();
        } else if (mBlurring && mBlurGroup == null || mBlurGroup != null &&
                Minecraft.getMinecraft().entityRenderer.theShaderGroup == null) {
            mBlurGroup = null;
            if (OpenGlHelper.shadersSupported && !ModernUI.areShadersEnabled()) {
                loadBlur();
                updateRadius(mBlurRadius);
            }
            if (mBlurGroup == null) {
                mBlurring = false;
            }
        }

        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);

        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        setColor(tess, mBackgroundColor[1]);
        tess.addVertex(x2, y1, 0.0);
        setColor(tess, mBackgroundColor[0]);
        tess.addVertex(x1, y1, 0.0);
        setColor(tess, mBackgroundColor[3]);
        tess.addVertex(x1, y2, 0.0);
        setColor(tess, mBackgroundColor[2]);
        tess.addVertex(x2, y2, 0.0);
        tess.draw();

        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void setColor(Tessellator tess, int color) {
        tess.setColorRGBA(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24);
    }
}
