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

import net.minecraft.client.Minecraft;

/**
 * A float value animated towards a target with a decelerate interpolator.
 */
public final class Animation {

    private final int mDuration;
    private float mStart;
    private float mTarget;
    private long mStartTime;

    public Animation(float value, int durationMillis) {
        mStart = mTarget = value;
        mDuration = durationMillis;
    }

    /**
     * Animates to the target, from the current value.
     */
    public void animateTo(float target) {
        if (target != mTarget) {
            mStart = get();
            mTarget = target;
            mStartTime = Minecraft.getSystemTime();
        }
    }

    /**
     * Jumps to the value without animation.
     */
    public void set(float value) {
        mStart = mTarget = value;
    }

    public float getTarget() {
        return mTarget;
    }

    public float get() {
        if (mStart == mTarget || mDuration <= 0) {
            return mTarget;
        }
        float p = (Minecraft.getSystemTime() - mStartTime) / (float) mDuration;
        if (p >= 1) {
            mStart = mTarget;
            return mTarget;
        }
        p = 1 - (1 - p) * (1 - p);
        return mStart + (mTarget - mStart) * p;
    }
}
