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
import icyllis.modernui.animation.LayoutTransition;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.LinearGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.graphics.drawable.ColorDrawable;
import icyllis.modernui.graphics.drawable.RippleDrawable;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.StillAlive;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.SpannableStringBuilder;
import icyllis.modernui.text.Spanned;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.text.method.LinkMovementMethod;
import icyllis.modernui.text.style.ClickableSpan;
import icyllis.modernui.text.style.StyleSpan;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MeasureSpec;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.GridLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.NestedScrollView;
import icyllis.modernui.widget.ProgressBar;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.resources.I18n;

import java.awt.Desktop;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Upstream-style Home/Dashboard fragment with two-card responsive layout, links,
 * async changelogs, and the 7-click "Still Alive" easter egg.
 */
public class DashboardFragment extends Fragment {

    public static Changelogs sChangelogs;

    private FrameLayout mLayout;
    private LinearLayout mChangelogList;
    private int mClickCount;
    private TextView mLyricView;
    private TextView mCreditView;
    private TextView mArtView;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (sChangelogs == null) {
            sChangelogs = new Changelogs(Core.getUiThreadExecutor());
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable DataSet savedInstanceState) {
        var context = requireContext();
        var layout = new FrameLayout(context);
        var value = new TypedValue();

        {
            var content = new WrappingLinearLayout(context);
            content.setWrapWidth(content.dp(864));
            content.setChildMaxWidth(content.dp(746));
            int dp4 = content.dp(4);

            // Left card: Title + Links
            {
                var panel = new LinearLayout(context);
                panel.setOrientation(LinearLayout.VERTICAL);
                panel.setClipToPadding(false);
                panel.setGravity(Gravity.CENTER_VERTICAL);

                var title = new TextView(context);
                title.setText(I18n.format("modernui.center.title"));
                title.setTextSize(32);
                title.setTextStyle(Typeface.BOLD);
                title.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                    int height = b - t;
                    int oldHeight = ob - ot;
                    if (height != oldHeight && height > 0) {
                        var tv = (TextView) v;
                        tv.getPaint().setShader(new LinearGradient(0, 0, height * 2f, height,
                                new int[]{0xFFB8DFF4, 0xFFF8C5CE, 0xFFFEFDF0},
                                null, Shader.TileMode.MIRROR, null));
                    }
                });
                context.getTheme().resolveAttribute(R.ns, R.attr.colorControlHighlight, value, true);
                title.setBackground(new RippleDrawable(ColorStateList.valueOf(value.data), null,
                        new ColorDrawable(~0)));
                title.setOnClickListener(this::prepareEasterEgg);
                mClickCount = 0;

                var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
                tp.bottomMargin = content.dp(32);
                panel.addView(title, tp);

                var info = new TextView(context);
                info.setMovementMethod(LinkMovementMethod.getInstance());
                info.setTextSize(14);
                info.setLineSpacing(content.dp(4), 1.15f);
                info.setText(buildLinksText());
                var ip = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
                ip.bottomMargin = content.dp(24);
                panel.addView(info, ip);

                ThemeControl.makeElevatedCard(context, panel, value);
                var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1);
                params.setMargins(dp4, dp4, dp4, dp4);
                content.addView(panel, params);
            }

            // Right card: What's New + Changelogs
            {
                var panel = new NestedScrollView(context);
                panel.setClipToPadding(false);
                panel.setScrollBarStyle(View.SCROLLBARS_INSIDE_INSET);

                var inner = new LinearLayout(context);
                inner.setOrientation(LinearLayout.VERTICAL);
                mChangelogList = inner;

                var whatsNew = new TextView(context);
                whatsNew.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
                whatsNew.setTextSize(14);
                whatsNew.setLineSpacing(content.dp(3), 1.1f);
                whatsNew.setText(buildWhatsNewText());
                var wp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                wp.bottomMargin = content.dp(16);
                inner.addView(whatsNew, wp);

                if (sChangelogs.isDone()) {
                    addChangelogs(this, sChangelogs.getResult());
                } else {
                    var progressBar = new ProgressBar(context);
                    progressBar.setIndeterminate(true);
                    var pp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                    pp.gravity = Gravity.CENTER;
                    inner.addView(progressBar, pp);

                    final WeakReference<DashboardFragment> weakThis = new WeakReference<>(this);
                    sChangelogs.addCallback(s -> addChangelogs(weakThis.get(), s));
                }

                panel.addView(inner, MATCH_PARENT, WRAP_CONTENT);
                ThemeControl.makeElevatedCard(context, panel, value);
                var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1);
                params.setMargins(dp4, dp4, dp4, dp4);
                content.addView(panel, params);
            }

            var sv = new ScrollView(context);
            content.setPadding(dp4, dp4, dp4, dp4);
            sv.addView(content, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
            var svp = new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT);
            svp.bottomMargin = content.dp(20);
            layout.addView(sv, svp);
        }

        {
            var tv = new TextView(getContext());
            tv.setTextSize(12);
            tv.setText("Copyright \u00A9 2019-2026 BloCamLimb. Retro port for Cleanroom 1.12.2.");
            var params = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
            layout.addView(tv, params);
        }

        layout.setLayoutTransition(new LayoutTransition());
        return mLayout = layout;
    }

    private static CharSequence buildLinksText() {
        var sb = new SpannableStringBuilder();
        sb.append(I18n.format("gui.modernui.sourceCode_ssss", "", "", "", "").trim()).append(" ");
        appendLink(sb, "ModernUI", "https://github.com/BloCamLimb/ModernUI");
        sb.append("  ");
        appendLink(sb, "ModernUI-MC", "https://github.com/BloCamLimb/ModernUI-MC");
        sb.append("\n");
        sb.append(I18n.format("gui.modernui.modReleases_ssss", "", "", "", "").trim()).append(" ");
        appendLink(sb, "CurseForge", "https://www.curseforge.com/minecraft/mc-mods/modern-ui");
        sb.append("  ");
        appendLink(sb, "Modrinth", "https://modrinth.com/mod/modern-ui");
        sb.append("\n");
        sb.append(I18n.format("gui.modernui.community_ssss", "", "", "", "").trim()).append(" ");
        appendLink(sb, "Discord", "https://discord.gg/kmyGKt2");
        return sb;
    }

    private static CharSequence buildWhatsNewText() {
        var sb = new SpannableStringBuilder();
        String heading = I18n.format("gui.modernui.whatsNewIn_s", "Modern UI 3.13.0 (Cleanroom)");
        sb.append(heading);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, heading.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("\n\n");
        sb.append("\u2022 Modern UI 3.13.0 Framework + Arc3D Granite on SDL3\n");
        sb.append("\u2022 Fragment Lifecycle, MuiModApi, SimpleScreen & MenuScreen\n");
        sb.append("\u2022 Material 3 Preferences Center with Context Menu Reset\n");
        sb.append("\u2022 Preferred Font Picker, FourColorPicker & Advanced Diagnostics\n");
        sb.append("\u2022 Music Visualizer with Bass Particles & Native File Picker");
        return sb;
    }

    private static void appendLink(SpannableStringBuilder sb, String label, String url) {
        int start = sb.length();
        sb.append(label);
        sb.setSpan(new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                openUrl(url);
            }
        }, start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void openUrl(String url) {
        CompletableFuture.runAsync(() -> {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI.create(url));
                }
            } catch (Exception e) {
                ModernUI.LOGGER.warn(CenterFragment2.MARKER, "Failed to open URL {}", url, e);
            }
        });
    }

    private static void addChangelogs(@Nullable DashboardFragment f, @Nullable String result) {
        ViewGroup list;
        if (f == null || (list = f.mChangelogList) == null) {
            return;
        }
        if (list.getChildCount() > 1) {
            list.removeViewAt(1);
        }
        TextView tv = new TextView(list.getContext());
        tv.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
        tv.setTextSize(13);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
        if (result != null) {
            tv.setText(result);
        } else {
            var sb = new SpannableStringBuilder();
            appendLink(sb, "Full Changelog\u2026",
                    "https://github.com/BloCamLimb/ModernUI-MC/blob/master/changelogs.md");
            tv.setText(sb);
        }
        list.addView(tv);
    }

    // ---- Still Alive Easter Egg ----

    private Runnable mUpdateText;
    private StillAlive.Event[] mEvents;
    private int mEventIndex;
    private long mEventStartTime;
    private String mLyricLine;
    private int mLyricIndex;
    private int mLyricStartTime;
    private int mLyricInterval;
    private boolean mLyricNeedsWrap;
    private int mCreditIndex;
    private int mCreditStartTime;
    private int mCreditInterval;

    private void prepareEasterEgg(View button) {
        if (++mClickCount == 7 && mLayout != null) {
            mLayout.removeAllViews();
            mChangelogList = null;
            mLayout.postDelayed(this::playStillAlive, 2000);
        }
    }

    private void playStillAlive() {
        if (mLayout == null || !mLayout.isAttachedToWindow()) {
            return;
        }
        Context context = requireContext();
        GridLayout gridLayout = new GridLayout(context);
        gridLayout.setRowCount(2);
        gridLayout.setColumnCount(2);
        gridLayout.setUseDefaultMargins(true);

        Typeface monoFont = Typeface.getSystemFont("JetBrains Mono Medium");
        if (monoFont == Typeface.SANS_SERIF) {
            monoFont = Typeface.MONOSPACED;
        }
        TypedValue value = new TypedValue();

        {
            var tv = new TextView(context);
            tv.setTypeface(monoFont);
            tv.setTextSize(14);
            tv.setLineSpacing(0, 1.5f / 1.1f);
            tv.setText("", TextView.BufferType.EDITABLE);
            tv.setTextDirection(View.TEXT_DIRECTION_LTR);
            ThemeControl.makeOutlinedCard(context, tv, value);
            var params = new GridLayout.LayoutParams();
            params.rowSpec = GridLayout.spec(0, 2, 1F);
            params.columnSpec = GridLayout.spec(0, 1, 1F);
            params.width = 0;
            params.height = 0;
            gridLayout.addView(tv, params);
            mLyricView = tv;
        }

        {
            var tv = new TextView(context);
            tv.setTypeface(monoFont);
            tv.setTextSize(14);
            tv.setLineSpacing(0, 1.5f / 1.1f);
            tv.setText("", TextView.BufferType.EDITABLE);
            tv.setTextDirection(View.TEXT_DIRECTION_LTR);
            tv.setGravity(Gravity.BOTTOM);
            ThemeControl.makeOutlinedCard(context, tv, value);
            var params = new GridLayout.LayoutParams();
            params.rowSpec = GridLayout.spec(0, 1F);
            params.columnSpec = GridLayout.spec(1, 1F);
            params.width = 0;
            params.height = 0;
            gridLayout.addView(tv, params);
            mCreditView = tv;
        }

        {
            var tv = new TextView(context);
            tv.setTypeface(monoFont);
            tv.setTextSize(14);
            tv.setLineSpacing(0, 1.5f / 1.1f);
            tv.setTextDirection(View.TEXT_DIRECTION_LTR);
            tv.setGravity(Gravity.CENTER);
            ThemeControl.makeOutlinedCard(context, tv, value);
            var params = new GridLayout.LayoutParams();
            params.rowSpec = GridLayout.spec(1, 1.1F);
            params.columnSpec = GridLayout.spec(1, 1F);
            params.width = 0;
            params.height = 0;
            gridLayout.addView(tv, params);
            mArtView = tv;
        }

        mLayout.addView(gridLayout);

        mEvents = StillAlive.Event.getEvents();
        mEventIndex = 0;
        mEventStartTime = System.nanoTime();
        mCreditInterval = 0;
        mUpdateText = this::tickStillAlive;
        tickStillAlive();
    }

    private void tickStillAlive() {
        if (mLayout == null || !mLayout.isAttachedToWindow() || mEvents == null) {
            return;
        }
        int time = (int) ((System.nanoTime() - mEventStartTime) / 1_000_000L);
        while (mEventIndex < mEvents.length) {
            var e = mEvents[mEventIndex];
            if (time < e.time()) {
                break;
            }
            tickLyric(time);
            switch (e.kind()) {
                case StillAlive.Event.WORDS_WRAP, StillAlive.Event.WORDS_NOWRAP -> {
                    mLyricLine = e.payload();
                    mLyricIndex = 0;
                    mLyricStartTime = e.time();
                    int interval = e.arg();
                    mLyricInterval = interval < 0
                            ? Math.max(1, mEvents[mEventIndex + 1].time() - mLyricStartTime)
                            : Math.max(1, interval);
                    mLyricNeedsWrap = e.kind() == StillAlive.Event.WORDS_WRAP;
                }
                case StillAlive.Event.ASCII_ART -> mArtView.setText(StillAlive.ASCII_ARTS[e.arg()]);
                case StillAlive.Event.CLEAR_SCREEN -> mLyricView.getEditableText().clear();
                case StillAlive.Event.PLAY_MUSIC -> StillAlive.getInstance().start();
                case StillAlive.Event.SHOW_CREDITS -> {
                    mCreditIndex = 0;
                    mCreditStartTime = e.time();
                    mCreditInterval = Math.max(1, mEvents[mEvents.length - 1].time() - mCreditStartTime);
                }
            }
            mEventIndex++;
        }
        if (mEventIndex == mEvents.length) {
            mEvents = null;
            mLyricLine = null;
            return;
        }
        tickLyric(time);
        mLayout.postDelayed(mUpdateText, 50);
    }

    private void tickLyric(int time) {
        if (mLyricLine != null) {
            int count = mLyricLine.length();
            if (mLyricIndex < count) {
                int end = Math.min((time - mLyricStartTime) * count / mLyricInterval + 1, count);
                if (mLyricIndex < end) {
                    mLyricView.getEditableText().append(mLyricLine, mLyricIndex, end);
                    mLyricIndex = end;
                }
            }
            if (mLyricNeedsWrap && mLyricIndex == count) {
                mLyricView.getEditableText().append('\n');
                mLyricNeedsWrap = false;
            }
        }
        if (mCreditInterval > 0) {
            int count = StillAlive.CREDITS.length();
            int end = Math.min((time - mCreditStartTime) * count / mCreditInterval + 1, count);
            if (mCreditIndex < end) {
                mCreditView.getEditableText().append(StillAlive.CREDITS, mCreditIndex, end);
                mCreditIndex = end;
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mLayout = null;
        mChangelogList = null;
        StillAlive.stop();
    }

    static class WrappingLinearLayout extends LinearLayout {

        private int mWrapWidth;
        private int mChildMaxWidth;

        public WrappingLinearLayout(Context context) {
            super(context);
        }

        public void setWrapWidth(int wrapWidth) {
            mWrapWidth = wrapWidth;
        }

        public void setChildMaxWidth(int childMaxWidth) {
            mChildMaxWidth = childMaxWidth;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int orientation = width >= mWrapWidth ? HORIZONTAL : VERTICAL;
            setOrientation(orientation);
            if (getChildCount() >= 2) {
                var lp0 = (LinearLayout.LayoutParams) getChildAt(0).getLayoutParams();
                var lp1 = (LinearLayout.LayoutParams) getChildAt(1).getLayoutParams();
                if (orientation == HORIZONTAL) {
                    int h = dp(420);
                    lp0.height = h;
                    lp1.height = h;
                } else {
                    lp0.height = WRAP_CONTENT;
                    lp1.height = dp(260);
                }
            }
            if (mChildMaxWidth > 0) {
                int limit = orientation == HORIZONTAL
                        ? getChildCount() * mChildMaxWidth : mChildMaxWidth;
                if (width > limit) {
                    widthMeasureSpec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.EXACTLY);
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    public static class Changelogs {

        private CompletableFuture<String> future;
        private String result;
        private ArrayList<Consumer<String>> callbacks;

        public Changelogs(Executor uiExecutor) {
            future = CompletableFuture.supplyAsync(() -> {
                HttpURLConnection connection = null;
                try {
                    var url = URI.create(
                            "https://raw.githubusercontent.com/BloCamLimb/ModernUI-MC/refs/heads/master/changelogs.md")
                            .toURL();
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setConnectTimeout(15_000);
                    connection.setReadTimeout(30_000);
                    connection.connect();
                    var sb = new StringBuilder();
                    try (var br = new BufferedReader(new InputStreamReader(
                            connection.getInputStream(), StandardCharsets.UTF_8))) {
                        for (int i = 0; i < 160; i++) {
                            String line = br.readLine();
                            if (line == null) {
                                break;
                            }
                            if (line.startsWith("===")) {
                                sb.setLength(0);
                            } else {
                                sb.append(line).append('\n');
                            }
                        }
                    }
                    return sb.toString();
                } catch (IOException e) {
                    throw new CompletionException(e);
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }).whenCompleteAsync((res, ex) -> {
                if (ex != null) {
                    Throwable cause = ex instanceof CompletionException ? ex.getCause() : ex;
                    ModernUI.LOGGER.warn(CenterFragment2.MARKER, "Failed to fetch changelogs: {}", cause.getMessage());
                } else {
                    result = res;
                }
                future = null;
                if (callbacks != null) {
                    callbacks.forEach(c -> c.accept(result));
                }
                callbacks = null;
            }, uiExecutor);
        }

        public boolean isDone() {
            return future == null;
        }

        public void addCallback(@NonNull Consumer<String> cb) {
            if (callbacks == null) {
                callbacks = new ArrayList<>();
            }
            callbacks.add(cb);
        }

        @Nullable
        public String getResult() {
            return result;
        }
    }
}
