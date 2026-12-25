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

import icyllis.modernui.mc.text.TextLayoutEngine;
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

    public static final int MAX_GUI_SCALE = 8;

    // config value: use Modern UI's responsive Auto GUI scale calculation
    public static volatile boolean sUseNewGuiScale = true;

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
     * Computes packed GUI scales {@code (min << 8) | (auto << 4) | max} for the given framebuffer size.
     * When {@link #sUseNewGuiScale} is enabled, uses Modern UI 3.12's responsive Auto scale algorithm
     * (e.g. 4x on 2K and 6x on 4K instead of vanilla's 6x and 8x/9x).
     */
    public static int calcGuiScales(int framebufferWidth, int framebufferHeight) {
        if (framebufferWidth <= 0 || framebufferHeight <= 0) {
            return (1 << 8) | (2 << 4) | 2;
        }
        if (sUseNewGuiScale) {
            double w = framebufferWidth / 16.0;
            double h = framebufferHeight / 9.0;
            double base = Math.min(w, h);

            int det = (int) (Math.min(framebufferWidth, h * 12.0) / 320.0);
            int min = 1;
            int max = MathHelper.clamp(det, 1, MAX_GUI_SCALE);
            int autoMin = det >= 2 ? MathHelper.clamp((int) (base / 64.0), 2, MAX_GUI_SCALE) : 1;

            int auto;
            if (det >= 2) {
                double step = base > 216.0 ? 42.0 : base > 120.0 ? 36.0 : 30.0;
                int i = Math.max((int) (base / step), 1);
                int j = (int) (Math.max(w, h) / step);
                double v1 = base / (i * 30.0);
                if (v1 > 42.0 / 30.0 || j > i) {
                    auto = MathHelper.clamp(i + 1, autoMin, max);
                } else {
                    auto = MathHelper.clamp(i, autoMin, max);
                }
            } else {
                auto = max;
            }
            return (min << 8) | (auto << 4) | max;
        }
        int max = 1;
        while (framebufferWidth / (max + 1) >= 320 && framebufferHeight / (max + 1) >= 240) {
            max++;
        }
        max = MathHelper.clamp(max, 1, MAX_GUI_SCALE);
        return (1 << 8) | (max << 4) | max;
    }

    /**
     * Returns the largest GUI scale for the current window size.
     */
    public static int computeMaxScale(@Nonnull Minecraft mc) {
        return calcGuiScales(mc.displayWidth, mc.displayHeight) & 0xF;
    }

    /**
     * Returns the effective GUI scale factor for the given option value.
     */
    public static int computeScale(@Nonnull Minecraft mc, int guiScale) {
        int packed = calcGuiScales(mc.displayWidth, mc.displayHeight);
        int min = (packed >> 8) & 0xF;
        int auto = (packed >> 4) & 0xF;
        int max = packed & 0xF;
        int scale = guiScale == 0 ? auto : MathHelper.clamp(guiScale, min, max);
        // Only restrict Unicode mode to even scales when the vanilla bitmap font is in use.
        if (!(sUseNewGuiScale && TextLayoutEngine.sEnabled) && mc.isUnicode() && scale % 2 != 0 && scale != 1) {
            scale--;
        }
        return scale;
    }

    private void updateText(@Nonnull Minecraft mc) {
        String name = I18n.format("options.guiScale");
        if (mValue == 0) {
            displayString = name + ": " + I18n.format("options.guiScale.auto") +
                    " (" + computeScale(mc, 0) + ")";
        } else {
            int actual = computeScale(mc, mValue);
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
