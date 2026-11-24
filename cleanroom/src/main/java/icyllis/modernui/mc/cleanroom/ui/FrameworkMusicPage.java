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
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.mc.client.music.MusicPlayer;
import icyllis.modernui.mc.client.ui.MusicPanel;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.SeekBar;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.resources.I18n;

import javax.annotation.Nonnull;
import java.io.File;
import java.util.List;
import java.util.function.Supplier;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * The music tab of the framework settings center: the local music player with
 * playback controls, a spectrum and the playlist.
 */
final class FrameworkMusicPage {

    private final Context mContext;
    private final MusicPlayer mPlayer = MusicPlayer.INSTANCE;
    private final int mPrimaryColor;
    private final int mTextColor;

    private final Page mView;
    private final TextView mTitle;
    private final TextView mTimeLeft;
    private final TextView mTimeRight;
    private final SeekBar mProgress;
    private final Button mPlayButton;
    private final LinearLayout mPlaylistView;
    private final Spectrum mSpectrum;
    private boolean mTracking;

    private List<File> mPlaylist;
    private File mShownTrack;

    FrameworkMusicPage(Context context, Supplier<LinearLayout> cardFactory) {
        mContext = context;
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(R.ns, R.attr.colorPrimary, value, true);
        mPrimaryColor = value.data;
        context.getTheme().resolveAttribute(R.ns, R.attr.colorOnSurfaceVariant, value, true);
        mTextColor = value.data;

        mView = new Page(context);
        mView.setOrientation(LinearLayout.VERTICAL);

        // now playing
        LinearLayout player = cardFactory.get();
        int dp8 = player.dp(8);
        player.setPadding(player.dp(16), dp8, player.dp(16), dp8);

        mTitle = new TextView(context);
        mTitle.setTextSize(18);
        mTitle.setSingleLine();
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        tp.topMargin = dp8;
        player.addView(mTitle, tp);

        mSpectrum = new Spectrum(context);
        player.addView(mSpectrum, new LinearLayout.LayoutParams(MATCH_PARENT, player.dp(64)));

        LinearLayout progressRow = new LinearLayout(context);
        progressRow.setGravity(Gravity.CENTER_VERTICAL);
        mTimeLeft = smallText(context);
        progressRow.addView(mTimeLeft);
        mProgress = new SeekBar(context, null, null, R.style.Widget_Material3_SeekBar_Slider);
        mProgress.setMax(1000);
        mProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mTracking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                mTracking = false;
                if (mPlayer.getTrack() != null) {
                    mPlayer.seek(seekBar.getProgress() / 1000f);
                }
            }
        });
        progressRow.addView(mProgress, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        mTimeRight = smallText(context);
        progressRow.addView(mTimeRight);
        player.addView(progressRow, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        FrameworkSettings.sTestViews.put("music:progress", mProgress);

        LinearLayout controls = new LinearLayout(context);
        controls.setGravity(Gravity.CENTER);
        Button previous = new Button(context, null, null, R.style.Widget_Material3_Button_TonalButton);
        previous.setText(I18n.format("modernui.music.previous"));
        previous.setOnClickListener(v -> mPlayer.skip(-1));
        mPlayButton = new Button(context, null, null, R.style.Widget_Material3_Button);
        mPlayButton.setOnClickListener(v -> {
            if (mPlayer.getTrack() == null) {
                List<File> playlist = mPlayer.getPlaylist();
                if (!playlist.isEmpty()) {
                    mPlayer.play(playlist.get(0));
                }
            } else {
                mPlayer.togglePlay();
            }
            update();
        });
        Button next = new Button(context, null, null, R.style.Widget_Material3_Button_TonalButton);
        next.setText(I18n.format("modernui.music.next"));
        next.setOnClickListener(v -> mPlayer.skip(1));
        int dp6 = controls.dp(6);
        for (Button b : new Button[]{previous, mPlayButton, next}) {
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            bp.setMargins(dp6, 0, dp6, 0);
            controls.addView(b, bp);
        }
        player.addView(controls, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        FrameworkSettings.sTestViews.put("music:play", mPlayButton);

        LinearLayout volumeRow = new LinearLayout(context);
        volumeRow.setGravity(Gravity.CENTER_VERTICAL);
        volumeRow.setMinimumHeight(volumeRow.dp(44));
        TextView volumeLabel = new TextView(context);
        volumeLabel.setText(I18n.format("modernui.music.volume"));
        volumeLabel.setTextSize(14);
        volumeRow.addView(volumeLabel);
        SeekBar volume = new SeekBar(context, null, null, R.style.Widget_Material3_SeekBar_Slider);
        volume.setMax(100);
        volume.setProgress(Math.round(mPlayer.getGain() * 100));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                mPlayer.setGain(progress / 100f);
            }
        });
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        vp.leftMargin = volumeRow.dp(8);
        volumeRow.addView(volume, vp);
        player.addView(volumeRow, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        mView.addView(player);

        // playlist
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView playlistTitle = new TextView(context);
        playlistTitle.setText(I18n.format("modernui.music.playlist"));
        playlistTitle.setTextSize(16);
        playlistTitle.setTextColor(mPrimaryColor);
        header.addView(playlistTitle, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        Button refresh = new Button(context, null, null, R.style.Widget_Material3_Button_TextButton);
        refresh.setText(I18n.format("modernui.music.refresh"));
        refresh.setOnClickListener(v -> {
            mPlayer.refreshPlaylist();
            update();
        });
        header.addView(refresh);
        Button open = new Button(context, null, null, R.style.Widget_Material3_Button_TextButton);
        open.setText(I18n.format("modernui.music.openFolder"));
        open.setOnClickListener(v -> Core.postOnMainThread(MusicPanel::openMusicFolder));
        header.addView(open);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        hp.topMargin = header.dp(12);
        mView.addView(header, hp);

        LinearLayout playlistCard = cardFactory.get();
        mPlaylistView = playlistCard;
        mView.addView(playlistCard);

        if (mPlayer.getPlaylist().isEmpty()) {
            mPlayer.refreshPlaylist();
        }
        update();
    }

    @Nonnull
    View getView() {
        return mView;
    }

    @Nonnull
    private TextView smallText(Context context) {
        TextView text = new TextView(context);
        text.setTextSize(12);
        text.setTextColor(mTextColor);
        text.setMinWidth(text.dp(52));
        text.setGravity(Gravity.CENTER);
        return text;
    }

    @Nonnull
    private static String formatTime(float seconds) {
        int s = Math.max(0, (int) seconds);
        int minutes = s / 60;
        return String.format("%d:%02d", minutes, s - minutes * 60);
    }

    @Nonnull
    private static String trackName(@Nonnull File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /**
     * Updates the views from the player, on the UI thread.
     */
    private void update() {
        File track = mPlayer.getTrack();
        String error = mPlayer.getError();
        if (error != null) {
            mTitle.setText(error);
        } else {
            mTitle.setText(track != null ? trackName(track) : I18n.format("modernui.music.noTrack"));
        }
        float time = mPlayer.getTime();
        float length = mPlayer.getLength();
        mTimeLeft.setText(formatTime(time));
        mTimeRight.setText(formatTime(length));
        if (!mTracking) {
            mProgress.setProgress(length > 0 ? Math.round(time / length * 1000) : 0);
        }
        mPlayButton.setText(I18n.format(mPlayer.isPlaying() ? "modernui.music.pause" : "modernui.music.play"));
        if (mPlayer.isPlaying()) {
            // the spectrum redraws itself while playing
            mSpectrum.invalidate();
        }

        List<File> playlist = mPlayer.getPlaylist();
        if (!playlist.equals(mPlaylist) || track != mShownTrack) {
            mPlaylist = playlist;
            mShownTrack = track;
            rebuildPlaylist(playlist, track);
        }
    }

    private void rebuildPlaylist(List<File> playlist, File track) {
        mPlaylistView.removeAllViews();
        if (playlist.isEmpty()) {
            TextView empty = new TextView(mContext);
            empty.setText(I18n.format("modernui.music.empty"));
            empty.setTextSize(14);
            empty.setTextColor(mTextColor);
            int dp8 = empty.dp(8);
            empty.setPadding(0, dp8, 0, dp8);
            mPlaylistView.addView(empty);
            return;
        }
        for (File file : playlist) {
            TextView row = new TextView(mContext);
            row.setText(trackName(file));
            row.setTextSize(14);
            row.setSingleLine();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(row.dp(36));
            if (file.equals(track)) {
                row.setTextColor(mPrimaryColor);
            }
            row.setClickable(true);
            row.setOnClickListener(v -> {
                mPlayer.play(file);
                update();
            });
            mPlaylistView.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
    }

    /**
     * Updates itself periodically while attached.
     */
    private final class Page extends LinearLayout {

        private final Runnable mTicker = new Runnable() {
            @Override
            public void run() {
                update();
                postDelayed(this, 200);
            }
        };

        Page(Context context) {
            super(context);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            postDelayed(mTicker, 200);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            removeCallbacks(mTicker);
        }
    }

    /**
     * Spectrum bars of the playing music, redrawn every frame while playing.
     */
    private final class Spectrum extends View {

        private final float[] mAmplitudes = new float[MusicPlayer.SPECTRUM_BANDS];
        private final float[] mShown = new float[MusicPlayer.SPECTRUM_BANDS];
        private final Paint mPaint = new Paint();

        Spectrum(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(@Nonnull Canvas canvas) {
            mPlayer.getAmplitudes(mAmplitudes);
            final int bands = mAmplitudes.length;
            final float width = getWidth();
            final float height = getHeight();
            final float gap = dp(2);
            final float barWidth = (width - gap * (bands - 1)) / bands;
            boolean moving = false;
            for (int i = 0; i < bands; i++) {
                // smooth falling
                float target = mPlayer.isPlaying() ? mAmplitudes[i] : 0;
                float shown = Math.max(target, mShown[i] - 0.03f);
                mShown[i] = shown;
                if (shown > 0) {
                    moving = true;
                }
                float h = Math.max(dp(2), shown * height);
                float x = i * (barWidth + gap);
                int alpha = 0x60 + (int) (shown * 0x9F);
                mPaint.setColor((alpha << 24) | (mPrimaryColor & 0xFFFFFF));
                canvas.drawRoundRect(x, height - h, x + barWidth, height, barWidth / 2, mPaint);
            }
            if (moving || mPlayer.isPlaying()) {
                invalidate();
            }
        }
    }
}
