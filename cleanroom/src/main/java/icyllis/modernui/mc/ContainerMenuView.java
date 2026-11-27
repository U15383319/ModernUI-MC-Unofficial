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

import icyllis.modernui.annotation.RenderThread;
import icyllis.modernui.core.Context;
import icyllis.modernui.view.MotionEvent;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * A {@link MinecraftSurfaceView} that displays a Minecraft 1.12.2 {@link Container}'s slots
 * inside a Modern UI view hierarchy, with optional slot backgrounds, hover highlight,
 * Modern UI item tooltips, and click callbacks.
 * <p>
 * For full vanilla inventory interaction (shift-click, drag-split, JEI/HEI integration),
 * prefer hosting your fragment in {@link MenuScreen}. Use {@code ContainerMenuView} when you
 * want to embed a container preview or custom slot layout directly inside a Modern UI view tree.
 */
public class ContainerMenuView extends MinecraftSurfaceView {

    /**
     * Optional callback invoked on the UI thread when a slot inside this view is clicked.
     */
    @FunctionalInterface
    public interface OnSlotClickListener {
        void onSlotClick(@Nonnull ContainerMenuView view, @Nonnull Slot slot, int button);
    }

    private volatile Container mContainer;
    private volatile boolean mDrawSlotBackground = true;
    private volatile boolean mShowTooltips = true;
    private volatile int mSlotBgColor = 0x5522262E;
    private volatile int mSlotBorderColor = 0x80606878;
    private volatile int mSlotHoverColor = 0x66FFFFFF;
    private volatile float mSlotScale = 1.0f;

    @Nullable
    private OnSlotClickListener mOnSlotClickListener;
    @Nullable
    private volatile Slot mHoveredSlot;

    // Logical bounds of the container's slots in vanilla GUI pixels
    private int mMinSlotX;
    private int mMinSlotY;
    private int mContentGuiWidth;
    private int mContentGuiHeight;

    public ContainerMenuView(@Nonnull Context context) {
        super(context);
        setClickable(true);
        setRenderer(new ContainerRenderer());
    }

    /**
     * Binds a {@link Container} to this view and requests layout recalculation.
     */
    public void setContainer(@Nullable Container container) {
        mContainer = container;
        mHoveredSlot = null;
        recomputeSlotBounds();
        requestLayout();
        invalidate();
    }

    @Nullable
    public Container getContainer() {
        return mContainer;
    }

    /**
     * Sets the visual scale factor relative to vanilla 16x16 slot coordinates (default {@code 1.0f}).
     */
    public void setSlotScale(float scale) {
        mSlotScale = Math.max(0.5f, Math.min(scale, 4.0f));
        requestLayout();
        invalidate();
    }

    public float getSlotScale() {
        return mSlotScale;
    }

    public void setDrawSlotBackground(boolean drawSlotBackground) {
        mDrawSlotBackground = drawSlotBackground;
    }

    public void setShowTooltips(boolean showTooltips) {
        mShowTooltips = showTooltips;
    }

    public void setSlotColors(int backgroundColor, int borderColor, int hoverColor) {
        mSlotBgColor = backgroundColor;
        mSlotBorderColor = borderColor;
        mSlotHoverColor = hoverColor;
    }

    public void setOnSlotClickListener(@Nullable OnSlotClickListener listener) {
        mOnSlotClickListener = listener;
    }

    @Nullable
    public Slot getHoveredSlot() {
        return mHoveredSlot;
    }

    private void recomputeSlotBounds() {
        Container container = mContainer;
        if (container == null || container.inventorySlots.isEmpty()) {
            mMinSlotX = 0;
            mMinSlotY = 0;
            mContentGuiWidth = 0;
            mContentGuiHeight = 0;
            return;
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (Slot slot : container.inventorySlots) {
            if (!slot.isEnabled()) {
                continue;
            }
            minX = Math.min(minX, slot.xPos);
            minY = Math.min(minY, slot.yPos);
            maxX = Math.max(maxX, slot.xPos + 16);
            maxY = Math.max(maxY, slot.yPos + 16);
        }
        if (minX == Integer.MAX_VALUE) {
            mMinSlotX = 0;
            mMinSlotY = 0;
            mContentGuiWidth = 0;
            mContentGuiHeight = 0;
        } else {
            // 1px outer frame around each 16x16 slot -> 18x18 slot cell
            mMinSlotX = minX - 1;
            mMinSlotY = minY - 1;
            mContentGuiWidth = (maxX - minX) + 2;
            mContentGuiHeight = (maxY - minY) + 2;
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        recomputeSlotBounds();
        // 1 vanilla GUI pixel == 2 dp in Modern UI (base density = guiScale * 0.5)
        int desiredWidth = dp(mContentGuiWidth * 2.0f * mSlotScale) + getPaddingLeft() + getPaddingRight();
        int desiredHeight = dp(mContentGuiHeight * 2.0f * mSlotScale) + getPaddingTop() + getPaddingBottom();
        int width = resolveSizeAndState(Math.max(desiredWidth, getSuggestedMinimumWidth()), widthMeasureSpec, 0);
        int height = resolveSizeAndState(Math.max(desiredHeight, getSuggestedMinimumHeight()), heightMeasureSpec, 0);
        setMeasuredDimension(width, height);
    }

    @Override
    public boolean onTouchEvent(@Nonnull MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            OnSlotClickListener listener = mOnSlotClickListener;
            Slot hovered = mHoveredSlot;
            if (listener != null && hovered != null) {
                listener.onSlotClick(this, hovered, event.getActionButton());
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    /**
     * Renders a single slot's background cell. Subclasses may override to draw custom textures.
     */
    @RenderThread
    protected void onDrawSlotBackground(@Nonnull Slot slot, float x, float y, float size, boolean hovered) {
        if (mDrawSlotBackground) {
            ContainerDrawHelper.fillRect(x - 1.0f, y - 1.0f, x + size + 1.0f, y + size + 1.0f, mSlotBgColor);
            ContainerDrawHelper.strokeRect(x - 1.0f, y - 1.0f, x + size + 1.0f, y + size + 1.0f, 1.0f, mSlotBorderColor);
        }
    }

    /**
     * Renders a single slot's item stack and hover highlight.
     */
    @RenderThread
    protected void onDrawSlot(@Nonnull Slot slot, float x, float y, float size, boolean hovered) {
        ItemStack stack = slot.getStack();
        if (!stack.isEmpty()) {
            ContainerDrawHelper.drawItem(stack, x, y, size);
        }
        if (hovered) {
            GlStateManager.disableDepth();
            ContainerDrawHelper.fillRect(x, y, x + size, y + size, mSlotHoverColor);
            GlStateManager.enableDepth();
        }
    }

    private final class ContainerRenderer implements Renderer {

        @Override
        public void onSurfaceChanged(int width, int height) {
        }

        @Override
        public void onDraw(int mouseX, int mouseY, float partialTicks, double guiScale, float alpha) {
            Container container = mContainer;
            if (container == null) {
                mHoveredSlot = null;
                return;
            }
            final List<Slot> slots = container.inventorySlots;
            if (slots.isEmpty()) {
                mHoveredSlot = null;
                return;
            }
            final float originX = (float) (mWindowSpaceLeft / guiScale);
            final float originY = (float) (mWindowSpaceTop / guiScale);
            final float padL = (float) (getPaddingLeft() / guiScale);
            final float padT = (float) (getPaddingTop() / guiScale);
            final float scale = mSlotScale;
            final float slotSize = ContainerDrawHelper.STANDARD_ITEM_SIZE * scale;
            final float localMouseX = mouseX - originX;
            final float localMouseY = mouseY - originY;

            Slot hovered = null;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (!slot.isEnabled()) {
                    continue;
                }
                float sx = padL + (slot.xPos - mMinSlotX) * scale;
                float sy = padT + (slot.yPos - mMinSlotY) * scale;
                boolean isHover = localMouseX >= sx - 1.0f && localMouseX < sx + slotSize + 1.0f
                        && localMouseY >= sy - 1.0f && localMouseY < sy + slotSize + 1.0f;
                if (isHover) {
                    hovered = slot;
                }
                onDrawSlotBackground(slot, sx, sy, slotSize, isHover);
                onDrawSlot(slot, sx, sy, slotSize, isHover);
            }
            mHoveredSlot = hovered;

            if (mShowTooltips && hovered != null && !hovered.getStack().isEmpty()) {
                // Draw tooltip in screen coordinates (undo local view translation temporarily)
                GlStateManager.pushMatrix();
                GlStateManager.translate(-originX, -originY, 0.0f);
                try {
                    ContainerDrawHelper.drawItemTooltip(hovered.getStack(), mouseX, mouseY);
                } finally {
                    GlStateManager.popMatrix();
                }
            }
        }
    }
}
