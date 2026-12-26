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

import net.minecraft.client.renderer.RenderHelper;
import org.jetbrains.annotations.ApiStatus;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.lang.ref.WeakReference;

/**
 * Redirects raw Minecraft 1.7.10 draw calls to Minecraft's main render target at a
 * {@link MinecraftSurfaceView}'s screen bounds.
 */
@ApiStatus.Internal
public class MinecraftDrawHandler {

    private final WeakReference<MinecraftSurfaceView> mViewWeakRef;

    final Properties mStagingProperties = new Properties();
    private final Properties mProperties = new Properties();

    public MinecraftDrawHandler(WeakReference<MinecraftSurfaceView> viewWeakRef) {
        mViewWeakRef = viewWeakRef;
    }

    public void render(int mouseX, int mouseY, float partialTicks, double guiScale) {
        MinecraftSurfaceView view = mViewWeakRef.get();
        if (view == null) {
            return;
        }
        Properties p = mProperties;
        if (p.mHidden || p.mAlpha < 0.01f) {
            return;
        }
        MinecraftSurfaceView.Renderer renderer = view.mRenderer;
        if (renderer == null) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslated(p.mPositionLeft / guiScale, p.mPositionTop / guiScale, 0.0);
        try {
            renderer.onDraw(mouseX, mouseY, partialTicks, guiScale, p.mAlpha);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
            GL11.glPopMatrix();
        }
    }

    public void syncProperties() {
        MinecraftSurfaceView view = mViewWeakRef.get();
        if (view == null) {
            return;
        }
        MinecraftSurfaceView.Renderer renderer = view.mRenderer;
        if (renderer == null) {
            return;
        }
        boolean sizeChanged = mProperties.set(mStagingProperties);
        if (sizeChanged) {
            renderer.onSurfaceChanged(mProperties.mSurfaceWidth, mProperties.mSurfaceHeight);
        }
    }

    public static class Properties {
        public boolean mHidden;
        public float mAlpha;
        public int mPositionLeft;
        public int mPositionTop;
        public int mSurfaceWidth;
        public int mSurfaceHeight;

        public boolean set(Properties p) {
            mHidden = p.mHidden;
            mAlpha = p.mAlpha;
            mPositionLeft = p.mPositionLeft;
            mPositionTop = p.mPositionTop;
            boolean sizeChanged = mSurfaceWidth != p.mSurfaceWidth ||
                    mSurfaceHeight != p.mSurfaceHeight;
            mSurfaceWidth = p.mSurfaceWidth;
            mSurfaceHeight = p.mSurfaceHeight;
            return sizeChanged;
        }
    }

    public static class Operation {
        public static final int OP_ADD = 0;
        public static final int OP_REMOVE = 1;
        public static final int OP_UPDATE = 2;

        public final int mOp;
        public final MinecraftDrawHandler mTarget;

        public Operation(int op, MinecraftDrawHandler target) {
            mOp = op;
            mTarget = target;
        }
    }
}
