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

import icyllis.arc3d.engine.Engine;
import icyllis.modernui.R;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.core.Clipboard;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.text.LayoutCache;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.cleanroom.ModernUIFrameworkConfig;
import icyllis.modernui.mc.cleanroom.ui.FrameworkFonts;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.text.ModernTextEngine;
import icyllis.modernui.mc.text.TextLayoutEngine;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.InputFilter;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.text.method.DigitsInputFilter;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.Switch;
import icyllis.modernui.widget.TextView;
import icyllis.modernui.widget.Toast;
import net.minecraft.client.Minecraft;
import org.apache.commons.io.output.StringBuilderWriter;

import java.io.PrintWriter;

import static icyllis.modernui.mc.ui.PreferencesFragment.createCategoryList;
import static icyllis.modernui.mc.ui.PreferencesFragment.createInputBox;
import static icyllis.modernui.mc.ui.PreferencesFragment.createSwitchLayout;
import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Developer and diagnostic options mirroring upstream {@code AdvancedOptionsFragment}.
 */
public class AdvancedOptionsFragment extends Fragment {

    private ViewGroup mContent;
    private TextView mUIManagerDump;
    private TextView mMainGPUResourceDump;
    private TextView mUIGPUResourceDump;
    private TextView mPSOStatsDump;

    public static Button createDebugButton(Context context, String text) {
        var button = new Button(context, null, R.attr.buttonOutlinedStyle);
        button.setText(text);
        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        int margin = button.dp(6);
        params.setMargins(margin, margin, margin, margin);
        button.setLayoutParams(params);
        return button;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable DataSet savedInstanceState) {
        var context = requireContext();
        var sv = new ClampingScrollView(context);
        final int dp20 = sv.dp(20);
        final int maxWidth = sv.dp(800) + dp20 + dp20;
        sv.setChildMaxWidth(maxWidth);
        ViewGroup layout = createPage(context);
        layout.setPadding(dp20, 0, dp20, dp20);
        sv.addView(layout, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        return sv;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mContent = null;
        mUIManagerDump = null;
        mMainGPUResourceDump = null;
        mUIGPUResourceDump = null;
        mPSOStatsDump = null;
    }

    private LinearLayout createPage(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        mContent = content;

        int dp6 = content.dp(6);
        {
            var category = createCategoryList(content, "Developer");

            if (ModernUIFrameworkConfig.isDeveloperMode()) {
                var option = createInputBox(context, "Gamma");
                var input = option.<EditText>requireViewById(R.id.input);
                input.setText(Float.toString(Minecraft.getMinecraft().gameSettings.gammaSetting));
                input.setFilters(DigitsInputFilter.getInstance(input.getTextLocale(), false, true),
                        new InputFilter.LengthFilter(6));
                input.setOnFocusChangeListener((view, hasFocus) -> {
                    if (!hasFocus) {
                        EditText v = (EditText) view;
                        try {
                            float gamma = Float.parseFloat(v.getText().toString());
                            v.setText(Float.toString(gamma));
                            Core.postOnMainThread(() -> Minecraft.getMinecraft().gameSettings.gammaSetting = gamma);
                        } catch (NumberFormatException ignored) {
                            v.setText(Float.toString(Minecraft.getMinecraft().gameSettings.gammaSetting));
                        }
                    }
                });
                category.addView(option);
            }

            {
                var layout = createSwitchLayout(context, "Show layout bounds");
                var button = layout.<Switch>requireViewById(R.id.button1);
                button.setChecked(UIManager.getInstance().isShowingLayoutBounds());
                button.setOnCheckedChangeListener((__, checked) ->
                        UIManager.getInstance().setShowingLayoutBounds(checked));
                category.addView(layout);
            }

            {
                var button = createDebugButton(context, "Take UI screenshot (Ctrl+Shift+Y)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() -> UIManager.getInstance().takeScreenshot()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Dump UI manager (Ctrl+Shift+P)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() -> UIManager.getInstance().dump()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Toggle radial blur (Ctrl+Shift+M)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() -> BlurHandler.INSTANCE.toggleRadialBlur()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Reload text layout (MC)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() -> {
                    TextLayoutEngine.INSTANCE.markDirty();
                    ModernUI.LOGGER.info(UIManager.MARKER, "Marked text layout engine dirty for reload");
                }));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Dump text layout cache (Ctrl+Shift+T)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() ->
                        ModernTextEngine.getInstance().dumpLayoutCache()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Dump font atlases to PNG (Ctrl+Shift+G)");
                button.setOnClickListener(__ -> Core.postOnMainThread(() ->
                        ModernTextEngine.getInstance().getGlyphManager().dumpAtlasesToDisk()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Reload framework fonts");
                button.setOnClickListener(__ -> PreferencesFragment.reloadDefaultTypeface(context, null));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Reset layout cache");
                button.setOnClickListener(__ -> Core.postOnMainThread(LayoutCache::clear));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Reset changelogs");
                button.setOnClickListener(__ -> DashboardFragment.sChangelogs = null);
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Purge GPU resources on immediate context");
                button.setOnClickListener(__ -> Core.postOnMainThread(() ->
                        Core.requireImmediateContext().freeGpuResources()));
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Purge GPU resources on UI recording context");
                button.setOnClickListener(__ -> Core.requireUiRecordingContext().freeGpuResources());
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "GC (Ctrl+Shift+F)");
                button.setOnClickListener(__ -> System.gc());
                category.addView(button);
            }

            {
                var button = createDebugButton(context, "Copy this page to clipboard");
                button.setOnClickListener(__ -> {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < content.getChildCount(); i++) {
                        if (content.getChildAt(i) instanceof TextView tv) {
                            sb.append(tv.getText()).append('\n');
                        }
                    }
                    if (!sb.isEmpty()) {
                        sb.deleteCharAt(sb.length() - 1);
                    }
                    Core.postOnMainThread(() -> Clipboard.setText(sb));
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                });
                category.addView(button);
            }

            content.addView(category);
        }

        Typeface monoFont = Typeface.getSystemFont("JetBrains Mono Medium");
        if (monoFont == Typeface.SANS_SERIF) {
            monoFont = null;
        }
        TypedValue value = new TypedValue();
        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.setMargins(0, dp6, 0, dp6);

        mUIManagerDump = addMonoCard(context, content, monoFont, value, params);

        {
            var tv = addMonoCard(context, content, monoFont, value, params);
            var pkg = icyllis.arc3d.compiler.ShaderCompiler.class.getPackage();
            tv.setText(String.format("""
                            Rendering pipeline: Arc3D Granite (%s)
                            Shader compiler: Arc3D Shader Compiler
                            Arc3D version: %s
                            Framework fonts: %s""",
                    switch (Core.requireUiRecordingContext().getBackend()) {
                        case Engine.BackendApi.kOpenGL -> "OpenGL";
                        case Engine.BackendApi.kVulkan -> "Vulkan";
                        default -> "Unknown";
                    },
                    pkg != null ? pkg.getImplementationVersion() : "unknown",
                    FrameworkFonts.getFamilyNames()));
        }

        mMainGPUResourceDump = addMonoCard(context, content, monoFont, value, params);
        mUIGPUResourceDump = addMonoCard(context, content, monoFont, value, params);
        mPSOStatsDump = addMonoCard(context, content, monoFont, value, params);

        {
            var tv = addMonoCard(context, content, monoFont, value, params);
            var caps = Core.requireUiRecordingContext().getCaps();
            StringBuilder sb = new StringBuilder(caps.getClass().getSimpleName() + ":\n");
            caps.dump(sb, false);
            tv.setText(sb);
        }

        refreshPage();
        return content;
    }

    private static TextView addMonoCard(Context context, LinearLayout parent,
                                        @Nullable Typeface monoFont, TypedValue value,
                                        LinearLayout.LayoutParams template) {
        var tv = new TextView(context);
        ThemeControl.makeOutlinedCard(context, tv, value);
        tv.setTextSize(12);
        if (monoFont != null) {
            tv.setTypeface(monoFont);
        }
        parent.addView(tv, new LinearLayout.LayoutParams(template));
        return tv;
    }

    private void refreshPage() {
        if (mContent == null) {
            return;
        }
        if (mUIManagerDump != null) {
            final TextView target = mUIManagerDump;
            Core.postOnMainThread(() -> {
                StringBuilder builder = new StringBuilder();
                try (var w = new PrintWriter(new StringBuilderWriter(builder))) {
                    UIManager.getInstance().dump(w, false);
                }
                String s = builder.toString();
                target.post(() -> target.setText(s));
            });
        }
        if (mMainGPUResourceDump != null) {
            final TextView target = mMainGPUResourceDump;
            Core.postOnMainThread(() -> {
                var ctx = Core.requireImmediateContext();
                String s = "GPU Resource Cache (Immediate Context):\n" +
                        String.format("Current budgeted resource bytes: %s (%s bytes)%n",
                                TextUtils.binaryCompact(ctx.getCurrentBudgetedBytes()),
                                ctx.getCurrentBudgetedBytes()) +
                        String.format("Current purgeable resource bytes: %s (%s bytes)%n",
                                TextUtils.binaryCompact(ctx.getCurrentPurgeableBytes()),
                                ctx.getCurrentPurgeableBytes()) +
                        String.format("Max budgeted resource bytes: %s (%s bytes)",
                                TextUtils.binaryCompact(ctx.getMaxBudgetedBytes()),
                                ctx.getMaxBudgetedBytes());
                target.post(() -> target.setText(s));
            });
        }
        if (mUIGPUResourceDump != null) {
            var ctx = Core.requireUiRecordingContext();
            String s = "GPU Resource Cache (UI Recording Context):\n" +
                    String.format("Current budgeted resource bytes: %s (%s bytes)%n",
                            TextUtils.binaryCompact(ctx.getCurrentBudgetedBytes()),
                            ctx.getCurrentBudgetedBytes()) +
                    String.format("Current purgeable resource bytes: %s (%s bytes)%n",
                            TextUtils.binaryCompact(ctx.getCurrentPurgeableBytes()),
                            ctx.getCurrentPurgeableBytes()) +
                    String.format("Max budgeted resource bytes: %s (%s bytes)",
                            TextUtils.binaryCompact(ctx.getMaxBudgetedBytes()),
                            ctx.getMaxBudgetedBytes());
            mUIGPUResourceDump.setText(s);
        }
        if (mPSOStatsDump != null) {
            mPSOStatsDump.setText(Core.requireUiRecordingContext()
                    .getDeviceBoundCache()
                    .getStats()
                    .toString());
        }
        if (mContent != null) {
            mContent.postDelayed(this::refreshPage, 5_000);
        }
    }
}
