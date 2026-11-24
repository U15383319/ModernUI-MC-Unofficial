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

package icyllis.modernui.mc.cleanroom.ui;

import icyllis.modernui.R;
import icyllis.modernui.animation.ObjectAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Image;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.graphics.drawable.RippleDrawable;
import icyllis.modernui.graphics.drawable.ShapeDrawable;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.client.ui.SettingsSpec;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.util.StateSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MeasureSpec;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AdapterView;
import icyllis.modernui.widget.ArrayAdapter;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.RadioButton;
import icyllis.modernui.widget.RadioGroup;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.SeekBar;
import icyllis.modernui.widget.Spinner;
import icyllis.modernui.widget.Switch;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.config.GuiConfig;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * The settings center made of Modern UI framework views, in the style of the original
 * Modern UI (Material 3 navigation rail and outlined cards). The options come from
 * {@link SettingsSpec}, shared with the native settings center.
 * <p>
 * Views are created and changed on the UI thread; config values are changed on the
 * main thread, and saved when the screen is closed.
 */
public final class FrameworkSettings {

    // main thread
    private static boolean sDirty;

    // for the development self test: widgets by option key, and nav buttons by "tab:<index>"
    static final Map<String, View> sTestViews = new ConcurrentHashMap<>();

    private final Context mContext;
    private final List<SettingsSpec.Tab> mTabs;
    private final TypedValue mValue = new TypedValue();

    private ScrollView mScroll;
    private LinearLayout mPage;
    private int mSelectedTab = -1;

    // [row, col] of icons in new_icon.png, for each tab
    private static final int[][] TAB_ICONS = {{0, 5}, {1, 1}, {1, 0}, {0, 0}, {0, 4}};

    /**
     * Creates the settings screen, on the main thread.
     */
    @Nonnull
    public static GuiScreen create(@Nullable GuiScreen previous) {
        final List<SettingsSpec.Tab> tabs = SettingsSpec.create();
        return new MuiScreen(previous, context -> new FrameworkSettings(context, tabs).createView(),
                FrameworkSettings::onClosed);
    }

    private static void onClosed() {
        if (sDirty) {
            sDirty = false;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
            ModernUI.LOGGER.info(UIManager.MARKER, "Saved Modern UI config");
        }
    }

    private FrameworkSettings(Context context, List<SettingsSpec.Tab> tabs) {
        mContext = context;
        mTabs = tabs;
    }

    /**
     * Changes config values on the main thread.
     */
    static void commit(@Nonnull Runnable change) {
        Core.postOnMainThread(() -> {
            change.run();
            ModernUIConfig.apply();
            sDirty = true;
        });
    }

    private int color(String attr) {
        mContext.getTheme().resolveAttribute(R.ns, attr, mValue, true);
        return mValue.data;
    }

    // ---- layout ----

    @Nonnull
    private View createView() {
        sTestViews.clear();
        FrameLayout root = new FrameLayout(mContext);

        MaxWidthLayout panel = new MaxWidthLayout(mContext);
        panel.mMaxWidth = panel.dp(760);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        ShapeDrawable divider = new ShapeDrawable();
        divider.setShape(ShapeDrawable.VLINE);
        divider.setColor(color(R.attr.colorOutlineVariant));
        divider.setSize(panel.dp(1), panel.dp(1));
        panel.setDividerDrawable(divider);
        {
            ShapeDrawable bg = new ShapeDrawable();
            bg.setCornerRadius(panel.dp(16));
            bg.setColor((0xE8 << 24) | (color(R.attr.colorSurface) & 0xFFFFFF));
            bg.setStroke(panel.dp(1), color(R.attr.colorOutlineVariant));
            panel.setBackground(bg);
        }

        panel.addView(createNavigationRail(),
                new LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT));

        mScroll = new ScrollView(mContext);
        mPage = new LinearLayout(mContext);
        mPage.setOrientation(LinearLayout.VERTICAL);
        int dp16 = mPage.dp(16);
        mPage.setPadding(dp16, mPage.dp(8), dp16, dp16);
        mScroll.addView(mPage, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        panel.addView(mScroll, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER);
        int margin = root.dp(16);
        params.setMargins(margin, margin, margin, margin);
        root.addView(panel, params);

        selectTab(0);
        return root;
    }

    @Nonnull
    private View createNavigationRail() {
        LinearLayout rail = new LinearLayout(mContext);
        rail.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(mContext);
        title.setText(I18n.format("modernui.center.title"));
        title.setTextSize(16);
        title.setGravity(Gravity.CENTER);
        title.setTextColor(color(R.attr.colorPrimary));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        tp.topMargin = rail.dp(16);
        rail.addView(title, tp);

        RadioGroup group = new RadioGroup(mContext);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setGravity(Gravity.CENTER);

        Image icons = loadIcons();
        ColorStateList textColor = checkedColors(color(R.attr.colorSecondary), color(R.attr.colorOnSurfaceVariant));
        int onContainer = color(R.attr.colorOnSecondaryContainer);
        ColorStateList iconTint = checkedColors(onContainer, color(R.attr.colorOnSurfaceVariant));
        ColorStateList rippleColor = new ColorStateList(
                new int[][]{
                        new int[]{R.attr.state_pressed},
                        new int[]{R.attr.state_focused},
                        new int[]{R.attr.state_hovered},
                        StateSet.WILD_CARD
                },
                new int[]{
                        ColorStateList.modulateColor(onContainer, 0.1f),
                        ColorStateList.modulateColor(onContainer, 0.1f),
                        ColorStateList.modulateColor(onContainer, 0.08f),
                        ColorStateList.modulateColor(onContainer, 0.08f)
                });
        ColorStateList indicatorColor = new ColorStateList(
                new int[][]{new int[]{R.attr.state_checked}, StateSet.WILD_CARD},
                new int[]{color(R.attr.colorSecondaryContainer), 0});

        for (int i = 0; i < mTabs.size(); i++) {
            RadioButton button = new RadioButton(mContext, null, null, null);
            button.setFocusable(true);
            button.setClickable(true);
            button.setId(1001 + i);
            button.setText(I18n.format(mTabs.get(i).key));
            button.setTextSize(12);
            button.setTextColor(textColor);
            button.setGravity(Gravity.CENTER);
            int dp8 = button.dp(8);
            button.setPadding(0, dp8, 0, dp8);

            ShapeDrawable indicator = new ShapeDrawable();
            indicator.setSize(button.dp(56), button.dp(32));
            indicator.setColor(indicatorColor);
            indicator.setCornerRadius(1000);
            RippleDrawable ripple = new RippleDrawable(rippleColor, indicator, null);
            if (icons != null && i < TAB_ICONS.length) {
                ImageDrawable icon = new ImageDrawable(mContext.getResources(), icons);
                int row = TAB_ICONS[i][0], col = TAB_ICONS[i][1];
                icon.setSrcRect(col * 72, row * 72, (col + 1) * 72, (row + 1) * 72);
                icon.setTintList(iconTint);
                icon.setGravity(Gravity.CENTER);
                ripple.addLayer(icon);
            }
            button.setCompoundDrawablesWithIntrinsicBounds(null, ripple, null, null);
            button.setCompoundDrawablePadding(button.dp(4));
            group.addView(button, new LinearLayout.LayoutParams(button.dp(88), WRAP_CONTENT));
            sTestViews.put("tab:" + i, button);
        }
        group.check(1001);
        group.setOnCheckedChangeListener((g, checkedId) -> selectTab(checkedId - 1001));
        rail.addView(group, new LinearLayout.LayoutParams(WRAP_CONTENT, 0, 1));

        // the Forge config screen, edits the same file
        Button advanced = new Button(mContext, null, null, R.style.Widget_Material3_Button_TextButton);
        advanced.setText(I18n.format("modernui.center.advanced"));
        advanced.setTextSize(11);
        advanced.setSingleLine();
        advanced.setPadding(advanced.dp(4), advanced.getPaddingTop(), advanced.dp(4), advanced.getPaddingBottom());
        advanced.setOnClickListener(v -> Core.postOnMainThread(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            mc.displayGuiScreen(new GuiConfig(mc.currentScreen, ModernUI.ID, I18n.format("modernui.center.title")));
        }));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        ap.bottomMargin = rail.dp(8);
        rail.addView(advanced, ap);
        return rail;
    }

    @Nonnull
    private static ColorStateList checkedColors(int checked, int other) {
        return new ColorStateList(
                new int[][]{new int[]{R.attr.state_checked}, StateSet.WILD_CARD},
                new int[]{checked, other});
    }

    @Nullable
    private static Image loadIcons() {
        try (InputStream stream = FrameworkSettings.class.getResourceAsStream(
                "/assets/modernui/textures/gui/new_icon.png")) {
            if (stream == null) {
                return null;
            }
            try (var bitmap = icyllis.modernui.graphics.BitmapFactory.decodeStream(stream)) {
                Image image = Image.createTextureFromBitmap(bitmap);
                if (image != null) {
                    // icons are designed for xxhigh
                    image.setDensity(icyllis.modernui.util.DisplayMetrics.DENSITY_DEFAULT * 3);
                }
                return image;
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(UIManager.MARKER, "Failed to load icons", e);
            return null;
        }
    }

    private void selectTab(int index) {
        if (index == mSelectedTab || index < 0 || index >= mTabs.size()) {
            return;
        }
        mSelectedTab = index;
        View focused = mPage.findFocus();
        if (focused != null) {
            // commit pending input
            focused.clearFocus();
        }
        mPage.removeAllViews();
        LinearLayout card = null;
        for (SettingsSpec.Item item : mTabs.get(index).items) {
            if (item instanceof SettingsSpec.Category) {
                TextView title = new TextView(mContext);
                title.setText(I18n.format(item.key));
                title.setTextSize(16);
                title.setTextColor(color(R.attr.colorPrimary));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
                params.topMargin = mPage.getChildCount() == 0 ? mPage.dp(6) : mPage.dp(18);
                mPage.addView(title, params);
                card = null;
            } else if (item instanceof SettingsSpec.MusicItem) {
                mPage.addView(new FrameworkMusicPage(mContext, this::createCard).getView(),
                        new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
                card = null;
            } else {
                if (card == null) {
                    card = createCard();
                    mPage.addView(card);
                }
                card.addView(createRow(item));
            }
        }
        mScroll.scrollTo(0, 0);
        ObjectAnimator animator = ObjectAnimator.ofFloat(mPage, View.ALPHA, 0, 1);
        animator.setDuration(200);
        animator.start();
    }

    /**
     * An outlined card that holds option rows.
     */
    @Nonnull
    LinearLayout createCard() {
        LinearLayout card = new LinearLayout(mContext);
        card.setOrientation(LinearLayout.VERTICAL);
        int dp12 = card.dp(12);
        ShapeDrawable bg = new ShapeDrawable();
        bg.setCornerRadius(dp12);
        bg.setColor(color(R.attr.colorSurfaceContainerLow));
        bg.setStroke(card.dp(1), color(R.attr.colorOutlineVariant));
        card.setBackground(bg);
        card.setPadding(dp12, card.dp(4), dp12, card.dp(4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        int dp6 = card.dp(6);
        params.setMargins(0, dp6, 0, dp6);
        card.setLayoutParams(params);
        return card;
    }

    // ---- option rows ----

    @Nonnull
    private View createRow(@Nonnull SettingsSpec.Item item) {
        LinearLayout row = new LinearLayout(mContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(row.dp(44));
        row.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        TextView title = new TextView(mContext);
        title.setText(I18n.format(item.key));
        title.setTextSize(14);
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        String tooltip = item.key + ".tooltip";
        if (I18n.hasKey(tooltip)) {
            row.setTooltipText(I18n.format(tooltip));
        }
        // the title takes the remaining space, except for long text inputs
        boolean wideInput = item instanceof SettingsSpec.StringListItem || item instanceof SettingsSpec.StringItem;
        row.addView(title, wideInput
                ? new LinearLayout.LayoutParams(0, WRAP_CONTENT, 2)
                : new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        if (item instanceof SettingsSpec.BoolItem b) {
            addSwitch(row, b);
        } else if (item instanceof SettingsSpec.IntItem i) {
            addNumber(row, i.key, i.min, i.max, i.step, 0, i.getter.get(), v -> {
                int value = (int) Math.round(v);
                commit(() -> i.setter.accept(value));
            });
        } else if (item instanceof SettingsSpec.DoubleItem d) {
            addNumber(row, d.key, d.min, d.max, d.step, d.decimals, d.getter.getAsDouble(),
                    v -> commit(() -> d.setter.accept(v)));
        } else if (item instanceof SettingsSpec.StringItem s) {
            addText(row, s.key, s.getter.get(), text -> {
                String value = text.trim();
                commit(() -> s.setter.accept(value));
                return value;
            });
        } else if (item instanceof SettingsSpec.StringListItem l) {
            addStringList(row, l);
        } else if (item instanceof SettingsSpec.EnumItem<?> e) {
            addSpinner(row, e);
        }
        return row;
    }

    private void addSwitch(LinearLayout row, SettingsSpec.BoolItem item) {
        Switch button = new Switch(mContext);
        button.setChecked(item.getter.getAsBoolean());
        button.setOnCheckedChangeListener((v, checked) -> commit(() -> item.setter.accept(checked)));
        row.addView(button, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        // clicking the row toggles the switch
        row.setOnClickListener(v -> button.toggle());
        sTestViews.put(item.key, button);
    }

    private void addNumber(LinearLayout row, String key, double min, double max, double step, int decimals,
                           double initial, Consumer<Double> setter) {
        final double[] current = {initial};
        EditText input = new EditText(mContext, null, R.attr.editTextOutlinedStyle);
        input.setSingleLine();
        input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        input.setText(format(initial, decimals));

        final int steps = (int) Math.round((max - min) / step);
        SeekBar slider = null;
        if (steps <= 200) {
            slider = new SeekBar(mContext, null, null, steps <= 10
                    ? R.style.Widget_Material3_SeekBar_Discrete_Slider
                    : R.style.Widget_Material3_SeekBar_Slider);
            slider.setMax(steps);
            slider.setProgress((int) Math.round((initial - min) / step));
            final SeekBar s = slider;
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    input.setText(format(min + progress * step, decimals));
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                    double value = min + bar.getProgress() * step;
                    if (value != current[0]) {
                        current[0] = value;
                        setter.accept(value);
                    }
                }
            });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(slider.dp(160), WRAP_CONTENT);
            sp.setMargins(slider.dp(8), 0, slider.dp(8), 0);
            row.addView(slider, sp);
            sTestViews.put(key + ":slider", slider);
        }
        final SeekBar finalSlider = slider;
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                return;
            }
            double value;
            try {
                value = Double.parseDouble(input.getText().toString().trim());
                value = Math.max(min, Math.min(max, min + Math.round((value - min) / step) * step));
            } catch (NumberFormatException e) {
                value = current[0];
            }
            input.setText(format(value, decimals));
            if (value != current[0]) {
                current[0] = value;
                if (finalSlider != null) {
                    finalSlider.setProgress((int) Math.round((value - min) / step), true);
                }
                setter.accept(value);
            }
        });
        input.setMinWidth(input.dp(slider != null ? 64 : 88));
        row.addView(input, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        sTestViews.put(key, input);
    }

    @Nonnull
    private static String format(double value, int decimals) {
        if (decimals <= 0) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    /**
     * @param onCommit applies the text and returns the text to show, or null to restore
     */
    private EditText addText(LinearLayout row, String key, String initial,
                             java.util.function.Function<String, String> onCommit) {
        EditText input = new EditText(mContext, null, R.attr.editTextOutlinedStyle);
        input.setSingleLine();
        input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        input.setText(initial);
        final String[] current = {initial};
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                return;
            }
            String text = input.getText().toString();
            if (text.equals(current[0])) {
                return;
            }
            String shown = onCommit.apply(text);
            if (shown == null) {
                shown = current[0];
            } else {
                current[0] = shown;
            }
            input.setText(shown);
        });
        row.addView(input, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 3));
        sTestViews.put(key, input);
        return input;
    }

    private void addStringList(LinearLayout row, SettingsSpec.StringListItem item) {
        final ColorSwatches swatches;
        if (item.colors) {
            swatches = new ColorSwatches(mContext);
            swatches.setColors(item.getter.get());
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            sp.setMargins(row.dp(6), 0, row.dp(6), 0);
            row.addView(swatches, sp);
        } else {
            swatches = null;
        }
        addText(row, item.key, String.join(", ", item.getter.get()), text -> {
            List<String> list = new ArrayList<>();
            for (String s : text.split(",")) {
                s = s.trim();
                if (!s.isEmpty()) {
                    list.add(s);
                }
            }
            String[] values = list.toArray(new String[0]);
            if (item.colors) {
                if (values.length == 0) {
                    return null;
                }
                for (String s : values) {
                    try {
                        ModernUIConfig.parseColor(s);
                    } catch (RuntimeException e) {
                        // invalid color, restore
                        return null;
                    }
                }
                swatches.setColors(values);
            }
            commit(() -> item.setter.accept(values));
            return String.join(", ", values);
        });
    }

    private <E extends Enum<E>> void addSpinner(LinearLayout row, SettingsSpec.EnumItem<E> item) {
        final E[] values = item.values;
        String[] names = new String[values.length];
        int selected = 0;
        E current = item.getter.get();
        for (int i = 0; i < values.length; i++) {
            names[i] = item.namer.apply(values[i]);
            if (values[i] == current) {
                selected = i;
            }
        }
        Spinner spinner = new Spinner(mContext);
        spinner.setAdapter(new ArrayAdapter<>(mContext, names));
        spinner.setSelection(selected);
        final int[] currentIndex = {selected};
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(@Nonnull AdapterView<?> parent, View view, int position, long id) {
                if (position != currentIndex[0] && position >= 0 && position < values.length) {
                    currentIndex[0] = position;
                    E value = values[position];
                    commit(() -> item.setter.accept(value));
                }
            }
        });
        row.addView(spinner, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        sTestViews.put(item.key, spinner);
    }

    /**
     * Small previews of colors.
     */
    private static final class ColorSwatches extends View {

        private int[] mColors = new int[0];
        private final Paint mPaint = new Paint();

        ColorSwatches(Context context) {
            super(context);
        }

        void setColors(String[] values) {
            List<Integer> colors = new ArrayList<>();
            for (String s : values) {
                try {
                    colors.add(ModernUIConfig.parseColor(s));
                } catch (RuntimeException ignored) {
                }
            }
            mColors = colors.stream().mapToInt(Integer::intValue).toArray();
            requestLayout();
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int size = dp(14);
            setMeasuredDimension(Math.max(0, mColors.length * (size + dp(4)) - dp(4)), size);
        }

        @Override
        protected void onDraw(@Nonnull Canvas canvas) {
            int size = dp(14);
            float x = 0;
            for (int color : mColors) {
                // white underneath shows the transparency
                mPaint.setColor(0xFFFFFFFF);
                canvas.drawRoundRect(x, 0, x + size, size, dp(3), mPaint);
                mPaint.setColor(color);
                canvas.drawRoundRect(x, 0, x + size, size, dp(3), mPaint);
                x += size + dp(4);
            }
        }
    }

    /**
     * A horizontal layout with a maximum width.
     */
    private static final class MaxWidthLayout extends LinearLayout {

        int mMaxWidth = Integer.MAX_VALUE;

        MaxWidthLayout(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            if (width > mMaxWidth) {
                widthMeasureSpec = MeasureSpec.makeMeasureSpec(mMaxWidth, MeasureSpec.getMode(widthMeasureSpec));
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }
}
