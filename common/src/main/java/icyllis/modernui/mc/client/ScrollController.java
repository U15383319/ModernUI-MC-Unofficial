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

import net.minecraft.client.Minecraft;

import javax.annotation.Nonnull;

/**
 * Scroll smoothly in one orientation. This is only used for Minecraft vanilla
 * and Forge as a compatibility component.
 */
public class ScrollController {

    private float startValue;
    private float targetValue;

    private float maxValue;

    private float currValue;

    private long startTime;
    private int duration;

    @Nonnull
    private final IListener listener;

    public ScrollController(@Nonnull IListener listener) {
        this.listener = listener;
    }

    public static long getElapsedTime() {
        return Minecraft.getSystemTime();
    }

    /**
     * Compute and update the scroll offset
     *
     * @param time current drawing time
     */
    public void update(long time) {
        if (currValue != targetValue) {
            float p = duration <= 0 ? 1 : Math.min((float) (time - startTime) / duration, 1);
            // decelerate interpolator
            p = 1.0f - (1.0f - p) * (1.0f - p);
            currValue = startValue + (targetValue - startValue) * p;
            listener.onScrollAmountUpdated(this, currValue);
        }
    }

    /**
     * Set max value can scroll
     *
     * @param max scroll range
     */
    public void setMaxScroll(float max) {
        maxValue = Math.max(max, 0);
    }

    /**
     * Get current scroll amount
     *
     * @return current scroll amount
     */
    public float getCurrValue() {
        return currValue;
    }

    /**
     * Start a scroll with changes
     *
     * @param delta the change from previous target to new target
     */
    public boolean scrollBy(float delta) {
        return scrollTo(targetValue + delta);
    }

    /**
     * Start a scroll with targets
     *
     * @param target the target scroll amount
     */
    public boolean scrollTo(float target) {
        long lastTime = startTime;
        startTime = getElapsedTime();
        startValue = currValue;
        targetValue = Math.max(0, Math.min(target, maxValue));
        if (startValue == targetValue) {
            return false;
        }

        // smooth
        float dis = Math.abs(targetValue - currValue);
        if (dis > 120.0) {
            duration = (int) (Math.sqrt(dis / 120.0) * 200.0);
        } else {
            duration = 200;
        }
        // fast scroll
        float det = startTime - lastTime;
        if (det < 120.0) {
            duration *= (det / 600.0f) + 0.8f;
        }
        return true;
    }

    /**
     * Jump to the given value immediately without animation and without notifying the listener.
     * Used when the scroll amount is changed by others (e.g. dragging the scroll bar).
     */
    public void reset(float value) {
        startValue = targetValue = currValue = value;
    }

    /**
     * Aborts the animation and jumps to the target value, notifying the listener.
     */
    public void abortAnimation() {
        startValue = currValue = targetValue;
        listener.onScrollAmountUpdated(this, currValue);
    }

    public boolean isScrolling() {
        return currValue != targetValue;
    }

    @FunctionalInterface
    public interface IListener {

        /**
         * Apply the scroll value to listener
         *
         * @param controller scroller to call the method
         * @param amount     current scroll amount
         */
        void onScrollAmountUpdated(ScrollController controller, float amount);
    }
}
