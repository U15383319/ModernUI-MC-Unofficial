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

package icyllis.modernui.mc.ui;

import icyllis.modernui.R;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.LinearLayout;
import net.minecraft.client.resources.I18n;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Expandable tooltip border configuration with presets and live {@link FourColorPicker}.
 */
public class TooltipBorderAccordion implements View.OnClickListener {

    public static final String[][] PRESET_COLORS = {
            {"#F0AADCF0", "#F0FFC3F7", "#F0BFF2B2", "#F0D27F3D"},
            {"#FFAADCF0", "#FFDAD0F4", "#FFFFC3F7", "#FFDAD0F4"},
            {"#FF28007F", "#FF28007F", "#FF14003F", "#FF14003F"},
            {"#FFE0E0E0", "#FFB0B0B0", "#FFFFFFFF", "#FFB0B0B0"}
    };

    private static final ModernUIConfig.Tooltip DEFAULTS = new ModernUIConfig.Tooltip();

    final ViewGroup mParent;
    final Runnable mOnChanged;

    LinearLayout mContent;
    FourColorPicker mColorPicker;
    final View[] mRoundedDependants = new View[4];

    public TooltipBorderAccordion(ViewGroup parent, Runnable onChanged) {
        mParent = parent;
        mOnChanged = onChanged;
    }

    @Override
    public void onClick(View v) {
        if (mContent != null) {
            mContent.setVisibility(mContent.getVisibility() == View.GONE
                    ? View.VISIBLE
                    : View.GONE);
            return;
        }
        addContent();
    }

    private void addContent() {
        var context = mParent.getContext();
        var t = ModernUIConfig.TOOLTIP;
        mContent = new LinearLayout(context);
        mContent.setOrientation(LinearLayout.VERTICAL);

        int ri = 0;
        new PreferencesFragment.BooleanOption(context, "modernui.center.tooltip.roundedShapes",
                () -> t.roundedShape,
                value -> {
                    t.roundedShape = value;
                    for (var v : mRoundedDependants) {
                        ThemeControl.setViewAndChildrenEnabled(v, value);
                    }
                })
                .setDefaultValue(DEFAULTS.roundedShape)
                .setOnChanged(mOnChanged)
                .create(mContent);

        mRoundedDependants[ri++] = new PreferencesFragment.FloatOption(context,
                "modernui.center.tooltip.borderWidth",
                () -> t.borderWidth,
                width -> {
                    t.borderWidth = width;
                    if (mColorPicker != null) {
                        mColorPicker.setBorderWidth(width.floatValue());
                    }
                })
                .setRange(0.5, 2.5, 100)
                .setDefaultValue(DEFAULTS.borderWidth)
                .setOnChanged(mOnChanged)
                .create(mContent, 4);

        mRoundedDependants[ri++] = new PreferencesFragment.FloatOption(context,
                "modernui.center.tooltip.cornerRadius",
                () -> t.cornerRadius,
                radius -> {
                    t.cornerRadius = radius;
                    if (mColorPicker != null) {
                        mColorPicker.setBorderRadius(radius.floatValue());
                    }
                })
                .setRange(0.0, 8.0, 10)
                .setDefaultValue(DEFAULTS.cornerRadius)
                .setOnChanged(mOnChanged)
                .create(mContent, 3);

        mRoundedDependants[ri++] = new PreferencesFragment.FloatOption(context,
                "modernui.center.tooltip.shadowRadius",
                () -> t.shadowRadius,
                v -> t.shadowRadius = v)
                .setRange(0.0, 32.0, 5)
                .setDefaultValue(DEFAULTS.shadowRadius)
                .setOnChanged(mOnChanged)
                .create(mContent, 4);

        mRoundedDependants[ri++] = new PreferencesFragment.FloatOption(context,
                "modernui.center.tooltip.shadowOpacity",
                () -> t.shadowOpacity,
                v -> t.shadowOpacity = v)
                .setRange(0.0, 1.0, 100)
                .setDefaultValue(DEFAULTS.shadowOpacity)
                .setOnChanged(mOnChanged)
                .create(mContent, 4);

        if (!t.roundedShape) {
            for (var v : mRoundedDependants) {
                ThemeControl.setViewAndChildrenEnabled(v, false);
            }
        }

        new PreferencesFragment.BooleanOption(context, "modernui.center.tooltip.adaptiveColors",
                () -> t.adaptiveColors, v -> t.adaptiveColors = v)
                .setDefaultValue(DEFAULTS.adaptiveColors)
                .setOnChanged(mOnChanged)
                .create(mContent);

        new PreferencesFragment.IntegerOption(context, "modernui.center.tooltip.borderCycle",
                () -> t.borderCycleTime, v -> t.borderCycleTime = v)
                .setRange(0, 5000, 100)
                .setDefaultValue(DEFAULTS.borderCycleTime)
                .setOnChanged(mOnChanged)
                .create(mContent, 4);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.setMargins(0, mContent.dp(6), 0, 0);
        int dp4 = mContent.dp(4);
        {
            var buttonGroup = new LinearLayout(context);
            buttonGroup.setOrientation(LinearLayout.HORIZONTAL);
            View.OnClickListener buttonOnClick = btn -> mColorPicker.setColors(PRESET_COLORS[btn.getId() - 1]);
            for (int i = 0; i < PRESET_COLORS.length; i++) {
                var button = new Button(context, null, R.attr.buttonOutlinedStyle);
                button.setId(i + 1);
                button.setText(I18n.format("gui.modernui.preset_s", i + 1));
                button.setOnClickListener(buttonOnClick);
                var p = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
                p.setMargins(dp4, 0, dp4, 0);
                buttonGroup.addView(button, p);
            }
            mContent.addView(buttonGroup, new LinearLayout.LayoutParams(params));
        }

        mColorPicker = new FourColorPicker(context,
                () -> t.colorStroke,
                arr -> t.colorStroke = arr,
                DEFAULTS.colorStroke,
                mOnChanged);
        mContent.addView(mColorPicker, new LinearLayout.LayoutParams(params));
        mColorPicker.setBorderRadius((float) t.cornerRadius);
        mColorPicker.setBorderWidth((float) t.borderWidth);
        mParent.addView(mContent, params);
    }
}
