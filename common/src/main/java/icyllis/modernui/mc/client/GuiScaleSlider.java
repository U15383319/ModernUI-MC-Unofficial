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
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nonnull;

/**
 * Replaces the vanilla GUI scale button (Auto, Small, Normal, Large) with a slider
 * that covers every scale available for the current window size: Auto, 1, 2, 3, ...
 * The new scale is applied when the mouse is released, then the video settings
 * screen re-layouts itself.
 */
public class GuiScaleSlider extends GuiButton {

    private int mValue;
    private int mMaxValue;
    private boolean mDragging;

    public GuiScaleSlider(int buttonId, int x, int y) {
        super(buttonId, x, y, 150, 20, "");
        Minecraft mc = Minecraft.getMinecraft();
        mMaxValue = computeMaxScale(mc);
        mValue = MathHelper.clamp(mc.gameSettings.guiScale, 0, mMaxValue);
        updateText(mc);
    }

    /**
     * Returns the largest GUI scale for the current window size, the same rule as
     * {@link net.minecraft.client.gui.ScaledResolution}.
     */
    public static int computeMaxScale(@Nonnull Minecraft mc) {
        int scale = 1;
        while (mc.displayWidth / (scale + 1) >= 320 && mc.displayHeight / (scale + 1) >= 240) {
            scale++;
        }
        return scale;
    }

    /**
     * Returns the scale factor that will be used for the given GUI scale option.
     */
    private static int computeScale(@Nonnull Minecraft mc, int guiScale, int maxScale) {
        int scale = guiScale == 0 ? maxScale : Math.min(guiScale, maxScale);
        if (mc.isUnicode() && scale % 2 != 0 && scale != 1) {
            scale--;
        }
        return scale;
    }

    private void updateText(@Nonnull Minecraft mc) {
        String name = I18n.format("options.guiScale");
        if (mValue == 0) {
            displayString = name + ": " + I18n.format("options.guiScale.auto") +
                    " (" + computeScale(mc, 0, mMaxValue) + ")";
        } else {
            int actual = computeScale(mc, mValue, mMaxValue);
            displayString = name + ": " + (actual == mValue ? String.valueOf(mValue) : mValue + " (" + actual + ")");
        }
    }

    private float getSliderValue() {
        return mMaxValue == 0 ? 0 : (float) mValue / mMaxValue;
    }

    private void setValueFromMouse(Minecraft mc, int mouseX) {
        float p = MathHelper.clamp((float) (mouseX - (x + 4)) / (float) (width - 8), 0.0F, 1.0F);
        int value = Math.round(p * mMaxValue);
        if (value != mValue) {
            mValue = value;
            updateText(mc);
        }
    }

    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0;
    }

    @Override
    protected void mouseDragged(@Nonnull Minecraft mc, int mouseX, int mouseY) {
        if (visible) {
            if (mDragging) {
                setValueFromMouse(mc, mouseX);
            }
            mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            int knob = x + (int) (getSliderValue() * (float) (width - 8));
            drawTexturedModalRect(knob, y, 0, 66, 4, 20);
            drawTexturedModalRect(knob + 4, y, 196, 66, 4, 20);
        }
    }

    @Override
    public boolean mousePressed(@Nonnull Minecraft mc, int mouseX, int mouseY) {
        if (super.mousePressed(mc, mouseX, mouseY)) {
            // the window may have been resized
            mMaxValue = computeMaxScale(mc);
            setValueFromMouse(mc, mouseX);
            mDragging = true;
            return true;
        }
        return false;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        if (mDragging) {
            mDragging = false;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.gameSettings.guiScale != mValue) {
                // the video settings screen will re-layout after this
                mc.gameSettings.guiScale = mValue;
                mc.gameSettings.saveOptions();
            }
        }
    }
}
