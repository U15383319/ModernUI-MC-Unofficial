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
import icyllis.modernui.animation.AnimationUtils;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.MathUtil;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.Rect;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.mc.cleanroom.ui.FileDialogUtil;
import icyllis.modernui.mc.client.music.MusicPlayer;
import icyllis.modernui.mc.client.ui.MusicPanel;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.SeekBar;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.resources.I18n;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Upstream-style Music Fragment with bass-reactive particle spectrum visualizer,
 * SDL3 file picker (open any .ogg/.wav), mute toggle, seek bar, and local music/ folder playlist.
 */
public class MusicFragment extends Fragment {

    private final MusicPlayer mMusicPlayer = MusicPlayer.INSTANCE;
    private SpectrumDrawable mSpectrumDrawable;

    private Button mTitleButton;
    private Button mPlayButton;
    private SeekLayout mSeekLayout;
    private Button mMuteButton;
    private SeekBar mVolumeBar;
    private LinearLayout mPlaylistView;

    private float mRememberedGain = 0.8f;
    private boolean mTracking;
    private List<File> mPlaylist;
    private File mShownTrack;
    private int mPrimaryColor;
    private int mSecondaryTextColor;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable DataSet savedInstanceState) {
        var context = requireContext();
        var value = new TypedValue();
        context.getTheme().resolveAttribute(R.ns, R.attr.colorPrimary, value, true);
        mPrimaryColor = value.data;
        context.getTheme().resolveAttribute(R.ns, R.attr.colorOnSurfaceVariant, value, true);
        mSecondaryTextColor = value.data;

        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        // Spectrum + Particles
        {
            var view = new View(context);
            mSpectrumDrawable = new SpectrumDrawable(
                    mMusicPlayer, content.dp(10), content.dp(2), content.dp(260));
            view.setBackground(mSpectrumDrawable);
            content.addView(view, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        }

        // Controls Card
        {
            var control = new LinearLayout(context);
            control.setOrientation(LinearLayout.VERTICAL);
            ThemeControl.makeElevatedCard(context, control, new TypedValue());

            {
                var row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);

                // Title / Browse file button
                {
                    var button = new Button(context, null, R.attr.borderlessButtonStyle);
                    button.setSingleLine();
                    button.setOnClickListener(v -> FileDialogUtil.openFile(
                            "Audio Files (Ogg Vorbis, WAV)", "ogg;wav",
                            MusicPlayer.getMusicFolder().getAbsolutePath(),
                            path -> {
                                if (path != null) {
                                    mMusicPlayer.play(new File(path));
                                    updateState();
                                }
                            }));
                    button.setMinWidth(button.dp(180));
                    mTitleButton = button;
                    row.addView(button, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
                }

                // Transport buttons: Prev / Play-Pause / Next
                {
                    var transport = new LinearLayout(context);
                    transport.setOrientation(LinearLayout.HORIZONTAL);
                    transport.setGravity(Gravity.CENTER);

                    var prev = new Button(context, null, R.attr.borderlessButtonStyle);
                    prev.setText("\u23EE");
                    prev.setTextSize(18f);
                    prev.setOnClickListener(v -> {
                        mMusicPlayer.skip(-1);
                        updateState();
                    });
                    transport.addView(prev, WRAP_CONTENT, WRAP_CONTENT);

                    var play = new Button(context, null, R.attr.borderlessButtonStyle);
                    play.setTextSize(24f);
                    play.setPadding(0, 0, 0, 0);
                    play.setMinWidth(play.dp(72));
                    play.setOnClickListener(v -> {
                        if (mMusicPlayer.getTrack() == null) {
                            List<File> list = mMusicPlayer.getPlaylist();
                            if (!list.isEmpty()) {
                                mMusicPlayer.play(list.get(0));
                            }
                        } else {
                            mMusicPlayer.togglePlay();
                        }
                        updateState();
                    });
                    mPlayButton = play;
                    CenterFragment2.sTestViews.put("music:play", play);
                    transport.addView(play, WRAP_CONTENT, WRAP_CONTENT);

                    var next = new Button(context, null, R.attr.borderlessButtonStyle);
                    next.setText("\u23ED");
                    next.setTextSize(18f);
                    next.setOnClickListener(v -> {
                        mMusicPlayer.skip(1);
                        updateState();
                    });
                    transport.addView(next, WRAP_CONTENT, WRAP_CONTENT);

                    row.addView(transport, WRAP_CONTENT, WRAP_CONTENT);
                }

                // Mute + Volume
                {
                    var volLayout = new LinearLayout(context);
                    volLayout.setOrientation(LinearLayout.HORIZONTAL);
                    volLayout.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);

                    var mute = new Button(context, null, R.attr.borderlessButtonStyle);
                    mute.setTextSize(18);
                    int dp44 = volLayout.dp(44);
                    mute.setMinWidth(dp44);
                    mute.setMinimumWidth(dp44);
                    mute.setOnClickListener(v -> {
                        if (mMusicPlayer.getGain() > 0f) {
                            mRememberedGain = mMusicPlayer.getGain();
                            mMusicPlayer.setGain(0f);
                        } else {
                            mMusicPlayer.setGain(mRememberedGain > 0f ? mRememberedGain : 0.5f);
                        }
                        mVolumeBar.setProgress(Math.round(mMusicPlayer.getGain() * 10000));
                        updateMuteButton();
                    });
                    mMuteButton = mute;
                    volLayout.addView(mute, WRAP_CONTENT, WRAP_CONTENT);

                    var seekBar = new SeekBar(context);
                    seekBar.setMax(10000);
                    seekBar.setClickable(true);
                    seekBar.setProgress(Math.round(mMusicPlayer.getGain() * 10000));
                    seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                        @Override
                        public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                            if (fromUser) {
                                float g = progress / 10000f;
                                mMusicPlayer.setGain(g);
                                if (g > 0f) {
                                    mRememberedGain = g;
                                }
                                updateMuteButton();
                            }
                        }
                    });
                    mVolumeBar = seekBar;
                    var lp = new LinearLayout.LayoutParams(volLayout.dp(160), WRAP_CONTENT);
                    lp.gravity = Gravity.CENTER;
                    volLayout.addView(seekBar, lp);

                    updateMuteButton();
                    row.addView(volLayout, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
                }

                control.addView(row, MATCH_PARENT, WRAP_CONTENT);
            }

            // Seek bar
            {
                var seekLayout = new SeekLayout(context, 12);
                mSeekLayout = seekLayout;
                CenterFragment2.sTestViews.put("music:progress", seekLayout.mSeekBar);

                seekLayout.mSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        if (fromUser) {
                            float length = mMusicPlayer.getLength();
                            mSeekLayout.mMinText.setText(formatTime((int) (progress / 10000f * length)));
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                        mTracking = true;
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        mTracking = false;
                        if (mMusicPlayer.getTrack() != null) {
                            mMusicPlayer.seek(seekBar.getProgress() / 10000f);
                        }
                    }
                });
                control.addView(seekLayout, MATCH_PARENT, WRAP_CONTENT);
            }

            int dp6 = content.dp(6);
            var cp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            cp.setMargins(dp6, dp6, dp6, dp6);
            content.addView(control, cp);
        }

        // Local music/ playlist card (compact scrollable area)
        {
            var playlistCard = new LinearLayout(context);
            playlistCard.setOrientation(LinearLayout.VERTICAL);
            ThemeControl.makeOutlinedCard(context, playlistCard, new TypedValue());

            var header = new LinearLayout(context);
            header.setGravity(Gravity.CENTER_VERTICAL);
            var pTitle = new TextView(context);
            pTitle.setText(I18n.format("modernui.music.playlist"));
            pTitle.setTextSize(14);
            pTitle.setTextColor(mPrimaryColor);
            header.addView(pTitle, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

            var refresh = new Button(context, null, R.attr.borderlessButtonStyle);
            refresh.setText(I18n.format("modernui.music.refresh"));
            refresh.setOnClickListener(v -> {
                mMusicPlayer.refreshPlaylist();
                updateState();
            });
            header.addView(refresh);

            var open = new Button(context, null, R.attr.borderlessButtonStyle);
            open.setText(I18n.format("modernui.music.openFolder"));
            open.setOnClickListener(v -> Core.postOnMainThread(MusicPanel::openMusicFolder));
            header.addView(open);

            playlistCard.addView(header, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

            var scroll = new ScrollView(context);
            mPlaylistView = new LinearLayout(context);
            mPlaylistView.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(mPlaylistView, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            playlistCard.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, playlistCard.dp(110)));

            int dp6 = content.dp(6);
            var pp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            pp.setMargins(dp6, 0, dp6, dp6);
            content.addView(playlistCard, pp);
        }

        if (mMusicPlayer.getPlaylist().isEmpty()) {
            mMusicPlayer.refreshPlaylist();
        }
        updateState();
        mSeekLayout.post(this::tickProgress);
        return content;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mTitleButton = null;
        mPlayButton = null;
        mSeekLayout = null;
        mMuteButton = null;
        mVolumeBar = null;
        mPlaylistView = null;
        mSpectrumDrawable = null;
    }

    private void tickProgress() {
        if (mSeekLayout == null) {
            return;
        }
        updateState();
        mSeekLayout.postDelayed(this::tickProgress, 200);
    }

    private void updateState() {
        if (mTitleButton == null || mSeekLayout == null) {
            return;
        }
        File track = mMusicPlayer.getTrack();
        String error = mMusicPlayer.getError();
        if (error != null) {
            mTitleButton.setText(error);
        } else {
            mTitleButton.setText(track != null ? trackName(track) : I18n.format("modernui.music.noTrack"));
        }
        mPlayButton.setText(mMusicPlayer.isPlaying() ? "\u23F8" : "\u23F5");
        float time = mMusicPlayer.getTime();
        float length = mMusicPlayer.getLength();
        if (!mTracking) {
            mSeekLayout.mMinText.setText(formatTime((int) time));
            mSeekLayout.mSeekBar.setProgress(length > 0 ? Math.round(time / length * 10000) : 0);
        }
        mSeekLayout.mMaxText.setText(formatTime((int) length));
        if (mMusicPlayer.isPlaying() && mSpectrumDrawable != null) {
            mSpectrumDrawable.invalidateSelf();
        }
        List<File> playlist = mMusicPlayer.getPlaylist();
        if (!playlist.equals(mPlaylist) || track != mShownTrack) {
            mPlaylist = playlist;
            mShownTrack = track;
            rebuildPlaylist(playlist, track);
        }
    }

    private void rebuildPlaylist(List<File> playlist, @Nullable File current) {
        if (mPlaylistView == null) {
            return;
        }
        mPlaylistView.removeAllViews();
        var context = requireContext();
        if (playlist.isEmpty()) {
            var empty = new TextView(context);
            empty.setText(I18n.format("modernui.music.empty"));
            empty.setTextSize(13);
            empty.setTextColor(mSecondaryTextColor);
            empty.setPadding(0, empty.dp(6), 0, empty.dp(6));
            mPlaylistView.addView(empty);
            return;
        }
        for (File file : playlist) {
            var row = new TextView(context);
            row.setText(trackName(file));
            row.setTextSize(13);
            row.setSingleLine();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(row.dp(28));
            if (file.equals(current)) {
                row.setTextColor(mPrimaryColor);
            }
            row.setClickable(true);
            row.setOnClickListener(v -> {
                mMusicPlayer.play(file);
                updateState();
            });
            mPlaylistView.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
    }

    private void updateMuteButton() {
        if (mMuteButton == null) {
            return;
        }
        String text = mMusicPlayer.getGain() != 0f ? "\uD83D\uDD0A\uFE0E" : "\uD83D\uDD07\uFE0E";
        if (!text.equals(mMuteButton.getText())) {
            mMuteButton.setText(text);
        }
    }

    private static String trackName(@NonNull File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String formatTime(int seconds) {
        if (seconds < 0) {
            seconds = 0;
        }
        int minutes = seconds / 60;
        seconds -= minutes * 60;
        int hours = minutes / 60;
        minutes -= hours * 60;
        return String.format("%d:%02d:%02d", hours, minutes, seconds);
    }

    public static class SeekLayout extends LinearLayout {

        final TextView mMinText;
        final SeekBar mSeekBar;
        final TextView mMaxText;

        public SeekLayout(Context context, float textSize) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);

            mMinText = new TextView(context);
            mMinText.setTextSize(textSize);
            mMinText.setMinWidth(dp(60));
            mMinText.setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
            addView(mMinText);

            mSeekBar = new SeekBar(context);
            mSeekBar.setMax(10000);
            mSeekBar.setClickable(true);
            var lp = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.weight = 1;
            addView(mSeekBar, lp);

            mMaxText = new TextView(context);
            mMaxText.setTextSize(textSize);
            mMaxText.setMinWidth(dp(60));
            mMaxText.setTextAlignment(TEXT_ALIGNMENT_VIEW_END);
            addView(mMaxText);
        }
    }

    /**
     * Port of upstream {@code MusicFragment.SpectrumDrawable} with bass-reactive particles.
     */
    public static class SpectrumDrawable extends Drawable {

        private static final Random RANDOM = new Random();
        private static final int AMPLITUDE_LENGTH = MusicPlayer.SPECTRUM_BANDS;
        private static final int MAX_PARTICLES = 60;

        private final MusicPlayer mPlayer;
        private final float[] mRawAmplitudes = new float[AMPLITUDE_LENGTH];
        private final float[] mAmplitudes = new float[AMPLITUDE_LENGTH];
        private long mLastAnimationTime;
        private final int mBandWidth;
        private final int mBandGap;
        private final int mBandHeight;
        private float mLastBassAmplitude;

        private static final class Particle {
            float x, y, xVel, yVel;

            Particle(float x, float y, float xVel, float yVel) {
                this.x = x;
                this.y = y;
                this.xVel = xVel;
                this.yVel = yVel;
            }
        }

        private final List<Particle> mParticleList = new ArrayList<>(MAX_PARTICLES);

        public SpectrumDrawable(MusicPlayer player, int bandWidth, int bandGap, int bandHeight) {
            mPlayer = player;
            mBandWidth = bandWidth;
            mBandGap = bandGap;
            mBandHeight = bandHeight;
        }

        private void computeParticles(float multiplier, long deltaMillis) {
            float delta = Math.min(deltaMillis, 100) / 1000f;
            for (var it = mParticleList.listIterator(); it.hasNext(); ) {
                var p = it.next();
                float newX = p.x + p.xVel * delta;
                float newY = p.y + p.yVel * delta;
                if (newY < -0.1f) {
                    it.remove();
                    continue;
                }
                if (newX < 0 || newX > 1) {
                    float d = Math.max(-newX, newX - 1);
                    newX = newX < 0 ? d : 1 - d;
                    p.xVel = -p.xVel * 0.8f;
                }
                p.x = newX;
                p.y = newY;
                float velSq = p.xVel * p.xVel + p.yVel * p.yVel;
                float vel = (float) Math.sqrt(velSq);
                if (vel > 0.00001f) {
                    p.xVel = Math.max(0, Math.abs(p.xVel) - (Math.abs(p.xVel) / vel) * velSq * 0.003f)
                            * Math.signum(p.xVel);
                    float y1 = Math.max(0, Math.abs(p.yVel) - (Math.abs(p.yVel) / vel) * velSq * 0.003f)
                            * Math.signum(p.yVel);
                    p.yVel = Math.min(y1, p.yVel - 0.5f * delta);
                } else {
                    p.yVel -= 0.5f * delta;
                }
            }

            if ((mLastBassAmplitude >= 0.024f && multiplier >= 1.25f) ||
                    (mLastBassAmplitude >= 0.016f && multiplier >= 2.5f) ||
                    (mLastBassAmplitude >= 0.008f && multiplier >= 3.75f)) {
                int count = Math.min((int) Math.min(multiplier, 6), MAX_PARTICLES - mParticleList.size());
                while (count-- > 0) {
                    boolean leftSide = RANDOM.nextBoolean();
                    float x = leftSide ? 0 : 1;
                    float y = RANDOM.nextFloat() * 0.6f + 0.25f;
                    float xVel = RANDOM.nextFloat() * 0.2f + 0.1f;
                    if (!leftSide) {
                        xVel = -xVel;
                    }
                    float vel = Math.min(0.08f * multiplier, 0.3f);
                    float yVel = (float) Math.sqrt(Math.max(0, vel - xVel * xVel));
                    mParticleList.add(new Particle(x, y, xVel, yVel));
                }
            }
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) {
                return;
            }
            long time = AnimationUtils.currentAnimationTimeMillis();
            long delta = mLastAnimationTime == 0 ? 16 : Math.min(time - mLastAnimationTime, 100);
            mLastAnimationTime = time;

            if (mPlayer.isPlaying()) {
                mPlayer.getAmplitudes(mRawAmplitudes);
                for (int i = 0; i < AMPLITUDE_LENGTH; i++) {
                    mAmplitudes[i] = Math.max(mAmplitudes[i], mRawAmplitudes[i]);
                }
            }

            boolean invalidate = mPlayer.isPlaying();
            for (int i = 0; i < AMPLITUDE_LENGTH; i++) {
                if (mAmplitudes[i] > 0) {
                    invalidate = true;
                }
                mAmplitudes[i] = Math.max(0, mAmplitudes[i] - delta * 2.5e-5f * 180f * (mAmplitudes[i] + 0.06f));
            }

            int bassLen = Math.max(1, AMPLITUDE_LENGTH / 8);
            float bassAmplitude = 0;
            for (int i = 0; i < bassLen; i++) {
                bassAmplitude += mAmplitudes[i];
            }
            bassAmplitude /= bassLen;
            float multiplier = mLastBassAmplitude > 1e-5f ? bassAmplitude / mLastBassAmplitude : 0;
            computeParticles(multiplier, delta);
            mLastBassAmplitude = bassAmplitude;
            if (!mParticleList.isEmpty()) {
                invalidate = true;
            }

            float availW = b.width() - mBandWidth * 2f;
            float step = Math.min(mBandWidth + mBandGap, availW / AMPLITUDE_LENGTH);
            float barW = Math.max(2f, step - mBandGap);
            float totalW = step * AMPLITUDE_LENGTH - mBandGap;
            float x = b.centerX() - totalW / 2f;
            float bottom = b.bottom - mBandWidth;
            float maxH = Math.min(mBandHeight, b.height() - mBandWidth * 2f);

            var paint = Paint.obtain();
            float alphaMult = 1.5f + MathUtil.sin(time / 600f) / 2f;
            paint.setRGBA(160, 155, 230, (int) (64 * alphaMult));
            float radius = maxH * 0.04f;
            for (Particle p : mParticleList) {
                canvas.drawCircle(b.left + p.x * b.width(), b.top + (1 - p.y) * b.height(), radius, paint);
            }

            for (int i = 0; i < AMPLITUDE_LENGTH; i++) {
                paint.setRGBA(100 + i * 2, 220 - i * 2, Math.max(0, 240 - i * 4), 255);
                float h = Math.max(2f, Math.min(1f, mAmplitudes[i]) * maxH);
                canvas.drawRoundRect(x, bottom - h, x + barW, bottom, barW * 0.25f, paint);
                x += step;
            }
            paint.recycle();

            if (invalidate) {
                invalidateSelf();
            }
        }
    }
}
