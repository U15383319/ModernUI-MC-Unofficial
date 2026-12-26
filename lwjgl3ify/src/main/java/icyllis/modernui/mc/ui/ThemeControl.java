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
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.graphics.drawable.ShapeDrawable;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.util.StateSet;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import net.minecraft.util.EnumChatFormatting;

import javax.annotation.Nonnull;

public class ThemeControl {

    @Nonnull
    public static Drawable makeDivider(@Nonnull View view) {
        return makeDivider(view, false);
    }

    @Nonnull
    public static Drawable makeDivider(@Nonnull View view, boolean vertical) {
        ShapeDrawable drawable = new ShapeDrawable();
        drawable.setShape(vertical ? ShapeDrawable.VLINE : ShapeDrawable.HLINE);
        TypedValue value = new TypedValue();
        var theme = view.getContext().getTheme();
        if (theme.resolveAttribute(R.ns, R.attr.colorOutlineVariant, value, true)) {
            drawable.setColor(theme.getResources().loadColorStateList(value, null, theme));
        }
        drawable.setSize(view.dp(1), view.dp(1));
        return drawable;
    }

    @Nonnull
    public static String stripFormattingCodes(@Nonnull String str) {
        String stripped = EnumChatFormatting.getTextWithoutFormattingCodes(str);
        return stripped != null ? stripped : str;
    }

    public static void setViewAndChildrenEnabled(View view, boolean enabled) {
        if (view != null) {
            view.setEnabled(enabled);
        }
        if (view instanceof ViewGroup vg) {
            int cc = vg.getChildCount();
            for (int i = 0; i < cc; i++) {
                setViewAndChildrenEnabled(vg.getChildAt(i), enabled);
            }
        }
    }

    public static void makeOutlinedCard(@Nonnull Context context, @Nonnull View layout,
                                        @Nonnull TypedValue value) {
        final int dp12 = layout.dp(12);
        ShapeDrawable bg = new ShapeDrawable();
        bg.setCornerRadius(dp12);
        var theme = context.getTheme();
        if (theme.resolveAttribute(R.ns, R.attr.colorSurface, value, true)) {
            bg.setColor(theme.getResources().loadColorStateList(value, null, theme));
        }
        int[] strokeColors = new int[2];
        theme.resolveAttribute(R.ns, R.attr.colorOutlineVariant, value, true);
        strokeColors[0] = value.data;
        theme.resolveAttribute(R.ns, R.attr.colorOutline, value, true);
        strokeColors[1] = ColorStateList.modulateColor(value.data, 0.12f);
        bg.setStroke(layout.dp(1), new ColorStateList(
                new int[][]{
                        StateSet.get(StateSet.VIEW_STATE_ENABLED),
                        StateSet.WILD_CARD
                },
                strokeColors
        ));
        layout.setBackground(bg);
        layout.setPadding(dp12, dp12, dp12, dp12);
    }

    public static void makeFilledCard(@Nonnull Context context, @Nonnull View layout,
                                      @Nonnull TypedValue value) {
        final int dp12 = layout.dp(12);
        ShapeDrawable bg = new ShapeDrawable();
        bg.setCornerRadius(dp12);
        var theme = context.getTheme();
        if (theme.resolveAttribute(R.ns, R.attr.colorSurfaceContainerHighest, value, true)) {
            bg.setColor(theme.getResources().loadColorStateList(value, null, theme));
        }
        layout.setBackground(bg);
        layout.setPadding(dp12, dp12, dp12, dp12);
    }

    public static void makeElevatedCard(@Nonnull Context context, @Nonnull View layout,
                                        @Nonnull TypedValue value) {
        final int dp12 = layout.dp(12);
        ShapeDrawable bg = new ShapeDrawable();
        bg.setCornerRadius(dp12);
        var theme = context.getTheme();
        if (theme.resolveAttribute(R.ns, R.attr.colorSurfaceContainerLow, value, true)) {
            bg.setColor(theme.getResources().loadColorStateList(value, null, theme));
        }
        layout.setBackground(bg);
        layout.setElevation(layout.dp(1));
        layout.setPadding(dp12, dp12, dp12, dp12);
    }
}
