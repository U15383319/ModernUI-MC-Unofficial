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
 * Scroll smoothly in one orientation.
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

    public void update(long time) {
        if (currValue != targetValue) {
            float p = duration <= 0 ? 1 : Math.min((float) (time - startTime) / duration, 1);
            p = 1.0f - (1.0f - p) * (1.0f - p);
            currValue = startValue + (targetValue - startValue) * p;
            listener.onScrollAmountUpdated(this, currValue);
        }
    }

    public void setMaxScroll(float max) {
        maxValue = Math.max(max, 0);
    }

    public float getCurrValue() {
        return currValue;
    }

    public boolean scrollBy(float delta) {
        return scrollTo(targetValue + delta);
    }

    public boolean scrollTo(float target) {
        long lastTime = startTime;
        startTime = getElapsedTime();
        startValue = currValue;
        targetValue = Math.max(0, Math.min(target, maxValue));
        if (startValue == targetValue) {
            return false;
        }
        float dis = Math.abs(targetValue - currValue);
        if (dis > 120.0) {
            duration = (int) (Math.sqrt(dis / 120.0) * 200.0);
        } else {
            duration = 200;
        }
        float det = startTime - lastTime;
        if (det < 120.0) {
            duration *= (det / 600.0f) + 0.8f;
        }
        return true;
    }

    public void reset(float value) {
        startValue = targetValue = currValue = value;
    }

    public void abortAnimation() {
        startValue = currValue = targetValue;
        listener.onScrollAmountUpdated(this, currValue);
    }

    public boolean isScrolling() {
        return currValue != targetValue;
    }

    @FunctionalInterface
    public interface IListener {
        void onScrollAmountUpdated(ScrollController controller, float amount);
    }
}
