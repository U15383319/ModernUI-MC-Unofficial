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

package icyllis.modernui.mc.client.ui;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.music.MusicPlayer;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.Util;
import org.lwjgl.Sys;

import javax.annotation.Nonnull;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The music player page of the settings center, like the original Modern UI music fragment:
 * track title, play controls, seek bar, volume bar, spectrum with particles, and a playlist
 * of the files in the music folder.
 */
public final class MusicPanel {

    private static final int TITLE_COLOR = 0xFF28A3F3;
    private static final int LABEL_COLOR = 0xFFE6E6E6;
    private static final int DIM_COLOR = 0xFFB4B4B4;
    private static final int ROW_HEIGHT = 13;
    private static final int SPECTRUM_HEIGHT = 64;
    private static final int BANDS = MusicPlayer.SPECTRUM_BANDS;

    private static final String ICON_PREV = "⏮";
    private static final String ICON_NEXT = "⏭";
    private static final String ICON_PLAY = "▶";
    private static final String ICON_PAUSE = "⏸";
    // text presentation
    private static final String ICON_MUTE = "🔈︎";
    private static final String ICON_LOUD = "🔊︎";

    private static final Random RANDOM = new Random();

    private final MusicPlayer mPlayer = MusicPlayer.INSTANCE;
    private final FontRenderer mFont;
    private List<File> mPlaylist;

    private final float[] mFetched = new float[BANDS];
    private final float[] mAmplitudes = new float[BANDS];
    private long mLastFetchTime;
    private long mLastFrameTime = Minecraft.getSystemTime();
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

    private static final int MAX_PARTICLES = 60;
    private final List<Particle> mParticles = new ArrayList<>();

    // layout of the last frame, in GUI pixels
    private float mPrevX, mPlayX, mNextX, mButtonsY;
    private float mSeekLeft, mSeekRight, mSeekY;
    private float mVolumeLeft, mVolumeRight, mVolumeY;
    private float mListTop;
    private float mFolderLeft, mFolderRight, mRefreshLeft, mRefreshRight, mListHeaderY;
    private int mLeft, mWidth;

    // 0 = none, 1 = seek, 2 = volume
    private int mDragging;
    private float mDragFraction;

    private final Animation mPlayHover = new Animation(0, 200);

    MusicPanel(@Nonnull FontRenderer font) {
        mFont = font;
        mPlaylist = mPlayer.refreshPlaylist();
    }

    int getHeight() {
        return 22 + 28 + 16 + 16 + SPECTRUM_HEIGHT + 8 + 16 + Math.max(mPlaylist.size(), 1) * ROW_HEIGHT + 4;
    }

    private static String formatTime(float seconds) {
        int s = Math.max(0, (int) seconds);
        int minutes = s / 60;
        s -= minutes * 60;
        int hours = minutes / 60;
        minutes -= hours * 60;
        return String.format("%d:%02d:%02d", hours, minutes, s);
    }

    private void drawText(String text, float x, float y, int color, float alpha) {
        mFont.drawString(text, x, y, ShapeRenderer.alpha(color, Math.max(alpha, 0.02f)), false);
    }

    private void drawCenteredScaled(String text, float cx, float y, int color, float scale, float alpha) {
        color = ShapeRenderer.alpha(color, Math.max(alpha, 0.02f));
        if (TextLayoutEngine.sEnabled) {
            float w = TextLayoutEngine.INSTANCE.getScaledAdvance(text, scale);
            TextLayoutEngine.INSTANCE.drawScaledText(text, cx - w / 2, y, color, false, scale);
        } else {
            GlStateManager.pushMatrix();
            GlStateManager.translate(cx, y, 0);
            GlStateManager.scale(scale, scale, 1);
            mFont.drawString(text, -mFont.getStringWidth(text) / 2f, 0, color, false);
            GlStateManager.popMatrix();
        }
    }

    void draw(int x, int y, int w, int mouseX, int mouseY, float alpha) {
        mLeft = x;
        mWidth = w;
        final float cx = x + w / 2f;
        final long now = Minecraft.getSystemTime();
        final long delta = Math.min(now - mLastFrameTime, 100);
        mLastFrameTime = now;

        // spectrum and particles are the background of the upper part
        final float spectrumTop = y + 22 + 28 + 16 + 16;
        final float spectrumBottom = spectrumTop + SPECTRUM_HEIGHT;
        updateSpectrum(now, delta);
        drawParticles(x, y, w, spectrumBottom - y, alpha);
        drawSpectrum(x, w, spectrumBottom, alpha);

        // title
        File track = mPlayer.getTrack();
        String title = track != null ? track.getName() : I18n.format("modernui.music.noTrack");
        String error = mPlayer.getError();
        drawCenteredScaled(mFont.trimStringToWidth(title, (int) (w / 1.25f)), cx, y + 4, TITLE_COLOR, 1.25f, alpha);
        if (error != null) {
            String e = mFont.trimStringToWidth(error, w);
            drawText(e, cx - mFont.getStringWidth(e) / 2f, y + 15, 0xFFFF6060, alpha);
        }

        // buttons
        mButtonsY = y + 22 + 13;
        mPlayX = cx;
        mPrevX = cx - 32;
        mNextX = cx + 32;
        boolean playHovered = Math.hypot(mouseX - mPlayX, mouseY - mButtonsY) <= 11;
        mPlayHover.animateTo(playHovered ? 1 : 0);
        ShapeRenderer.circle(mPlayX, mButtonsY, 11, ShapeRenderer.alpha(
                CenterScreen.THEME_COLOR, alpha * (0.75f + 0.25f * mPlayHover.get())));
        drawCenteredScaled(mPlayer.isPlaying() ? ICON_PAUSE : ICON_PLAY, mPlayX + (mPlayer.isPlaying() ? 0 : 0.5f),
                mButtonsY - 6, 0xFFFFFFFF, 1.5f, alpha);
        for (int i = 0; i < 2; i++) {
            float bx = i == 0 ? mPrevX : mNextX;
            boolean hovered = Math.hypot(mouseX - bx, mouseY - mButtonsY) <= 8;
            if (hovered) {
                ShapeRenderer.circle(bx, mButtonsY, 8, ShapeRenderer.alpha(0x40FFFFFF, alpha));
            }
            drawCenteredScaled(i == 0 ? ICON_PREV : ICON_NEXT, bx, mButtonsY - 4, LABEL_COLOR, 1.0f, alpha);
        }

        // seek bar
        float time = mPlayer.getTime();
        float length = mPlayer.getLength();
        float seekFraction = mDragging == 1 ? mDragFraction : (length > 0 ? time / length : 0);
        String left = formatTime(mDragging == 1 ? mDragFraction * length : time);
        String right = formatTime(length);
        mSeekY = y + 22 + 28 + 8;
        mSeekLeft = x + 44;
        mSeekRight = x + w - 44;
        drawText(left, mSeekLeft - 6 - mFont.getStringWidth(left), mSeekY - 4, DIM_COLOR, alpha);
        drawText(right, mSeekRight + 6, mSeekY - 4, DIM_COLOR, alpha);
        drawBar(mSeekLeft, mSeekRight, mSeekY, seekFraction, mouseX, mouseY, mDragging == 1, alpha);

        // volume bar
        mVolumeY = mSeekY + 16;
        mVolumeLeft = x + 44;
        mVolumeRight = x + w - 44;
        float gain = mDragging == 2 ? mDragFraction : mPlayer.getGain();
        drawText(ICON_MUTE, mVolumeLeft - 6 - mFont.getStringWidth(ICON_MUTE), mVolumeY - 4, DIM_COLOR, alpha);
        drawText(ICON_LOUD, mVolumeRight + 6, mVolumeY - 4, DIM_COLOR, alpha);
        drawBar(mVolumeLeft, mVolumeRight, mVolumeY, gain, mouseX, mouseY, mDragging == 2, alpha);

        // playlist
        mListHeaderY = spectrumBottom + 8;
        drawText(I18n.format("modernui.music.playlist"), x - 2, mListHeaderY + 4, CenterScreen.THEME_COLOR, alpha);
        String refresh = I18n.format("modernui.music.refresh");
        String folder = I18n.format("modernui.music.openFolder");
        mFolderRight = x + w;
        mFolderLeft = mFolderRight - mFont.getStringWidth(folder) - 8;
        mRefreshRight = mFolderLeft - 4;
        mRefreshLeft = mRefreshRight - mFont.getStringWidth(refresh) - 8;
        drawTextButton(folder, mFolderLeft, mFolderRight, mListHeaderY + 1, mouseX, mouseY, alpha);
        drawTextButton(refresh, mRefreshLeft, mRefreshRight, mListHeaderY + 1, mouseX, mouseY, alpha);
        mListTop = mListHeaderY + 16;
        if (mPlaylist.isEmpty()) {
            String empty = I18n.format("modernui.music.empty");
            drawText(mFont.trimStringToWidth(empty, w), x, mListTop + 2, DIM_COLOR, alpha);
        } else {
            for (int i = 0; i < mPlaylist.size(); i++) {
                File file = mPlaylist.get(i);
                float rowTop = mListTop + i * ROW_HEIGHT;
                boolean hovered = mouseX >= x - 4 && mouseX < x + w + 4 && mouseY >= rowTop &&
                        mouseY < rowTop + ROW_HEIGHT;
                if (hovered) {
                    ShapeRenderer.roundRect(x - 4, rowTop, x + w + 4, rowTop + ROW_HEIGHT, 3,
                            ShapeRenderer.alpha(0x18FFFFFF, alpha));
                }
                boolean current = file.equals(track);
                String name = (i + 1) + ".  " + file.getName();
                drawText(mFont.trimStringToWidth(name, w), x, rowTop + 2,
                        current ? CenterScreen.THEME_COLOR : LABEL_COLOR, alpha);
            }
        }
    }

    private void drawTextButton(String text, float left, float right, float top, int mouseX, int mouseY,
                                float alpha) {
        boolean hovered = mouseX >= left && mouseX < right && mouseY >= top && mouseY < top + 12;
        ShapeRenderer.roundRect(left, top, right, top + 12, 2,
                ShapeRenderer.alpha(hovered ? 0x80A0A0A0 : 0x30FFFFFF, alpha));
        drawText(text, left + 4, top + 2, hovered ? 0xFFFFFFFF : LABEL_COLOR, alpha);
    }

    private void drawBar(float left, float right, float cy, float fraction, int mouseX, int mouseY,
                         boolean dragging, float alpha) {
        fraction = Math.max(0, Math.min(fraction, 1));
        float thumb = left + (right - left) * fraction;
        ShapeRenderer.roundRect(left, cy - 1, right, cy + 1, 1, ShapeRenderer.alpha(0x50FFFFFF, alpha));
        ShapeRenderer.roundRect(left, cy - 1, thumb, cy + 1, 1, ShapeRenderer.alpha(CenterScreen.THEME_COLOR, alpha));
        boolean hovered = dragging || (mouseX >= left - 4 && mouseX < right + 4 && mouseY >= cy - 5 &&
                mouseY < cy + 5);
        ShapeRenderer.circle(thumb, cy, hovered ? 4.5f : 3.5f, ShapeRenderer.alpha(CenterScreen.THEME_COLOR, alpha));
    }

    private void updateSpectrum(long now, long delta) {
        long time = mPlayer.getAmplitudes(mFetched);
        if (time != mLastFetchTime) {
            mLastFetchTime = time;
            for (int i = 0; i < BANDS; i++) {
                mAmplitudes[i] = Math.max(mAmplitudes[i], mFetched[i]);
            }
        }
        for (int i = 0; i < BANDS; i++) {
            // 2.5e-5f * BPM
            mAmplitudes[i] = Math.max(0, mAmplitudes[i] - delta * 2.5e-5f * 180f * (mAmplitudes[i] + 0.03f));
        }
        int bassLen = BANDS / 5;
        float bass = 0;
        for (int i = 0; i < bassLen; i++) {
            bass += mAmplitudes[i];
        }
        bass /= bassLen;
        float multiplier = mLastBassAmplitude > 0 ? bass / mLastBassAmplitude : 0;
        computeParticles(multiplier, delta);
        mLastBassAmplitude = bass;
    }

    private void computeParticles(float multiplier, long deltaMillis) {
        float delta = deltaMillis / 1000f;
        for (Iterator<Particle> it = mParticles.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            float newX = p.x + p.xVel * delta;
            float newY = p.y + p.yVel * delta;
            if (newY < -0.1) {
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
                p.xVel = Math.max(0, Math.abs(p.xVel) - (Math.abs(p.xVel) / vel) * velSq * 0.003f) *
                        Math.signum(p.xVel);
            }
            float y1 = 0;
            if (vel > 0.00001f) {
                y1 = Math.max(0, Math.abs(p.yVel) - (Math.abs(p.yVel) / vel) * velSq * 0.003f) *
                        Math.signum(p.yVel);
            }
            p.yVel = Math.min(y1, p.yVel - 0.5f * delta);
        }
        if ((mLastBassAmplitude >= 0.024f && multiplier >= 1.25f) ||
                (mLastBassAmplitude >= 0.016f && multiplier >= 2.5f) ||
                (mLastBassAmplitude >= 0.008f && multiplier >= 3.75f)) {
            int count = 6;
            if (mLastBassAmplitude >= 0.024f) {
                count = (int) Math.min(multiplier * 3, count);
            } else if (mLastBassAmplitude >= 0.016f) {
                count = (int) Math.min(multiplier * 2, count);
            } else {
                count = (int) Math.min(multiplier, count);
            }
            count = Math.min(count, MAX_PARTICLES - mParticles.size());
            while (count-- > 0) {
                boolean leftSide = RANDOM.nextBoolean();
                float xVel = RANDOM.nextFloat() * 0.2f + 0.1f;
                float vel = Math.min(0.08f * multiplier, 0.3f);
                float yVel = (float) Math.sqrt(Math.max(vel - xVel * xVel, 0));
                mParticles.add(new Particle(leftSide ? 0 : 1, RANDOM.nextFloat() * 0.6f + 0.25f,
                        leftSide ? xVel : -xVel, yVel));
            }
        }
    }

    private void drawParticles(int x, int y, int w, float h, float alpha) {
        float alphaMult = 1.5f + (float) Math.sin(Minecraft.getSystemTime() / 600.0) / 2;
        int color = ((int) (64 * alphaMult) << 24) | (160 << 16) | (155 << 8) | 230;
        for (Particle p : mParticles) {
            ShapeRenderer.circle(x + p.x * w, y + (1 - p.y) * h, 6, ShapeRenderer.alpha(color, alpha));
        }
    }

    private void drawSpectrum(int x, int w, float bottom, float alpha) {
        float gap = 1;
        float bandWidth = (w - gap * (BANDS - 1)) / BANDS;
        float bx = x;
        for (int i = 0; i < BANDS; i++) {
            float h = Math.min(mAmplitudes[i] * 320, SPECTRUM_HEIGHT);
            int color = 0xFF000000 | ((100 + i * 2) << 16) | ((220 - i * 2) << 8) | Math.max(240 - i * 4, 0);
            if (h > 0.5f) {
                ShapeRenderer.rect(bx, bottom - h, bx + bandWidth, bottom, ShapeRenderer.alpha(color, alpha));
            }
            // baseline
            ShapeRenderer.rect(bx, bottom - 0.5f, bx + bandWidth, bottom, ShapeRenderer.alpha(color, alpha * 0.5f));
            bx += bandWidth + gap;
        }
    }

    /**
     * @return true if a drag started
     */
    boolean mouseClicked(int mouseX, int mouseY) {
        if (Math.hypot(mouseX - mPlayX, mouseY - mButtonsY) <= 11) {
            mPlayer.togglePlay();
            return false;
        }
        if (Math.hypot(mouseX - mPrevX, mouseY - mButtonsY) <= 8) {
            mPlayer.skip(-1);
            return false;
        }
        if (Math.hypot(mouseX - mNextX, mouseY - mButtonsY) <= 8) {
            mPlayer.skip(1);
            return false;
        }
        if (mouseX >= mSeekLeft - 4 && mouseX < mSeekRight + 4 && Math.abs(mouseY - mSeekY) <= 5 &&
                mPlayer.getLength() > 0) {
            mDragging = 1;
            mouseDragged(mouseX);
            return true;
        }
        if (mouseX >= mVolumeLeft - 4 && mouseX < mVolumeRight + 4 && Math.abs(mouseY - mVolumeY) <= 5) {
            mDragging = 2;
            mouseDragged(mouseX);
            return true;
        }
        if (mouseY >= mListHeaderY + 1 && mouseY < mListHeaderY + 13) {
            if (mouseX >= mFolderLeft && mouseX < mFolderRight) {
                openMusicFolder();
                return false;
            }
            if (mouseX >= mRefreshLeft && mouseX < mRefreshRight) {
                mPlaylist = mPlayer.refreshPlaylist();
                return false;
            }
        }
        if (mouseY >= mListTop && mouseX >= mLeft - 4 && mouseX < mLeft + mWidth + 4) {
            int index = (int) ((mouseY - mListTop) / ROW_HEIGHT);
            if (index >= 0 && index < mPlaylist.size()) {
                File file = mPlaylist.get(index);
                new Thread(() -> mPlayer.play(file), "ModernUI-Music-Open").start();
            }
        }
        return false;
    }

    void mouseDragged(int mouseX) {
        if (mDragging == 1) {
            mDragFraction = Math.max(0, Math.min((mouseX - mSeekLeft) / (mSeekRight - mSeekLeft), 1));
        } else if (mDragging == 2) {
            mDragFraction = Math.max(0, Math.min((mouseX - mVolumeLeft) / (mVolumeRight - mVolumeLeft), 1));
            mPlayer.setGain(mDragFraction);
        }
    }

    void mouseReleased() {
        if (mDragging == 1) {
            mPlayer.seek(mDragFraction);
        }
        mDragging = 0;
    }

    /**
     * Opens the music folder in the system file manager, call on the main thread.
     */
    public static void openMusicFolder() {
        File folder = MusicPlayer.getMusicFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            return;
        }
        String path = folder.getAbsolutePath();
        try {
            // the same way as vanilla opens the resource packs folder
            switch (Util.getOSType()) {
                case WINDOWS:
                    Runtime.getRuntime().exec(new String[]{"cmd.exe", "/C", "start", "\"Open file\"", path});
                    return;
                case OSX:
                    Runtime.getRuntime().exec(new String[]{"/usr/bin/open", path});
                    return;
                default:
                    break;
            }
        } catch (Exception e) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to open music folder", e);
        }
        Sys.openURL("file://" + path);
    }

    /**
     * For self test: the center of controls, {play, seek, volume} as {x, y} pairs.
     */
    float[] getControlsForTest() {
        return new float[]{mPlayX, mButtonsY, mSeekLeft, mSeekRight, mSeekY, mVolumeLeft, mVolumeRight, mVolumeY,
                mListTop};
    }
}
