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
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Handles the blur effect and the background color of screens, also the
 * inactive window framerate and volume limits. Client only.
 */
public enum BlurHandler {
    INSTANCE;

    // minecraft namespace, ShaderGroup only accepts programs in the minecraft namespace
    private static final ResourceLocation BLUR_POST_EFFECT =
            new ResourceLocation("shaders/post/modernui_blur.json");
    private static final ResourceLocation RADIAL_BLUR_POST_EFFECT =
            new ResourceLocation("shaders/post/modernui_radial_blur.json");

    /**
     * Config values
     */
    public static volatile boolean sBlurEffect;
    public static volatile boolean sBlurWithBackground;
    public static volatile int sBlurRadius;
    public static volatile int sBackgroundDuration; // milliseconds
    public static final int[] sBackgroundColor = new int[4];

    public static volatile int sFramerateInactive;
    public static volatile int sFramerateMinimized;
    public static volatile float sMasterVolumeInactive = 1;
    public static volatile float sMasterVolumeMinimized = 1;

    /**
     * Optional per-screen blur override (e.g. {@code ScreenCallback.shouldBlurBackground()} on Cleanroom).
     * Return {@code false} to block blur for the screen, {@code true} to allow normal rules.
     */
    @Nullable
    public static volatile java.util.function.Predicate<GuiScreen> sShouldBlurScreen;

    private volatile List<Class<?>> mBlacklist = new ArrayList<>();

    private final int[] mBackgroundColor = new int[4];

    /**
     * If it is playing animation
     */
    private boolean mFadingIn;
    private long mFadeStartMillis;

    /**
     * If blur is running
     */
    private boolean mBlurring;

    /**
     * The blur shader group we loaded, null if not loaded yet
     */
    @Nullable
    private ShaderGroup mBlurGroup;

    /**
     * Developer radial blur post effect toggled via Ctrl+Shift+M
     */
    @Nullable
    private ShaderGroup mRadialBlurGroup;

    private float mBlurRadius;

    /**
     * If a screen excluded, the other screens that opened after this screen won't be blurred, unless current screen
     * closed
     */
    private boolean mHasScreen;

    private float mVolumeMultiplier = 1;

    /**
     * Use blur shader in game renderer post-processing.
     */
    public void blur(@Nullable GuiScreen nextScreen) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.world == null) {
            // no level, the next screen opened in a level starts a new fade-in
            mHasScreen = false;
            return;
        }
        boolean hasScreen = nextScreen != null;

        boolean blocked = false;
        if (hasScreen && sBlurEffect) {
            if (ModernUI.areShadersEnabled() || isBuiltinExcludedScreen(nextScreen)) {
                blocked = true;
            }
            java.util.function.Predicate<GuiScreen> filter = sShouldBlurScreen;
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
                    gr.getShaderGroup() == null && sBlurRadius >= 1) {
                mBlurring = true;
                if (sBackgroundDuration > 0 && sBlurWithBackground) {
                    // load lazily when the screen draws its background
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

    /**
     * Skips blur post-processing on opaque fullscreen map screens (Xaero's World Map, JourneyMap)
     * without requiring hard dependencies or user blacklist configuration.
     */
    private static boolean isBuiltinExcludedScreen(@Nonnull GuiScreen screen) {
        String name = screen.getClass().getName();
        return "xaero.map.gui.GuiMap".equals(name)
                || "journeymap.client.ui.fullscreen.Fullscreen".equals(name)
                || "journeymap.client.ui.fullscreen.MapChat".equals(name);
    }

    private void loadBlur() {
        if (ModernUI.areShadersEnabled()) {
            return;
        }
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (gr.getShaderGroup() == null) {
            gr.loadShader(BLUR_POST_EFFECT);
            mBlurGroup = gr.getShaderGroup();
        }
    }

    private void stopBlur() {
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (mBlurGroup != null && gr.getShaderGroup() == mBlurGroup) {
            gr.stopUseShader();
        }
        mBlurGroup = null;
        mBlurring = false;
    }

    /**
     * Toggles the radial blur post-processing effect (developer shortcut Ctrl+Shift+M).
     *
     * @return true if radial blur is now active
     */
    public boolean toggleRadialBlur() {
        if (!OpenGlHelper.shadersSupported) {
            return false;
        }
        EntityRenderer gr = Minecraft.getMinecraft().entityRenderer;
        if (mRadialBlurGroup != null && gr.getShaderGroup() == mRadialBlurGroup) {
            gr.stopUseShader();
            mRadialBlurGroup = null;
            return false;
        }
        if (mBlurring) {
            stopBlur();
        }
        gr.loadShader(RADIAL_BLUR_POST_EFFECT);
        mRadialBlurGroup = gr.getShaderGroup();
        return mRadialBlurGroup != null;
    }

    public boolean isRadialBlurActive() {
        return mRadialBlurGroup != null &&
                Minecraft.getMinecraft().entityRenderer.getShaderGroup() == mRadialBlurGroup;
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

    /**
     * Render tick, should be called before rendering things
     */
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
        if (effect == null || effect != Minecraft.getMinecraft().entityRenderer.getShaderGroup()) {
            return;
        }
        List<Shader> passes = ((AccessShaderGroup) effect).getListShaders();
        for (Shader s : passes) {
            s.getShaderManager().getShaderUniformOrDefault("Progress").set(radius);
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
            // fade down is slower, 1 second = 20 ticks
            if (mVolumeMultiplier < targetVolumeMultiplier) {
                mVolumeMultiplier = Math.min(
                        mVolumeMultiplier + 0.5f,
                        targetVolumeMultiplier
                );
            } else {
                mVolumeMultiplier = Math.max(
                        mVolumeMultiplier - 0.05f,
                        targetVolumeMultiplier
                );
            }
            float volume = minecraft.gameSettings.getSoundLevel(SoundCategory.MASTER);
            ((AccessSoundHandler) minecraft.getSoundHandler()).getSndManager()
                    .setVolume(SoundCategory.MASTER, volume * mVolumeMultiplier);
        }
    }

    /**
     * @return the current master volume multiplier for inactive window
     */
    public float getVolumeMultiplier() {
        return mVolumeMultiplier;
    }

    /**
     * Returns the framerate limit override when the window is inactive, or 0.
     */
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

    // INTERNAL HOOK, replaces the vanilla gradient of GuiScreen.drawWorldBackground()
    public void drawScreenBackground(@Nonnull GuiScreen screen, int x1, int y1, int x2, int y2) {
        if (mBlurring && ModernUI.areShadersEnabled()) {
            stopBlur();
        } else if (mBlurring && mBlurGroup == null || mBlurGroup != null &&
                Minecraft.getMinecraft().entityRenderer.getShaderGroup() == null) {
            // lazy loading, or re-blur after resources (including shaders) reloaded
            mBlurGroup = null;
            if (OpenGlHelper.shadersSupported && !ModernUI.areShadersEnabled()) {
                loadBlur();
                updateRadius(mBlurRadius);
            }
            if (mBlurGroup == null) {
                mBlurring = false;
            }
        }

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder builder = tessellator.getBuffer();
        builder.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        int color = mBackgroundColor[1];
        builder.pos(x2, y1, 0)
                .color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, color >>> 24).endVertex();
        color = mBackgroundColor[0];
        builder.pos(x1, y1, 0)
                .color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, color >>> 24).endVertex();
        color = mBackgroundColor[3];
        builder.pos(x1, y2, 0)
                .color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, color >>> 24).endVertex();
        color = mBackgroundColor[2];
        builder.pos(x2, y2, 0)
                .color(color >> 16 & 0xff, color >> 8 & 0xff, color & 0xff, color >>> 24).endVertex();
        tessellator.draw();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }
}
