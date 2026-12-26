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
import icyllis.modernui.annotation.MainThread;
import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.annotation.UiThread;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.core.Handler;
import icyllis.modernui.core.Looper;
import icyllis.modernui.core.Message;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.fragment.FragmentContainerView;
import icyllis.modernui.fragment.FragmentController;
import icyllis.modernui.fragment.FragmentHostCallback;
import icyllis.modernui.fragment.FragmentTransaction;
import icyllis.modernui.fragment.OnBackPressedDispatcher;
import icyllis.modernui.fragment.OnBackPressedDispatcherOwner;
import icyllis.modernui.graphics.Bitmap;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.LightingInfo;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.graphics.pipeline.ArcCanvas;
import icyllis.modernui.graphics.text.LayoutCache;
import icyllis.modernui.lifecycle.Lifecycle;
import icyllis.modernui.lifecycle.LifecycleOwner;
import icyllis.modernui.lifecycle.LifecycleRegistry;
import icyllis.modernui.lifecycle.ViewModelStore;
import icyllis.modernui.lifecycle.ViewModelStoreOwner;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.IrisApiIntegration;
import icyllis.modernui.mc.client.OptiFineIntegration;
import icyllis.modernui.mc.client.TooltipRenderer;
import icyllis.modernui.mc.lwjgl3ify.MainThreadExecutor;
import icyllis.modernui.mc.lwjgl3ify.ModernUIFrameworkConfig;
import icyllis.modernui.mc.lwjgl3ify.ui.FrameworkFonts;
import icyllis.modernui.mc.text.ModernTextEngine;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.Selection;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.PointerIcon;
import icyllis.modernui.view.SoundEffectConstants;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.view.ViewRoot;
import icyllis.modernui.view.WindowGroup;
import icyllis.modernui.view.WindowManager;
import icyllis.modernui.view.menu.ContextMenuBuilder;
import icyllis.modernui.view.menu.MenuHelper;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.TextView;
import me.eigenraven.lwjgl3ify.api.Lwjgl3Aware;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.inventory.Container;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.output.StringBuilderWriter;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjglx.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.sdl.SDLMouse;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

import static org.lwjgl.glfw.GLFW.*;

/**
 * Manages the Modern UI thread, Fragment lifecycle, View hierarchy, ContextMenu,
 * raw Minecraft surface overlays, and Arc3D Granite rendering on LWJGL3ify 3.x (1.7.10).
 */
@Lwjgl3Aware
public final class UIManager implements LifecycleOwner {

    public static final Marker MARKER = MarkerManager.getMarker("UIManager");

    private static final int FRAGMENT_CONTAINER_ID = 0x01020007;
    private static final ResourceLocation BUTTON_CLICK_1 = new ResourceLocation(ModernUI.ID, "button1");

    private static volatile UIManager sInstance;

    private final Minecraft mMinecraft = Minecraft.getMinecraft();
    private final Thread mUiThread;
    private volatile boolean mRunning = true;

    private final MuiContext mContext;

    // UI thread objects
    private volatile ViewRootImpl mRoot;
    private WindowGroup mDecor;
    private FragmentContainerView mFragmentContainerView;
    private volatile Looper mLooper;

    private LifecycleRegistry mFragmentLifecycleRegistry;
    private ViewModelStore mViewModelStore;
    private volatile FragmentController mFragmentController;
    private final OnBackPressedDispatcher mOnBackPressedDispatcher =
            new OnBackPressedDispatcher(() -> MainThreadExecutor.post(this::onBackPressed));

    private volatile boolean mDebugLayout = false;
    private volatile boolean mNoRender = false;
    private volatile float mFontScale = 1.0f;

    // main thread states
    @Nullable
    private volatile MuiScreen mScreen;
    private int mWidth;
    private int mHeight;
    private int mGuiScale;
    private int mButtonState;
    private final StringBuilder mCharInputBuffer = new StringBuilder();
    private boolean mDrawnThisFrame;
    private long mFrameCounter;
    private long mFrameTimeNanos;
    private long mElapsedTimeMillis;
    private long mLastPurgeNanos;

    private final Runnable mSyntheticHoverMove = () -> {
        if (mScreen != null) {
            float x = Mouse.getX();
            float y = mMinecraft.displayHeight - Mouse.getY() - 1;
            onCursorMove(x, y);
        }
    };

    // SDL3 system cursors cached by SDL_SystemCursor enum value
    private final long[] mCursors = new long[SDLMouse.SDL_SYSTEM_CURSOR_COUNT];

    private UIManager() {
        mContext = new MuiContext();
        mFrameTimeNanos = Core.timeNanos();
        mUiThread = new Thread(this::runUiThread, "UI thread");
        mUiThread.setDaemon(true);
        mUiThread.start();
    }

    /**
     * Initializes the framework on the Minecraft main thread (which owns the OpenGL context).
     */
    public static boolean initialize() {
        if (sInstance != null) {
            return true;
        }
        try {
            long start = System.nanoTime();
            Core.initialize();
            ContextOptions options = new ContextOptions();
            loadBootstrapProperties(options);
            if (!Core.initOpenGL(options)) {
                ModernUI.LOGGER.error(MARKER, "Modern UI framework is not supported by your GPU (OpenGL 3.3)");
                return false;
            }
            icyllis.modernui.graphics.Image.setLegacyFactory(ImageStore.getInstance());
            sInstance = new UIManager();
            ModernUI.LOGGER.info(MARKER, "Modern UI framework initialized in {}ms",
                    (System.nanoTime() - start) / 1_000_000L);
            return true;
        } catch (Throwable t) {
            ModernUI.LOGGER.error(MARKER, "Failed to initialize Modern UI framework", t);
            return false;
        }
    }

    /**
     * Reads optional low-level graphics bootstrap switches from
     * {@code config/ModernUI/bootstrap.properties} (matching upstream ModernUI-MC).
     */
    private static void loadBootstrapProperties(@Nonnull ContextOptions options) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.mcDataDir == null) {
            return;
        }
        File dir = new File(mc.mcDataDir, "config/" + ModernUI.NAME_CPT);
        File file = new File(dir, "bootstrap.properties");
        Properties props = new Properties();
        if (file.isFile()) {
            try (FileInputStream in = new FileInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                ModernUI.LOGGER.warn(MARKER, "Failed to read bootstrap.properties", e);
            }
        }
        boolean dirty = false;
        String useStaging = props.getProperty("arc3d_context_useStagingBuffers");
        if (useStaging != null) {
            options.mUseStagingBuffers = Boolean.parseBoolean(useStaging.trim());
        } else {
            props.setProperty("arc3d_context_useStagingBuffers", Boolean.toString(options.mUseStagingBuffers));
            dirty = true;
        }
        String allowSpirv = props.getProperty("arc3d_context_allowGLSPIRV");
        if (allowSpirv != null) {
            options.mAllowGLSPIRV = Boolean.parseBoolean(allowSpirv.trim());
        } else {
            props.setProperty("arc3d_context_allowGLSPIRV", Boolean.toString(options.mAllowGLSPIRV));
            dirty = true;
        }
        String skipGlChecks = props.getProperty("arc3d_context_skipGLErrorChecks");
        if (skipGlChecks != null && !skipGlChecks.trim().isEmpty()) {
            options.mSkipGLErrorChecks = Boolean.parseBoolean(skipGlChecks.trim());
        }
        if (dirty) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            try (FileOutputStream out = new FileOutputStream(file)) {
                props.store(out, "Modern UI Bootstrap Properties (takes effect on next restart)");
            } catch (IOException e) {
                ModernUI.LOGGER.debug(MARKER, "Failed to write bootstrap.properties", e);
            }
        }
    }

    @Nonnull
    public static UIManager getInstance() {
        UIManager inst = sInstance;
        if (inst == null) {
            throw new IllegalStateException("UI manager was never initialized.");
        }
        return inst;
    }

    @Nullable
    public static UIManager getInstanceOrNull() {
        return sInstance;
    }

    public static boolean isAvailable() {
        return sInstance != null && sInstance.mRunning;
    }

    @Nonnull
    public Context getContext() {
        return mContext;
    }

    public WindowGroup getDecorView() {
        return mDecor;
    }

    public FragmentController getFragmentController() {
        return mFragmentController;
    }

    public OnBackPressedDispatcher getOnBackPressedDispatcher() {
        return mOnBackPressedDispatcher;
    }

    @Nonnull
    @Override
    public Lifecycle getLifecycle() {
        return mFragmentLifecycleRegistry;
    }

    static long getElapsedTime() {
        UIManager inst = sInstance;
        return inst != null ? inst.mElapsedTimeMillis : Core.timeMillis();
    }

    static long getFrameTimeNanos() {
        UIManager inst = sInstance;
        return inst != null ? inst.mFrameTimeNanos : Core.timeNanos();
    }

    public void setShowingLayoutBounds(boolean debugLayout) {
        mDebugLayout = debugLayout;
        ViewRootImpl root = mRoot;
        if (root != null) {
            root.loadSystemProperties(() -> mDebugLayout);
        }
    }

    public boolean isShowingLayoutBounds() {
        return mDebugLayout;
    }

    public void setFontScale(float fontScale) {
        mFontScale = fontScale;
    }

    @MainThread
    public void open(@Nonnull Fragment fragment) {
        mMinecraft.displayGuiScreen(MuiModApi.get().createScreen(fragment));
    }

    @UiThread
    private void runUiThread() {
        try {
            initUi();
        } catch (Throwable t) {
            ModernUI.LOGGER.fatal(MARKER, "UI thread failed to initialize", t);
            mRunning = false;
            return;
        }
        while (mRunning) {
            try {
                Looper.loop();
                break;
            } catch (Throwable t) {
                ModernUI.LOGGER.error(MARKER, "An error occurred on UI thread", t);
            }
        }
        if (mRoot != null) {
            mRoot.mSurface = RefCnt.move(mRoot.mSurface);
        }
        try {
            Core.requireUiRecordingContext().unref();
        } catch (Throwable ignored) {
        }
        ModernUI.LOGGER.debug(MARKER, "Quit UI thread");
    }

    @UiThread
    private void initUi() {
        long start = System.nanoTime();
        mLooper = Core.initUiThread();

        mRoot = new ViewRootImpl();
        mDecor = new WindowGroup(mContext);
        mDecor.setWillNotDraw(true);
        mDecor.setId(R.id.content);
        mDecor.setIsRootNamespace(true);

        mFragmentContainerView = new FragmentContainerView(mContext);
        mFragmentContainerView.setLayoutParams(new WindowManager.LayoutParams());
        mFragmentContainerView.setWillNotDraw(true);
        mFragmentContainerView.setId(FRAGMENT_CONTAINER_ID);
        mDecor.addView(mFragmentContainerView);

        mRoot.setView(mDecor);
        mDecor.getViewTreeObserver().addOnScrollChangedListener(this::scheduleHoverMoveForScroll);

        mFragmentLifecycleRegistry = new LifecycleRegistry(this);
        mViewModelStore = new ViewModelStore();
        mFragmentController = FragmentController.createController(new HostCallbacks());
        mFragmentController.attachHost(null);

        mFragmentLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE);
        mFragmentController.dispatchCreate();

        mFragmentController.dispatchActivityCreated();
        mFragmentController.execPendingActions();

        mFragmentLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START);
        mFragmentController.dispatchStart();

        mFragmentLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME);
        mFragmentController.dispatchResume();

        ModernUIFrameworkConfig.apply();
        ModernUI.LOGGER.info(MARKER, "UI thread initialized in {}ms",
                (System.nanoTime() - start) / 1_000_000L);
    }

    @UiThread
    private void finishUi() {
        ModernUI.LOGGER.debug(MARKER, "Quitting UI thread");
        if (mFragmentController != null) {
            mFragmentController.dispatchStop();
            mFragmentLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP);
            mFragmentController.dispatchDestroy();
            mFragmentLifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY);
        }
        if (mRoot != null && mLooper != null) {
            mRoot.mHandler.postDelayed(mLooper::quitSafely, 60);
        }
    }

    public static void destroy() {
        UIManager inst = sInstance;
        if (inst == null || !inst.mRunning) {
            return;
        }
        inst.mRunning = false;
        ViewRootImpl root = inst.mRoot;
        if (root != null) {
            root.mHandler.post(inst::finishUi);
        }
        ImageStore.getInstance().clear();
        try {
            Core.requireImmediateContext().unref();
        } catch (Throwable ignored) {
        }
        try {
            inst.mUiThread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void post(@Nonnull Runnable r) {
        Core.postOnUiThread(r);
    }

    private void scheduleHoverMoveForScroll() {
        ViewRootImpl root = mRoot;
        if (root != null) {
            root.mHandler.removeCallbacks(mSyntheticHoverMove);
            root.mHandler.postDelayed(mSyntheticHoverMove, 60);
        }
    }

    @UiThread
    public void updateLayoutDir(boolean forceRtl) {
        if (mDecor == null) {
            return;
        }
        boolean layoutRtl = forceRtl ||
                TextUtils.getLayoutDirectionFromLocale(icyllis.modernui.ModernUI.getSelectedLocale()) ==
                        View.LAYOUT_DIRECTION_RTL;
        mDecor.setLayoutDirection(layoutRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LOCALE);
        mDecor.requestLayout();
        TooltipRenderer.INSTANCE.mLayoutRTL = layoutRtl;
    }

    /**
     * Applies the typeface to all shown TextViews after fonts are reloaded.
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

    // ---- screen lifecycle (main thread) ----

    @MainThread
    public void initScreen(@Nonnull MuiScreen screen) {
        if (mScreen != screen) {
            if (mScreen != null) {
                ModernUI.LOGGER.warn(MARKER, "Replacing active MuiScreen {} with {}", mScreen, screen);
                removed(mScreen.self());
            }
            mScreen = screen;
            updateFrame(true);
            post(() -> {
                if (mFragmentController != null) {
                    mFragmentController.getFragmentManager().beginTransaction()
                            .replace(FRAGMENT_CONTAINER_ID, screen.getFragment(), "main")
                            .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                            .setReorderingAllowed(true)
                            .commit();
                }
            });
        } else {
            updateFrame(true);
        }
    }

    @MainThread
    public void removed(@Nonnull GuiScreen target) {
        MuiScreen screen = mScreen;
        if (screen == null || screen.self() != target) {
            return;
        }
        mScreen = null;
        mButtonState = 0;
        setCursor(PointerIcon.TYPE_DEFAULT);
        ViewRootImpl root = mRoot;
        if (root != null) {
            root.mRawDrawHandlers.clear();
        }
        post(() -> {
            if (mDecor != null) {
                View focused = mDecor.findFocus();
                if (focused != null) {
                    focused.clearFocus();
                }
            }
            if (mFragmentController != null) {
                mFragmentController.getFragmentManager().beginTransaction()
                        .remove(screen.getFragment())
                        .setReorderingAllowed(true)
                        .commit();
            }
        });
    }

    @MainThread
    private void onBackPressed() {
        final MuiScreen screen = mScreen;
        if (screen == null) {
            return;
        }
        if (screen.getCallback() != null && !screen.getCallback().shouldClose()) {
            return;
        }
        if (screen.isMenuScreen()) {
            if (mMinecraft.thePlayer != null) {
                mMinecraft.thePlayer.closeScreen();
            }
        } else {
            mMinecraft.displayGuiScreen(screen.getPreviousScreen());
        }
    }

    // ---- render tick hooks (main thread) ----

    @RenderThread
    public void onRenderTickStart() {
        Core.flushMainCalls();
        final long lastFrameTime = mFrameTimeNanos;
        mFrameTimeNanos = Core.timeNanos();
        final long deltaMillis = (mFrameTimeNanos - lastFrameTime) / 1_000_000L;
        mElapsedTimeMillis += deltaMillis;
        mFrameCounter++;
        MuiModApi.dispatchOnRenderFrame(mFrameCounter, MuiModApi.RENDER_STAGE_UPDATE);
        updateFrame(false);
    }

    @RenderThread
    public void onRenderTickEnd() {
        if (!mDrawnThisFrame) {
            renderInternal(false, 0, 0, 0);
        }
        mDrawnThisFrame = false;
        MuiModApi.dispatchOnRenderFrame(mFrameCounter, MuiModApi.RENDER_STAGE_PRESENT);
        if (mFrameTimeNanos - mLastPurgeNanos >= 20_000_000_000L) {
            mLastPurgeNanos = mFrameTimeNanos;
            Core.requireImmediateContext().performDeferredCleanup(120_000);
        }
    }

    private void updateFrame(boolean force) {
        final int width = mMinecraft.displayWidth;
        final int height = mMinecraft.displayHeight;
        final int guiScale = new ScaledResolution(mMinecraft, width, height).getScaleFactor();
        if (!force && width == mWidth && height == mHeight && guiScale == mGuiScale) {
            return;
        }
        final int oldScale = mGuiScale;
        mWidth = width;
        mHeight = height;
        mGuiScale = guiScale;
        if (oldScale != 0) {
            MuiModApi.dispatchOnWindowResize(width, height, guiScale, oldScale);
        }

        DisplayMetrics metrics = new DisplayMetrics();
        metrics.setToDefaults();
        metrics.widthPixels = width;
        metrics.heightPixels = height;
        // base scale is 2x
        metrics.density = guiScale * 0.5f;
        metrics.densityDpi = (int) (metrics.density * DisplayMetrics.DENSITY_DEFAULT);
        metrics.scaledDensity = metrics.density * mFontScale;
        post(() -> {
            mContext.getResources().updateConfiguration(mContext.getResources().getConfiguration(), metrics);
            if (mRoot != null) {
                mRoot.setFrame(width, height);
            }
        });
    }

    // ---- input (main thread) ----

    void onCursorMove(float x, float y) {
        ViewRootImpl root = mRoot;
        if (root == null) {
            return;
        }
        final long now = Core.timeNanos();
        MotionEvent event = MotionEvent.obtain(now, MotionEvent.ACTION_HOVER_MOVE, x, y, 0);
        root.enqueueInputEvent(event);
        if (mButtonState != 0) {
            event = MotionEvent.obtain(now, MotionEvent.ACTION_MOVE, 0, x, y, 0, mButtonState, 0);
            root.enqueueInputEvent(event);
        }
    }

    void onMouseButton(float x, float y, int button, boolean pressed, int mods) {
        ViewRootImpl root = mRoot;
        if (root == null || button < 0 || button > 4) {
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
        root.enqueueInputEvent(ev);
        if ((pressed && (buttonState ^ actionButton) == 0) || (!pressed && buttonState == 0)) {
            ev = MotionEvent.obtain(now, pressed ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP,
                    actionButton, x, y, mods, buttonState, 0);
            root.enqueueInputEvent(ev);
        }
    }

    void onScroll(float x, float y, float hAmount, float vAmount, int mods) {
        ViewRootImpl root = mRoot;
        if (root == null) {
            return;
        }
        MotionEvent event = MotionEvent.obtain(Core.timeNanos(), MotionEvent.ACTION_SCROLL, x, y, mods);
        event.setAxisValue(MotionEvent.AXIS_HSCROLL, hAmount);
        event.setAxisValue(MotionEvent.AXIS_VSCROLL, vAmount);
        root.enqueueInputEvent(event);
    }

    public void onPreKeyInput(int glfwKey, int lwjglKey, boolean pressed, boolean repeat, int mods) {
        MuiModApi.dispatchOnPreKeyInput(glfwKey, lwjglKey, pressed, repeat, mods);
        if (!pressed || repeat || !ModernUIFrameworkConfig.isDeveloperMode()) {
            return;
        }
        if ((mods & KeyEvent.META_CTRL_ON) == 0 || (mods & KeyEvent.META_SHIFT_ON) == 0) {
            return;
        }
        switch (glfwKey) {
            case GLFW_KEY_Y -> takeScreenshot();
            case GLFW_KEY_N -> {
                if (mDecor != null) {
                    mDecor.postInvalidate();
                }
            }
            case GLFW_KEY_P -> dump();
            case GLFW_KEY_O -> mNoRender = !mNoRender;
            case GLFW_KEY_M -> BlurHandler.INSTANCE.toggleRadialBlur();
            case GLFW_KEY_F -> System.gc();
            case GLFW_KEY_T -> ModernTextEngine.getInstance().dumpLayoutCache();
            case GLFW_KEY_G -> ModernTextEngine.getInstance().getGlyphManager().dumpAtlasesToDisk();
        }
    }

    void onKey(int glfwKey, int scancode, boolean pressed, boolean repeat, int mods) {
        ViewRootImpl root = mRoot;
        if (root == null) {
            return;
        }
        KeyEvent event = KeyEvent.obtain(Core.timeNanos(),
                pressed ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP,
                glfwKey, repeat ? 1 : 0, mods, scancode, 0);
        root.enqueueInputEvent(event);
    }

    void onCharTyped(char ch) {
        ViewRootImpl root = mRoot;
        if (root == null || ch < ' ' || ch == '\u007F') {
            return;
        }
        mCharInputBuffer.append(ch);
        final String input = mCharInputBuffer.toString();
        mCharInputBuffer.setLength(0);
        Message msg = Message.obtain(root.mHandler, () -> {
            if (mDecor != null && mDecor.findFocus() instanceof EditText text) {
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

    boolean isEditingText() {
        return mDecor != null && mDecor.findFocus() instanceof EditText;
    }

    void addRawDrawHandlerOperation(@Nonnull MinecraftDrawHandler.Operation op) {
        ViewRootImpl root = mRoot;
        if (root != null) {
            root.addRawDrawHandlerOperation(op);
        }
    }

    private void setCursor(int pointerType) {
        final int shape = switch (pointerType) {
            case PointerIcon.TYPE_TEXT -> SDLMouse.SDL_SYSTEM_CURSOR_TEXT;
            case PointerIcon.TYPE_HAND -> SDLMouse.SDL_SYSTEM_CURSOR_POINTER;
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

    // ---- debug & screenshot ----

    @MainThread
    public void takeScreenshot() {
        ViewRootImpl root = mRoot;
        if (root == null) {
            return;
        }
        ImageProxy surface = root.getLayer();
        if (surface == null) {
            return;
        }
        if (!(surface.getImage() instanceof GLTexture layer)) {
            surface.unref();
            return;
        }
        final int width = layer.getWidth();
        final int height = layer.getHeight();
        final Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Format.RGBA_8888);
        bitmap.setPremultiplied(true);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, layer.getHandle());
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bitmap.getAddress());
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundTexture);
        surface.unref();

        CompletableFuture.runAsync(() -> {
            Bitmap converted = Bitmap.createBitmap(width, height, Bitmap.Format.RGBA_8888);
            converted.setPremultiplied(false);
            try (bitmap) {
                // flip vertically (our GraniteSurface uses kLowerLeft origin) while unpremultiplying
                int[] row = new int[width];
                for (int y = 0; y < height; y++) {
                    bitmap.getPixels(row, 0, width, 0, height - 1 - y, width, 1);
                    for (int x = 0; x < width; x++) {
                        int c = row[x];
                        int a = c >>> 24;
                        if (a > 0 && a < 255) {
                            int r = Math.min(255, ((c >> 16) & 0xFF) * 255 / a);
                            int g = Math.min(255, ((c >> 8) & 0xFF) * 255 / a);
                            int b = Math.min(255, (c & 0xFF) * 255 / a);
                            row[x] = (a << 24) | (r << 16) | (g << 8) | b;
                        }
                    }
                    converted.setPixels(row, 0, width, 0, y, width, 1);
                }
            }
            try (converted) {
                File dir = new File(mMinecraft.mcDataDir, "screenshots");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                String stamp = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss", Locale.ROOT).format(new Date());
                File out = new File(dir, "modernui_" + stamp + ".png");
                converted.saveToFile(Bitmap.SaveFormat.PNG, 0, out);
                ModernUI.LOGGER.info(MARKER, "Saved UI screenshot to {}", out.getAbsolutePath());
                MainThreadExecutor.post(() -> {
                    if (mMinecraft.ingameGUI != null) {
                        mMinecraft.ingameGUI.getChatGUI().printChatMessage(
                                new ChatComponentText(EnumChatFormatting.GRAY + "Saved UI screenshot: " + out.getName()));
                    }
                });
            } catch (IOException e) {
                ModernUI.LOGGER.warn(MARKER, "Failed to save UI screenshot", e);
            }
        });
    }

    public void dump() {
        StringBuilder builder = new StringBuilder();
        try (var w = new PrintWriter(new StringBuilderWriter(builder))) {
            dump(w, true);
        }
        String str = builder.toString();
        if (mMinecraft.theWorld != null && mMinecraft.ingameGUI != null) {
            mMinecraft.ingameGUI.getChatGUI().printChatMessage(
                    new ChatComponentText(EnumChatFormatting.GRAY + str));
        }
        ModernUI.LOGGER.info(MARKER, str);
    }

    public void dump(@Nonnull PrintWriter pw, boolean fragments) {
        pw.println(">>> Modern UI dump data <<<");
        pw.print("Container: ");
        Container container = mMinecraft.thePlayer != null ? mMinecraft.thePlayer.openContainer : null;
        pw.println(container != null ? container.getClass().getSimpleName() : null);

        GuiScreen screen = mMinecraft.currentScreen;
        if (screen != null) {
            pw.print("Screen: ");
            pw.println(screen.getClass().getName());
        }

        if (fragments && mFragmentController != null) {
            mFragmentController.getFragmentManager().dump("", null, pw);
        }

        int coreN = LayoutCache.getSize();
        int coreMem = LayoutCache.getMemoryUsage();
        pw.printf("LayoutCore: Count=%d, Size=%s (%d bytes)%n",
                coreN, TextUtils.binaryCompact(coreMem), coreMem);
        pw.printf("Shaders: OptiFine=%s, IrisApi=%s, Active=%s, RadialBlur=%s%n",
                OptiFineIntegration.isOptiFineLoaded(),
                IrisApiIntegration.isIrisApiLoaded(),
                ModernUI.areShadersEnabled(),
                BlurHandler.INSTANCE.isRadialBlurActive());

        MuiModApi.dispatchOnDebugDump(pw);
    }

    // ---- render (main thread) ----

    @RenderThread
    public void render(int mouseX, int mouseY, float partialTicks) {
        renderInternal(true, mouseX, mouseY, partialTicks);
    }

    private void renderInternal(boolean drawLayer, int mouseX, int mouseY, float partialTicks) {
        ViewRootImpl root = mRoot;
        if (root == null) {
            return;
        }
        if (drawLayer) {
            mDrawnThisFrame = true;
            if (mNoRender) {
                return;
            }
        }
        final ImmediateContext context = Core.requireImmediateContext();

        Recording recording;
        ImageProxy layer;
        synchronized (root.mRenderLockRef) {
            layer = root.mSurface != null ? RefCnt.create(root.mSurface.getBackingTarget()) : null;
            recording = root.mLastFrameTask;
            root.mLastFrameTask = null;
            for (int i = 0; i < root.mPendingRawDrawHandlerOperations.size(); i++) {
                var operation = root.mPendingRawDrawHandlerOperations.get(i);
                switch (operation.mOp) {
                    case MinecraftDrawHandler.Operation.OP_ADD -> root.mRawDrawHandlers.add(operation.mTarget);
                    case MinecraftDrawHandler.Operation.OP_REMOVE -> root.mRawDrawHandlers.remove(operation.mTarget);
                    case MinecraftDrawHandler.Operation.OP_UPDATE -> operation.mTarget.syncProperties();
                }
            }
            root.mPendingRawDrawHandlerOperations.clear();
            root.mRenderLockRef.notifyAll();
        }

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_ALL_ATTRIB_BITS);
        final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        final int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        final int vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try {
            // Reset legacy compatibility-profile GL states that Arc3D Granite (Core Profile)
            // does not manage. Minecraft 1.7.10 leaves GL_ALPHA_TEST enabled (alpha > 0.1),
            // which discards alpha=0 fragments emitted by partial-rect BlendMode.CLEAR draws
            // and causes previous frames / fragment transitions to ghost permanently.
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_COLOR_LOGIC_OP);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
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

        if (drawLayer && mScreen != null && !root.mRawDrawHandlers.isEmpty()) {
            double guiScale = new ScaledResolution(mMinecraft, mMinecraft.displayWidth, mMinecraft.displayHeight)
                    .getScaleFactor();
            for (var handler : root.mRawDrawHandlers) {
                handler.render(mouseX, mouseY, partialTicks, guiScale);
            }
        }
    }

    private void blit(int texture) {
        final ScaledResolution res = new ScaledResolution(mMinecraft, mMinecraft.displayWidth, mMinecraft.displayHeight);
        final double w = mMinecraft.displayWidth / (double) res.getScaleFactor();
        final double h = mMinecraft.displayHeight / (double) res.getScaleFactor();

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(0.0, h, 0.0, 0.0, 0.0);
        tessellator.addVertexWithUV(w, h, 0.0, 1.0, 0.0);
        tessellator.addVertexWithUV(w, 0.0, 0.0, 1.0, 1.0);
        tessellator.addVertexWithUV(0.0, 0.0, 0.0, 0.0, 1.0);
        tessellator.draw();

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    /**
     * The application context of Modern UI views.
     */
    private final class MuiContext extends icyllis.modernui.ModernUI {

        MuiContext() {
            setTheme(R.style.Theme_Material3_Dark);
            getTheme().applyStyle(R.style.ThemeOverlay_Material3_Dark_Rust, true);
        }

        @Nonnull
        @Override
        protected Locale onGetSelectedLocale() {
            if (mMinecraft.getLanguageManager() != null &&
                    mMinecraft.getLanguageManager().getCurrentLanguage() != null) {
                String code = mMinecraft.getLanguageManager().getCurrentLanguage().getLanguageCode();
                if (code != null && !code.isEmpty()) {
                    return Locale.forLanguageTag(code.replace('_', '-'));
                }
            }
            return super.onGetSelectedLocale();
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
     * Root of the view hierarchy on the UI thread.
     */
    @UiThread
    private final class ViewRootImpl extends ViewRoot {

        private final Rect mGlobalRect = new Rect();

        ContextMenuBuilder mContextMenu;
        MenuHelper mContextMenuHelper;

        GraniteSurface mSurface;
        Recording mLastFrameTask;
        private long mLastUiPurgeNanos;

        final Object mRenderLockRef = mRenderLock;

        final ArrayList<MinecraftDrawHandler.Operation> mPendingRawDrawHandlerOperations = new ArrayList<>();
        final ArrayList<MinecraftDrawHandler> mRawDrawHandlers = new ArrayList<>();

        @Override
        protected boolean dispatchTouchEvent(MotionEvent event) {
            if (mScreen != null && event.getAction() == MotionEvent.ACTION_DOWN) {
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
            final MuiScreen screen = mScreen;
            if (screen != null && event.getAction() == KeyEvent.ACTION_DOWN) {
                final boolean back;
                if (screen.getCallback() != null) {
                    back = screen.getCallback().isBackKey(event.getKeyCode(), event);
                } else if (screen.isMenuScreen()) {
                    if (event.getKeyCode() == KeyEvent.KEY_ESCAPE) {
                        back = true;
                    } else {
                        int invKey = mMinecraft.gameSettings.keyBindInventory.getKeyCode();
                        back = invKey > 0 && event.getScanCode() == invKey;
                    }
                } else {
                    back = event.getKeyCode() == KeyEvent.KEY_ESCAPE;
                }
                if (back) {
                    View v = mDecor.findFocus();
                    if (v instanceof EditText) {
                        if (event.getKeyCode() == KeyEvent.KEY_ESCAPE) {
                            v.clearFocus();
                        }
                    } else {
                        mOnBackPressedDispatcher.onBackPressed();
                    }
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
                try {
                    while (mLastFrameTask == task && mRunning) {
                        mRenderLock.wait(1000);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            long now = System.nanoTime();
            if (now - mLastUiPurgeNanos >= 20_000_000_000L) {
                mLastUiPurgeNanos = now;
                Core.requireUiRecordingContext().performDeferredCleanup(120_000);
            }
        }

        @Nullable
        private ImageProxy getLayer() {
            synchronized (mRenderLock) {
                return mSurface != null ? RefCnt.create(mSurface.getBackingTarget()) : null;
            }
        }

        void addRawDrawHandlerOperation(MinecraftDrawHandler.Operation op) {
            synchronized (mRenderLock) {
                mPendingRawDrawHandlerOperations.add(op);
            }
        }

        @Override
        public void playSoundEffect(int effectId) {
            if (effectId == SoundEffectConstants.CLICK && ModernUIFrameworkConfig.VIEW.uiSounds) {
                Core.postOnMainThread(() -> {
                    if (mMinecraft.getSoundHandler() != null) {
                        mMinecraft.getSoundHandler().playSound(
                                PositionedSoundRecord.func_147674_a(BUTTON_CLICK_1, 1.0f));
                    }
                });
            }
        }

        @Override
        protected void applyPointerIcon(int pointerType) {
            Core.postOnMainThread(() -> setCursor(pointerType));
        }

        @Override
        public boolean performHapticFeedback(int effectId, boolean always) {
            return false;
        }

        @Override
        public boolean showContextMenuForChild(View originalView, float x, float y) {
            if (mContextMenuHelper != null) {
                mContextMenuHelper.dismiss();
                mContextMenuHelper = null;
            }
            if (mContextMenu == null) {
                mContextMenu = new ContextMenuBuilder(mContext);
            } else {
                mContextMenu.clearAll();
            }
            final MenuHelper helper;
            final boolean isPopup = !Float.isNaN(x) && !Float.isNaN(y);
            if (isPopup) {
                helper = mContextMenu.showPopup(mContext, originalView, x, y);
            } else {
                helper = mContextMenu.showPopup(mContext, originalView, 0, 0);
            }
            mContextMenuHelper = helper;
            return helper != null;
        }
    }

    @UiThread
    private final class HostCallbacks extends FragmentHostCallback<Object>
            implements ViewModelStoreOwner, OnBackPressedDispatcherOwner {

        HostCallbacks() {
            super(mContext, new Handler(Looper.myLooper()));
        }

        @Nullable
        @Override
        public Object onGetHost() {
            return null;
        }

        @Nullable
        @Override
        public View onFindViewById(int id) {
            return mDecor.findViewById(id);
        }

        @Nonnull
        @Override
        public ViewModelStore getViewModelStore() {
            return mViewModelStore;
        }

        @Nonnull
        @Override
        public OnBackPressedDispatcher getOnBackPressedDispatcher() {
            return mOnBackPressedDispatcher;
        }

        @Nonnull
        @Override
        public Lifecycle getLifecycle() {
            return mFragmentLifecycleRegistry;
        }
    }
}
