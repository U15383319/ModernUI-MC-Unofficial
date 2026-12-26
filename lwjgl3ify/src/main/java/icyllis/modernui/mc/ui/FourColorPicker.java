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
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Color;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.InputFilter;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.view.ContextMenu;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.RelativeLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Four-corner color editor with live rounded-rect preview and right-click reset to default.
 */
public class FourColorPicker extends RelativeLayout {

    private final EditText[] mColorFields = new EditText[4];
    private final int[] mColors = {~0, ~0, ~0, ~0};
    private final Rect mPreviewBox = new Rect();

    private float mBorderRadius;
    private float mBorderWidth = 1;
    private final int mBorderColor;

    private final Supplier<String[]> mGetter;
    private final Consumer<String[]> mSetter;
    private final String[] mDefaultColors;
    private final OnFocusChangeListener mOnFieldFocusChange;

    public FourColorPicker(Context context,
                           Supplier<String[]> getter,
                           Consumer<String[]> setter,
                           String[] defaultColors,
                           Runnable onChanged) {
        super(context);

        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(R.ns, R.attr.colorOutline, value, true);
        mBorderColor = value.data;

        mGetter = getter;
        mSetter = setter;
        mDefaultColors = defaultColors.clone();

        mOnFieldFocusChange = (v, hasFocus) -> {
            if (hasFocus) {
                return;
            }
            EditText input = (EditText) v;
            String string = input.getText().toString().trim();
            int color = 0xFFFFFFFF;
            int index = -1;
            for (int i = 0; i < mColorFields.length; i++) {
                if (mColorFields[i] == input) {
                    index = i;
                    break;
                }
            }
            if (index < 0) {
                return;
            }
            try {
                color = Color.parseColor(string);
            } catch (IllegalArgumentException ignored) {
            }
            if (mColors[index] != color) {
                mColors[index] = color;
                invalidate();
                String[] oldArr = mGetter.get();
                List<String> newList = new ArrayList<>(Arrays.asList(oldArr));
                if (newList.isEmpty()) {
                    newList.add("#FFFFFFFF");
                }
                while (newList.size() < 4) {
                    newList.add(newList.get(newList.size() - 1));
                }
                newList.set(index, string);
                String[] newArr = newList.toArray(new String[0]);
                if (!Arrays.equals(newArr, oldArr)) {
                    mSetter.accept(newArr);
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        };

        String[] colors = mGetter.get();
        int dp4 = dp(4);
        mColorFields[0] = createField(0, colors);
        {
            var params = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
            params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            params.setMargins(dp4, dp4, dp4, dp4);
            mColorFields[0].setId(601);
            addView(mColorFields[0], params);
        }
        mColorFields[1] = createField(1, colors);
        {
            var params = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
            params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            params.setMargins(dp4, dp4, dp4, dp4);
            mColorFields[1].setId(602);
            addView(mColorFields[1], params);
        }
        mColorFields[2] = createField(2, colors);
        {
            var params = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.addRule(RelativeLayout.BELOW, 602);
            params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
            params.setMargins(dp4, dp4, dp4, dp4);
            addView(mColorFields[2], params);
        }
        mColorFields[3] = createField(3, colors);
        {
            var params = new LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.addRule(RelativeLayout.BELOW, 601);
            params.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
            params.setMargins(dp4, dp4, dp4, dp4);
            addView(mColorFields[3], params);
        }
        for (int i = 0; i < mColorFields.length; i++) {
            try {
                mColors[i] = Color.parseColor(mColorFields[i].getText().toString().trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        setWillNotDraw(false);
        setLongClickable(true);
    }

    @NonNull
    private EditText createField(int index, @NonNull String[] colors) {
        var field = new EditText(getContext(), null, R.attr.editTextOutlinedStyle);
        Typeface monoFont = Typeface.getSystemFont("JetBrains Mono Medium");
        if (monoFont != Typeface.SANS_SERIF) {
            field.setTypeface(monoFont);
        }
        field.setSingleLine();
        field.setText(colors.length == 0
                ? "#FFFFFFFF"
                : colors[Math.min(index, colors.length - 1)]);
        field.setFilters(new InputFilter.LengthFilter(10));
        field.setOnFocusChangeListener(mOnFieldFocusChange);
        return field;
    }

    public void setColors(@NonNull String[] colors) {
        for (int i = 0; i < mColorFields.length; i++) {
            String value = colors.length == 0 ? "#FFFFFFFF" : colors[Math.min(i, colors.length - 1)];
            mColorFields[i].setText(value);
        }
        for (var f : mColorFields) {
            mOnFieldFocusChange.onFocusChange(f, false);
        }
    }

    public void setBorderRadius(float borderRadius) {
        borderRadius = getContext().getResources().getDisplayMetrics().density * borderRadius * 2.0f;
        if (mBorderRadius != borderRadius) {
            mBorderRadius = borderRadius;
            invalidate();
        }
    }

    public void setBorderWidth(float borderWidth) {
        borderWidth = getContext().getResources().getDisplayMetrics().density * borderWidth * 2.0f;
        if (mBorderWidth != borderWidth) {
            mBorderWidth = borderWidth;
            invalidate();
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (mPreviewBox.isEmpty()) {
            return;
        }
        var paint = Paint.obtain();

        paint.setColor(mColors[0]);
        canvas.drawRoundRect(
                mPreviewBox.left + mBorderWidth, mPreviewBox.top + mBorderWidth, mPreviewBox.centerX() - 1,
                mPreviewBox.centerY() - 1, mBorderRadius, paint);
        paint.setColor(mColors[1]);
        canvas.drawRoundRect(
                mPreviewBox.centerX() + 1, mPreviewBox.top + mBorderWidth, mPreviewBox.right - mBorderWidth,
                mPreviewBox.centerY() - 1, mBorderRadius, paint);
        paint.setColor(mColors[2]);
        canvas.drawRoundRect(
                mPreviewBox.centerX() + 1, mPreviewBox.centerY() + 1, mPreviewBox.right - mBorderWidth,
                mPreviewBox.bottom - mBorderWidth, mBorderRadius, paint);
        paint.setColor(mColors[3]);
        canvas.drawRoundRect(
                mPreviewBox.left + mBorderWidth, mPreviewBox.centerY() + 1, mPreviewBox.centerX() - 1,
                mPreviewBox.bottom - mBorderWidth, mBorderRadius, paint);

        paint.setColor(mBorderColor);
        paint.setStyle(Paint.STROKE);
        paint.setStrokeWidth(mBorderWidth);
        canvas.drawRoundRect(mPreviewBox.left, mPreviewBox.top, mPreviewBox.right, mPreviewBox.bottom,
                mBorderRadius, paint);
        paint.recycle();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        mPreviewBox.set(
                Math.max(mColorFields[0].getRight(), mColorFields[3].getRight()),
                getPaddingTop(),
                Math.min(mColorFields[1].getLeft(), mColorFields[2].getLeft()),
                getHeight() - getPaddingBottom()
        );
        int inset = dp(8);
        mPreviewBox.inset(inset, inset);
    }

    @Override
    protected void onCreateContextMenu(@NonNull ContextMenu menu) {
        super.onCreateContextMenu(menu);
        PreferencesFragment.addResetToDefaultMenuItem(menu)
                .setEnabled(!Arrays.equals(mGetter.get(), mDefaultColors))
                .setOnMenuItemClickListener(item -> {
                    if (item.getItemId() == PreferencesFragment.ID_RESET_TO_DEFAULT) {
                        setColors(mDefaultColors);
                        return true;
                    }
                    return false;
                });
    }
}
