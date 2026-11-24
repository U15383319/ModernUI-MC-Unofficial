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

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.ShapeDrawable;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.SeekBar;
import icyllis.modernui.widget.Switch;
import icyllis.modernui.widget.TextView;

/**
 * A small page made of framework views, to show the framework running in 1.12.2.
 */
public final class FrameworkDemo {

    // read by the development self test
    public static volatile int sClicks;
    public static volatile int sProgress = -1;
    public static volatile boolean sChecked;
    public static volatile String sText = "";
    // views of the latest page, used by the development self test on the UI thread
    static volatile View sButton, sSwitch, sSeekBar, sInput;

    private FrameworkDemo() {
    }

    public static View create(Context context) {
        FrameLayout root = new FrameLayout(context);

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = card.dp(20);
        card.setPadding(pad, pad, pad, pad);
        ShapeDrawable bg = new ShapeDrawable();
        bg.setCornerRadius(card.dp(16));
        bg.setColor(0xE0202124);
        bg.setStroke(card.dp(1), 0xFFCDA398);
        card.setBackground(bg);

        TextView title = new TextView(context);
        title.setText("Modern UI Framework");
        title.setTextSize(22);
        title.setTextColor(0xFFFFFFFF);
        card.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("运行在 Minecraft 1.12.2 (Cleanroom) 上的 View 系统");
        subtitle.setTextSize(14);
        subtitle.setTextColor(0xFFBDC1C6);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = card.dp(12);
        card.addView(subtitle, sp);

        Switch toggle = new Switch(context);
        toggle.setText("开关 Switch");
        toggle.setOnCheckedChangeListener((button, checked) -> {
            sChecked = checked;
            ModernUI.LOGGER.info(UIManager.MARKER, "Framework demo: switch {}", checked);
        });
        card.addView(toggle, matchWidth(card));
        sSwitch = toggle;

        TextView progressLabel = new TextView(context);
        progressLabel.setText("滑块 SeekBar: 50");
        progressLabel.setTextSize(14);
        card.addView(progressLabel);

        SeekBar seekBar = new SeekBar(context);
        seekBar.setMax(100);
        seekBar.setProgress(50);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                progressLabel.setText("滑块 SeekBar: " + progress);
                sProgress = progress;
            }
        });
        card.addView(seekBar, matchWidth(card));
        sSeekBar = seekBar;

        EditText input = new EditText(context);
        input.setHint("输入框 EditText");
        input.setSingleLine();
        input.addTextChangedListener(new icyllis.modernui.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(icyllis.modernui.text.Editable s) {
                sText = s.toString();
            }
        });
        card.addView(input, matchWidth(card));
        sInput = input;

        Button button = new Button(context);
        button.setText("按钮 Button (0)");
        button.setOnClickListener(v -> {
            int clicks = ++sClicks;
            button.setText("按钮 Button (" + clicks + ")");
            ModernUI.LOGGER.info(UIManager.MARKER, "Framework demo: button clicked {}", clicks);
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = card.dp(8);
        bp.gravity = Gravity.END;
        card.addView(button, bp);
        sButton = button;

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(card.dp(360),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(card, cp);
        return root;
    }

    private static LinearLayout.LayoutParams matchWidth(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = v.dp(4);
        return p;
    }
}
