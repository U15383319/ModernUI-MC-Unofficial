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
import icyllis.modernui.core.Core;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.cleanroom.ui.FileDialogUtil;
import icyllis.modernui.mc.cleanroom.ui.FrameworkFonts;
import icyllis.modernui.view.ContextMenu;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MenuItem;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AdapterView;
import icyllis.modernui.widget.ArrayAdapter;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.Spinner;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.resources.I18n;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Expandable preferred font selector: manual input, system font dropdown with localized names,
 * native SDL3 font file chooser, and right-click reset to default.
 */
public class PreferredFontAccordion implements View.OnClickListener,
        View.OnFocusChangeListener, AdapterView.OnItemSelectedListener,
        View.OnCreateContextMenuListener, MenuItem.OnMenuItemClickListener {

    private static final String DEFAULT_FIRST_FONT = new ModernUIConfig.Text().firstFontFamily;

    final ViewGroup mParent;
    final Runnable mOnChanged;
    final Runnable mOnFontChanged;

    LinearLayout mContent;
    EditText mInput;
    Spinner mSpinner;
    ArrayAdapter<FontFamilyItem> mAdapter;

    public PreferredFontAccordion(ViewGroup parent, Runnable onChanged, Runnable onFontChanged) {
        mParent = parent;
        mOnChanged = onChanged;
        mOnFontChanged = onFontChanged;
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
        mContent = new LinearLayout(context);
        mContent.setOrientation(LinearLayout.VERTICAL);

        {
            var layout = createRowLayout(context, "gui.modernui.configValue");
            var input = mInput = new EditText(context, null, R.attr.editTextOutlinedStyle);
            input.setText(ModernUIConfig.TEXT.firstFontFamily);
            input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            input.setMinimumWidth(input.dp(100));
            input.setOnFocusChangeListener(this);
            input.setSingleLine();

            var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL;
            layout.addView(input, params);
            mContent.addView(layout);
        }

        {
            var layout = createRowLayout(context, "modernui.center.font.chooseFont");
            var spinner = mSpinner = new Spinner(context);
            spinner.setMinimumWidth(spinner.dp(260));
            CompletableFuture.supplyAsync(() -> {
                var locale = icyllis.modernui.ModernUI.getSelectedLocale();
                var values = FontFamily.getSystemFontMap()
                        .values()
                        .stream()
                        .map(family -> new FontFamilyItem(family.getFamilyName(),
                                family.getFamilyName(locale)))
                        .sorted()
                        .collect(Collectors.toList());
                values.add(0, new FontFamilyItem("\u2026", "\u2026"));
                return values;
            }).thenAcceptAsync(values -> {
                if (mSpinner != null) {
                    mSpinner.setAdapter(mAdapter = new ArrayAdapter<>(mParent.getContext(), values));
                    mSpinner.setOnItemSelectedListener(this);
                    updateSpinnerSelection();
                }
            }, Core.getUiThreadExecutor());

            var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL;
            layout.addView(spinner, params);
            mContent.addView(layout);
        }

        {
            var layout = createRowLayout(context, "modernui.center.font.openFontFile");
            var openFile = new Button(context, null, R.attr.buttonOutlinedStyle);
            openFile.setText(I18n.format("gui.modernui.browseFiles"));
            openFile.setTextSize(14);
            openFile.setOnClickListener(v1 -> FileDialogUtil.openFile(
                    "TrueType/OpenType Fonts", "ttf;otf;ttc;otc", null,
                    path -> {
                        if (path != null) {
                            boolean changed = applyNewValue(v1.getContext(), path, mOnFontChanged);
                            if (changed && mInput != null) {
                                mInput.setText(path);
                            }
                            if (mSpinner != null) {
                                mSpinner.setSelection(0);
                            }
                        }
                    }));
            var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL;
            layout.addView(openFile, params);
            mContent.addView(layout);
        }

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.setMargins(0, mContent.dp(6), 0, 0);
        mParent.addView(mContent, params);
    }

    private static LinearLayout createRowLayout(Context context, String name) {
        var layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setHorizontalGravity(Gravity.START);

        final int dp6 = layout.dp(6);
        var title = new TextView(context);
        title.setText(I18n.format(name));
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setTextSize(14);

        var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
        tp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        layout.addView(title, tp);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        params.setMargins(dp6, 0, dp6, 0);
        layout.setLayoutParams(params);
        layout.setMinimumHeight(layout.dp(44));
        return layout;
    }

    @Override
    public void onFocusChange(View v, boolean hasFocus) {
        if (v == mInput && !hasFocus) {
            String newValue = mInput.getText().toString().strip();
            applyNewValue(mInput.getContext(), newValue, () -> {
                mOnFontChanged.run();
                updateSpinnerSelection();
            });
        }
    }

    @Override
    public void onItemSelected(@NonNull AdapterView<?> parent, View view, int position, long id) {
        if (position == 0 || mAdapter == null) {
            return;
        }
        String newValue = mAdapter.getItem(position).rootName;
        boolean changed = applyNewValue(mParent.getContext(), newValue, mOnFontChanged);
        if (changed && mInput != null) {
            mInput.setText(newValue);
        }
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        boolean canReset = !Objects.equals(ModernUIConfig.TEXT.firstFontFamily, DEFAULT_FIRST_FONT);
        PreferencesFragment.addResetToDefaultMenuItem(menu)
                .setEnabled(canReset)
                .setOnMenuItemClickListener(this);
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        if (item.getItemId() == PreferencesFragment.ID_RESET_TO_DEFAULT) {
            boolean changed = applyNewValue(mParent.getContext(), DEFAULT_FIRST_FONT, () -> {
                mOnFontChanged.run();
                updateSpinnerSelection();
            });
            if (changed && mInput != null) {
                mInput.setText(DEFAULT_FIRST_FONT);
            }
            return true;
        }
        return false;
    }

    private void updateSpinnerSelection() {
        if (mSpinner == null || mAdapter == null) {
            return;
        }
        FontFamily first = FrameworkFonts.getFirstFontFamily();
        if (first != null) {
            String firstName = first.getFamilyName();
            for (int i = 1; i < mAdapter.getCount(); i++) {
                var candidate = mAdapter.getItem(i);
                if (candidate.rootName.equalsIgnoreCase(firstName)) {
                    mSpinner.setSelection(i);
                    return;
                }
            }
        }
        mSpinner.setSelection(0);
    }

    public record FontFamilyItem(String rootName, String localeName)
            implements Comparable<FontFamilyItem> {

        @Override
        public String toString() {
            return localeName;
        }

        @Override
        public int compareTo(@NonNull FontFamilyItem o) {
            return localeName.compareTo(o.localeName);
        }
    }

    private boolean applyNewValue(Context context, @NonNull String newValue, Runnable onFontChanged) {
        if (!newValue.equals(ModernUIConfig.TEXT.firstFontFamily)) {
            PreferencesFragment.commitMain(() -> ModernUIConfig.TEXT.firstFontFamily = newValue, mOnChanged);
            PreferencesFragment.reloadDefaultTypeface(context, onFontChanged);
            return true;
        }
        return false;
    }
}
