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

import icyllis.arc3d.core.ColorInfo;
import icyllis.arc3d.core.ColorSpaces;
import icyllis.arc3d.core.ImageInfo;
import icyllis.arc3d.core.RefCnt;
import icyllis.arc3d.engine.ContextOptions;
import icyllis.arc3d.engine.Engine;
import icyllis.arc3d.engine.ImageProxy;
import icyllis.arc3d.engine.ImmediateContext;
import icyllis.arc3d.granite.GraniteSurface;
import icyllis.arc3d.granite.Recording;
import icyllis.arc3d.opengl.GLDevice;
import icyllis.arc3d.opengl.GLTexture;
import icyllis.modernui.R;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.core.Looper;
import icyllis.modernui.core.Message;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LightingInfo;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.graphics.pipeline.ArcCanvas;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.Selection;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.PointerIcon;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.view.ViewRoot;
import icyllis.modernui.view.WindowGroup;
import icyllis.modernui.view.WindowManager;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.sdl.SDLMouse;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * Hosts the Modern UI framework (View system) in Minecraft 1.12.2 on Cleanroom.
 * <p>
 * Threads: views live on a dedicated UI thread with its own event loop. The UI thread records
 * draw commands into a Granite surface; the Minecraft main thread (which is also the render
 * thread) submits the recording with the immediate context, and blits the surface onto
 * Minecraft's framebuffer when a {@link MuiScreen} is drawn.
 */
public final class UIManager {

    static final Marker MARKER = MarkerManager.getMarker("UIManager");

    private static volatile UIManager sInstance;

    private final Minecraft mMinecraft = Minecraft.getMinecraft();
    private final Thread mUiThread;
    private volatile boolean mRunning = true;

    private final Context mContext;

    // UI thread objects
    private ViewRootImpl mRoot;
    private WindowGroup mDecor;
    private Looper mLooper;

    // main thread states
    @Nullable
    private volatile MuiScreen mScreen;
    private int mWidth;
    private int mHeight;
    private int mGuiScale;
    private int mButtonState;
    private final StringBuilder mCharInputBuffer = new StringBuilder();
    private boolean mDrawnThisFrame;
    // SDL system cursors by shape
    private final long[] mCursors = new long[SDLMouse.SDL_SYSTEM_CURSOR_POINTER + 1];

    private UIManager() {
        mContext = new MuiContext();
        mUiThread = new Thread(this::runUiThread, "UI thread");
        mUiThread.setDaemon(true);
        mUiThread.start();
    }

    /**
     * Initializes the framework on the Minecraft main thread, which has the OpenGL context.
     *
     * @return true if successful
     */
    public static boolean initialize() {
        if (sInstance != null) {
            return true;
        }
        try {
            long start = System.nanoTime();
            Core.initialize();
            if (!Core.initOpenGL(new ContextOptions())) {
                ModernUI.LOGGER.error(MARKER, "Modern UI framework is not supported by your GPU (OpenGL 3.3)");
                return false;
            }
            sInstance = new UIManager();
            ModernUI.LOGGER.info(MARKER, "Modern UI framework initialized in {}ms",
                    (System.nanoTime() - start) / 1000000);
            return true;
        } catch (Throwable t) {
            ModernUI.LOGGER.error(MARKER, "Failed to initialize Modern UI framework", t);
            return false;
        }
    }

    @Nullable
    public static UIManager getInstance() {
        return sInstance;
    }

    public static boolean isAvailable() {
        return sInstance != null && sInstance.mRunning;
    }

    @Nonnull
    public Context getContext() {
        return mContext;
    }

    private void runUiThread() {
        try {
            mLooper = Core.initUiThread();
            mRoot = new ViewRootImpl();
            mDecor = new WindowGroup(mContext);
            mDecor.setWillNotDraw(true);
            mDecor.setIsRootNamespace(true);
            mRoot.setView(mDecor);
        } catch (Throwable t) {
            ModernUI.LOGGER.fatal(MARKER, "UI thread failed to initialize", t);
            mRunning = false;
            return;
        }
        ModernUI.LOGGER.info(MARKER, "UI thread initialized");
        while (mRunning) {
            try {
                Looper.loop();
                break;
            } catch (Throwable t) {
                ModernUI.LOGGER.error(MARKER, "An error occurred on UI thread", t);
            }
        }
    }

    /**
     * Post a task to the UI thread.
     */
    public void post(@Nonnull Runnable r) {
        Core.postOnUiThread(r);
    }

    // ---- main thread ----

    /**
     * Called at the start of each render frame on the main thread.
     */
    public void onRenderTickStart() {
        Core.flushMainCalls();
        updateFrame(false);
    }

    /**
     * Called at the end of each render frame on the main thread.
     */
    public void onRenderTickEnd() {
        if (!mDrawnThisFrame) {
            // always consume UI frames (e.g. closing animations), even if not drawn, since a frame
            // may only redraw the dirty region and depends on all previous frames
            render(false);
        }
        mDrawnThisFrame = false;
    }

    private void updateFrame(boolean force) {
        final int width = mMinecraft.displayWidth;
        final int height = mMinecraft.displayHeight;
        final int guiScale = new ScaledResolution(mMinecraft).getScaleFactor();
        if (!force && width == mWidth && height == mHeight && guiScale == mGuiScale) {
            return;
        }
        mWidth = width;
        mHeight = height;
        mGuiScale = guiScale;

        DisplayMetrics metrics = new DisplayMetrics();
        metrics.setToDefaults();
        metrics.widthPixels = width;
        metrics.heightPixels = height;
        // the base scale is 2x, so divide by 2
        metrics.density = guiScale * 0.5f;
        metrics.densityDpi = (int) (metrics.density * DisplayMetrics.DENSITY_DEFAULT);
        metrics.scaledDensity = metrics.density;
        post(() -> {
            mContext.getResources().updateConfiguration(mContext.getResources().getConfiguration(), metrics);
            if (mRoot != null) {
                mRoot.setFrame(width, height);
            }
        });
    }

    void onScreenOpened(@Nonnull MuiScreen screen, @Nonnull Function<Context, View> content) {
        mScreen = screen;
        updateFrame(true);
        post(() -> {
            mDecor.removeAllViews();
            View view = content.apply(mContext);
            mDecor.addView(view, new WindowManager.LayoutParams());
            ModernUI.LOGGER.info(MARKER, "Opened UI: {}", view.getClass().getName());
        });
    }

    void onScreenClosed(@Nonnull MuiScreen screen, @Nullable Runnable onClosed) {
        if (mScreen == screen) {
            mScreen = null;
            mButtonState = 0;
            setCursor(PointerIcon.TYPE_DEFAULT);
        }
        post(() -> {
            // commits pending input (focus listeners), which may post to the main thread,
            // then the callback is posted after them
            View focused = mDecor.findFocus();
            if (focused != null) {
                focused.clearFocus();
            }
            if (mScreen == null) {
                mDecor.removeAllViews();
            }
            if (onClosed != null) {
                Core.postOnMainThread(onClosed);
            }
        });
    }

    /**
     * Applies the typeface to the text views shown, after the fonts are reloaded.
     */
    public void refreshTypeface(@Nonnull Typeface typeface) {
        post(() -> {
            if (mDecor != null) {
                refreshTypeface(mDecor, typeface);
                mDecor.requestLayout();
                mDecor.invalidate();
            }
        });
    }

    private static void refreshTypeface(@Nonnull View view, @Nonnull Typeface typeface) {
        if (view instanceof TextView text) {
            text.setTypeface(typeface);
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                refreshTypeface(group.getChildAt(i), typeface);
            }
        }
    }

    // ---- input, main thread ----

    void onCursorMove(float x, float y) {
        final long now = Core.timeNanos();
        MotionEvent event = MotionEvent.obtain(now, MotionEvent.ACTION_HOVER_MOVE, x, y, 0);
        mRoot.enqueueInputEvent(event);
        if (mButtonState != 0) {
            event = MotionEvent.obtain(now, MotionEvent.ACTION_MOVE, 0, x, y, 0, mButtonState, 0);
            mRoot.enqueueInputEvent(event);
        }
    }

    void onMouseButton(float x, float y, int button, boolean pressed, int mods) {
        if (button < 0 || button > 4) {
            return;
        }
        final long now = Core.timeNanos();
        final int actionButton = 1 << button;
        if (pressed) {
            mButtonState |= actionButton;
        } else {
            mButtonState &= ~actionButton;
        }
        final int buttonState = mButtonState;
        MotionEvent ev = MotionEvent.obtain(now,
                pressed ? MotionEvent.ACTION_BUTTON_PRESS : MotionEvent.ACTION_BUTTON_RELEASE,
                actionButton, x, y, mods, buttonState, 0);
        mRoot.enqueueInputEvent(ev);
        if ((pressed && (buttonState ^ actionButton) == 0) || (!pressed && buttonState == 0)) {
            ev = MotionEvent.obtain(now, pressed ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP,
                    actionButton, x, y, mods, buttonState, 0);
            mRoot.enqueueInputEvent(ev);
        }
    }

    void onScroll(float x, float y, float amount, int mods) {
        MotionEvent event = MotionEvent.obtain(Core.timeNanos(), MotionEvent.ACTION_SCROLL, x, y, mods);
        event.setAxisValue(MotionEvent.AXIS_VSCROLL, amount);
        mRoot.enqueueInputEvent(event);
    }

    void onKey(int glfwKey, int scancode, boolean pressed, boolean repeat, int mods) {
        KeyEvent event = KeyEvent.obtain(Core.timeNanos(),
                pressed ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP,
                glfwKey, repeat ? 1 : 0, mods, scancode, 0);
        mRoot.enqueueInputEvent(event);
    }

    void onCharTyped(char ch) {
        // block control characters
        if (ch < ' ' || ch == '\u007F') {
            return;
        }
        mCharInputBuffer.append(ch);
        final String input = mCharInputBuffer.toString();
        mCharInputBuffer.setLength(0);
        Message msg = Message.obtain(mRoot.mHandler, () -> {
            if (mDecor.findFocus() instanceof EditText text) {
                final Editable content = text.getText();
                int selStart = text.getSelectionStart();
                int selEnd = text.getSelectionEnd();
                if (selStart >= 0 && selEnd >= 0) {
                    Selection.setSelection(content, Math.max(selStart, selEnd));
                    content.replace(Math.min(selStart, selEnd), Math.max(selStart, selEnd), input);
                }
            }
        });
        msg.setAsynchronous(true);
        msg.sendToTarget();
    }

    /**
     * Returns whether the focused view is a text input, used to decide whether to handle Esc.
     */
    boolean isEditingText() {
        return mDecor != null && mDecor.findFocus() instanceof EditText;
    }

    void clearFocus() {
        post(() -> {
            View v = mDecor.findFocus();
            if (v != null) {
                v.clearFocus();
            }
        });
    }

    /**
     * Applies a system pointer icon with SDL, on the main thread.
     */
    private void setCursor(int pointerType) {
        final int shape = switch (pointerType) {
            case PointerIcon.TYPE_HAND -> SDLMouse.SDL_SYSTEM_CURSOR_POINTER;
            case PointerIcon.TYPE_TEXT -> SDLMouse.SDL_SYSTEM_CURSOR_TEXT;
            default -> SDLMouse.SDL_SYSTEM_CURSOR_DEFAULT;
        };
        if (mScreen == null && shape != SDLMouse.SDL_SYSTEM_CURSOR_DEFAULT) {
            return;
        }
        try {
            long cursor = mCursors[shape];
            if (cursor == 0) {
                cursor = mCursors[shape] = SDLMouse.SDL_CreateSystemCursor(shape);
            }
            if (cursor != 0) {
                SDLMouse.SDL_SetCursor(cursor);
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(MARKER, "Failed to set cursor {}", pointerType, t);
        }
    }

    // ---- render, main thread ----

    /**
     * Submits the pending UI frame and optionally draws the UI layer over the current Minecraft framebuffer.
     */
    void render(boolean drawLayer) {
        if (mRoot == null) {
            return;
        }
        if (drawLayer) {
            mDrawnThisFrame = true;
        }
        final ImmediateContext context = Core.requireImmediateContext();

        Recording recording;
        ImageProxy layer;
        synchronized (mRoot.mRenderLockRef) {
            layer = mRoot.mSurface != null ? RefCnt.create(mRoot.mSurface.getBackingTarget()) : null;
            recording = mRoot.mLastFrameTask;
            mRoot.mLastFrameTask = null;
            mRoot.mRenderLockRef.notifyAll();
        }

        // Arc3D changes GL states freely, save what Minecraft (GlStateManager) relies on
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_ALL_ATTRIB_BITS);
        final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        final int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        final int vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try {
            if (recording != null) {
                boolean added = context.addTask(recording);
                recording.close();
                if (!added) {
                    ModernUI.LOGGER.error(MARKER, "Failed to add draw commands");
                }
            }
            ((GLDevice) context.getDevice()).flushRenderCalls();
            if (recording != null) {
                context.submit();
            } else {
                context.checkForFinishedWork();
            }
        } finally {
            GL30.glBindVertexArray(vertexArray);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL20.glUseProgram(program);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            for (int i = 0; i < 8; i++) {
                GL33.glBindSampler(i, 0);
            }
            GL11.glPopClientAttrib();
            GL11.glPopAttrib();
        }

        if (layer != null) {
            if (drawLayer && layer.getImage() instanceof GLTexture texture) {
                blit(texture.getHandle());
            }
            RefCnt.move(layer);
        }
    }

    private void blit(int texture) {
        final ScaledResolution res = new ScaledResolution(mMinecraft);
        final double w = mMinecraft.displayWidth / (double) res.getScaleFactor();
        final double h = mMinecraft.displayHeight / (double) res.getScaleFactor();

        GlStateManager.enableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        // premultiplied alpha
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.bindTexture(texture);

        // the layer origin is lower-left
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(0, h, 0).tex(0, 0).endVertex();
        buffer.pos(w, h, 0).tex(1, 0).endVertex();
        buffer.pos(w, 0, 0).tex(1, 1).endVertex();
        buffer.pos(0, 0, 0).tex(0, 1).endVertex();
        tessellator.draw();

        GlStateManager.bindTexture(0);
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
    }

    /**
     * The application context of views.
     */
    private final class MuiContext extends icyllis.modernui.ModernUI {

        MuiContext() {
            // the framework defaults to the light theme, Minecraft screens are dark
            setTheme(R.style.Theme_Material3_Dark);
        }

        @Nonnull
        @Override
        protected Typeface onGetSelectedTypeface() {
            return FrameworkFonts.getTypeface();
        }

        @Override
        public WindowManager getWindowManager() {
            return mDecor;
        }
    }

    /**
     * The root of the view hierarchy, on the UI thread.
     */
    private final class ViewRootImpl extends ViewRoot {

        private final Rect mGlobalRect = new Rect();

        // guarded by mRenderLock
        GraniteSurface mSurface;
        Recording mLastFrameTask;

        final Object mRenderLockRef = mRenderLock;

        @Override
        protected boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                View v = mDecor.findFocus();
                if (v instanceof EditText) {
                    v.getGlobalVisibleRect(mGlobalRect);
                    if (!mGlobalRect.contains((int) event.getRawX(), (int) event.getRawY())) {
                        v.clearFocus();
                    }
                }
            }
            return super.dispatchTouchEvent(event);
        }

        @Override
        protected void onKeyEvent(KeyEvent event) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEY_ESCAPE) {
                View v = mDecor.findFocus();
                if (v instanceof EditText) {
                    v.clearFocus();
                } else {
                    mMinecraft.addScheduledTask(() -> {
                        if (mMinecraft.currentScreen == mScreen && mScreen != null) {
                            mMinecraft.displayGuiScreen(mScreen.getPreviousScreen());
                        }
                    });
                }
            }
        }

        @Override
        public void setFrame(int width, int height) {
            super.setFrame(width, height);
            if (width > 0 && height > 0) {
                final DisplayMetrics displayMetrics = mContext.getResources().getDisplayMetrics();
                final float zRatio = Math.min(width, height) / (450f * displayMetrics.density);
                final float zWeightedAdjustment = (zRatio + 2) / 3f;
                final float lightZ = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DP, 500, displayMetrics) * zWeightedAdjustment;
                final float lightRadius = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DP, 800, displayMetrics);
                LightingInfo.setLightGeometry(width / 2f, 0, lightZ, lightRadius);
            }
        }

        @Override
        protected Canvas beginDrawLocked(int width, int height) {
            synchronized (mRenderLock) {
                if (mSurface == null || mSurface.getWidth() != width || mSurface.getHeight() != height) {
                    if (width > 0 && height > 0) {
                        mSurface = RefCnt.move(mSurface, GraniteSurface.makeRenderTarget(
                                Core.requireUiRecordingContext(),
                                ImageInfo.make(width, height,
                                        ColorInfo.CT_RGBA_8888, ColorInfo.AT_PREMUL,
                                        ColorSpaces.SRGB),
                                false,
                                Engine.SurfaceOrigin.kLowerLeft,
                                null
                        ));
                    }
                }
                if (mSurface != null && width > 0 && height > 0) {
                    return new ArcCanvas(mSurface.getCanvas());
                }
                return null;
            }
        }

        @Override
        protected void endDrawLocked(@Nonnull Canvas canvas) {
            canvas.restoreToCount(1);
            Recording task = Core.requireUiRecordingContext().snap();
            synchronized (mRenderLock) {
                if (mLastFrameTask != null) {
                    mLastFrameTask.close();
                }
                mLastFrameTask = task;
                // wait for the render thread to take it, which happens every render frame;
                // never drop a frame, it may only redraw the dirty region
                try {
                    while (mLastFrameTask == task && mRunning) {
                        mRenderLock.wait(1000);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        @Override
        public void playSoundEffect(int effectId) {
        }

        @Override
        protected void applyPointerIcon(int pointerType) {
            Core.postOnMainThread(() -> setCursor(pointerType));
        }

        @Override
        public boolean performHapticFeedback(int effectId, boolean always) {
            return false;
        }
    }
}
