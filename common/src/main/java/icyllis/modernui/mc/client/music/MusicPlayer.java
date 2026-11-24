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

package icyllis.modernui.mc.client.music;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.BlurHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.util.SoundCategory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Plays local music files (Ogg Vorbis and WAV) from the {@code music} folder of the game directory,
 * with Java Sound, independent of Minecraft's sound system. The volume follows Minecraft's master
 * volume. Spectrum amplitudes are computed with FFT for visualization.
 */
public final class MusicPlayer {

    public static final MusicPlayer INSTANCE = new MusicPlayer();

    public static final int SPECTRUM_BANDS = 60;
    private static final int FFT_SIZE = 1024;
    private static final int CHUNK_FRAMES = 1024;

    private final Object mLock = new Object();

    // ---- state, guarded by mLock ----
    private List<File> mPlaylist = new ArrayList<>();
    @Nullable
    private File mTrack;
    @Nullable
    private AudioDecoder mDecoder;
    @Nullable
    private SourceDataLine mLine;
    private boolean mPlaying;
    // frames of the decoder position when the line frame position was 0
    private long mBaseFrame;
    private long mSeekRequest = -1;
    private String mError;

    private volatile float mGain = 0.8f;
    private Thread mThread;

    // written by audio thread, read by UI thread
    private final float[] mAmplitudes = new float[SPECTRUM_BANDS];
    private volatile long mAmplitudesTime;

    private MusicPlayer() {
    }

    /**
     * @return the music folder, {@code .minecraft/music}
     */
    @Nonnull
    public static File getMusicFolder() {
        return new File(Minecraft.getMinecraft().gameDir, "music");
    }

    /**
     * Scans the music folder.
     */
    @Nonnull
    public List<File> refreshPlaylist() {
        File[] files = getMusicFolder().listFiles();
        List<File> list = new ArrayList<>();
        if (files != null) {
            for (File file : files) {
                String name = file.getName().toLowerCase(Locale.ROOT);
                if (file.isFile() && (name.endsWith(".ogg") || name.endsWith(".wav"))) {
                    list.add(file);
                }
            }
        }
        list.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        synchronized (mLock) {
            mPlaylist = Collections.unmodifiableList(list);
        }
        return list;
    }

    @Nonnull
    public List<File> getPlaylist() {
        synchronized (mLock) {
            return mPlaylist;
        }
    }

    @Nonnull
    private static AudioDecoder openDecoder(@Nonnull File file) throws IOException {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".ogg")) {
            return new OggDecoder(file);
        }
        return new WavDecoder(file);
    }

    /**
     * Plays a file from the start.
     */
    public void play(@Nonnull File file) {
        AudioDecoder decoder;
        SourceDataLine line;
        try {
            decoder = openDecoder(file);
            int channels = Math.min(decoder.getChannels(), 2);
            AudioFormat format = new AudioFormat(decoder.getSampleRate(), 16, channels, true, false);
            line = AudioSystem.getSourceDataLine(format);
            // ~100 ms buffer, keeps the spectrum in sync with what you hear
            line.open(format, Math.max(decoder.getSampleRate() / 10, CHUNK_FRAMES) * channels * 2);
        } catch (Exception e) {
            ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to open music {}", file, e);
            synchronized (mLock) {
                mError = file.getName() + ": " + e.getMessage();
            }
            return;
        }
        synchronized (mLock) {
            closeLocked();
            mTrack = file;
            mDecoder = decoder;
            mLine = line;
            mBaseFrame = 0;
            mSeekRequest = -1;
            mError = null;
            mPlaying = true;
            line.start();
            ensureThread();
            mLock.notifyAll();
        }
        ModernUI.LOGGER.info(ModernUI.MARKER, "Playing music {}", file.getName());
    }

    private void ensureThread() {
        if (mThread == null || !mThread.isAlive()) {
            mThread = new Thread(this::run, "ModernUI-Music");
            mThread.setDaemon(true);
            mThread.start();
        }
    }

    private void closeLocked() {
        if (mLine != null) {
            mLine.stop();
            mLine.flush();
            mLine.close();
            mLine = null;
        }
        if (mDecoder != null) {
            try {
                mDecoder.close();
            } catch (IOException ignored) {
            }
            mDecoder = null;
        }
        mPlaying = false;
    }

    public void stop() {
        synchronized (mLock) {
            closeLocked();
            mTrack = null;
        }
    }

    public void pause() {
        synchronized (mLock) {
            if (mLine != null && mPlaying) {
                mPlaying = false;
                mLine.stop();
            }
        }
    }

    public void resume() {
        synchronized (mLock) {
            if (mLine != null && !mPlaying) {
                mPlaying = true;
                mLine.start();
                mLock.notifyAll();
            }
        }
    }

    public void togglePlay() {
        synchronized (mLock) {
            if (mLine == null) {
                List<File> list = mPlaylist;
                File next = mTrack != null ? mTrack : (list.isEmpty() ? null : list.get(0));
                if (next != null) {
                    // can't call play() while holding the lock, it opens the line
                    new Thread(() -> play(next), "ModernUI-Music-Open").start();
                }
                return;
            }
        }
        if (isPlaying()) {
            pause();
        } else {
            resume();
        }
    }

    /**
     * Plays the next or previous track in the playlist, wrapping around.
     */
    public void skip(int direction) {
        File next;
        synchronized (mLock) {
            List<File> list = mPlaylist;
            if (list.isEmpty()) {
                return;
            }
            int index = mTrack != null ? list.indexOf(mTrack) : -1;
            index = Math.floorMod(index + direction, list.size());
            next = list.get(index);
        }
        play(next);
    }

    /**
     * Seeks to a fraction of the track length.
     */
    public void seek(float fraction) {
        synchronized (mLock) {
            if (mDecoder != null && mDecoder.getLengthFrames() > 0) {
                mSeekRequest = (long) (Math.max(0, Math.min(fraction, 1)) * mDecoder.getLengthFrames());
                mLock.notifyAll();
            }
        }
    }

    public boolean isPlaying() {
        synchronized (mLock) {
            return mLine != null && mPlaying;
        }
    }

    @Nullable
    public File getTrack() {
        synchronized (mLock) {
            return mTrack;
        }
    }

    @Nullable
    public String getError() {
        synchronized (mLock) {
            return mError;
        }
    }

    /**
     * @return the playback time in seconds
     */
    public float getTime() {
        synchronized (mLock) {
            if (mDecoder == null || mLine == null) {
                return 0;
            }
            long frame = mSeekRequest >= 0 ? mSeekRequest : mBaseFrame + mLine.getLongFramePosition();
            return frame / (float) mDecoder.getSampleRate();
        }
    }

    /**
     * @return the track length in seconds
     */
    public float getLength() {
        synchronized (mLock) {
            if (mDecoder == null || mDecoder.getLengthFrames() <= 0) {
                return 0;
            }
            return mDecoder.getLengthFrames() / (float) mDecoder.getSampleRate();
        }
    }

    public void setGain(float gain) {
        mGain = Math.max(0, Math.min(gain, 1));
    }

    public float getGain() {
        return mGain;
    }

    /**
     * Copies the latest spectrum amplitudes, in [0, 1].
     *
     * @return the time when amplitudes were updated
     */
    public long getAmplitudes(float[] dst) {
        synchronized (mAmplitudes) {
            System.arraycopy(mAmplitudes, 0, dst, 0, Math.min(dst.length, SPECTRUM_BANDS));
        }
        return mAmplitudesTime;
    }

    // ---- audio thread ----

    private void run() {
        float[] buffer = new float[CHUNK_FRAMES * 8];
        byte[] bytes = new byte[CHUNK_FRAMES * 4];
        float[] fftInput = new float[FFT_SIZE];
        int fftFill = 0;
        FFT fft = null;
        while (true) {
            AudioDecoder decoder;
            SourceDataLine line;
            int frames;
            synchronized (mLock) {
                while (mLine == null || !mPlaying) {
                    if (mSeekRequest >= 0 && mDecoder != null && mLine != null) {
                        break;
                    }
                    try {
                        mLock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                decoder = mDecoder;
                line = mLine;
                if (decoder == null || line == null) {
                    continue;
                }
                try {
                    if (mSeekRequest >= 0) {
                        long target = mSeekRequest;
                        line.flush();
                        decoder.seek(target);
                        mBaseFrame = target - line.getLongFramePosition();
                        mSeekRequest = -1;
                        fftFill = 0;
                    }
                    frames = decoder.read(buffer, CHUNK_FRAMES);
                } catch (IOException e) {
                    ModernUI.LOGGER.error(ModernUI.MARKER, "Failed to decode music", e);
                    mError = e.getMessage();
                    closeLocked();
                    continue;
                }
                if (frames < 0) {
                    // end of track, play the next one
                    line.drain();
                    closeLocked();
                    List<File> list = mPlaylist;
                    File current = mTrack;
                    if (!list.isEmpty()) {
                        int index = current != null ? list.indexOf(current) : -1;
                        File next = list.get(Math.floorMod(index + 1, list.size()));
                        new Thread(() -> play(next), "ModernUI-Music-Open").start();
                    }
                    continue;
                }
            }
            final int srcChannels = decoder.getChannels();
            final int dstChannels = Math.min(srcChannels, 2);
            if (fft == null || fft.getSampleRate() != decoder.getSampleRate()) {
                fft = new FFT(FFT_SIZE, decoder.getSampleRate());
                fft.setLogAverages(250, 14);
            }
            // volume: our gain, Minecraft master volume and the inactive window multiplier
            Minecraft mc = Minecraft.getMinecraft();
            float volume = mGain * mc.gameSettings.getSoundLevel(SoundCategory.MASTER) *
                    BlurHandler.INSTANCE.getVolumeMultiplier();
            volume = volume * volume; // perceptual
            int b = 0;
            for (int i = 0; i < frames; i++) {
                float mono = 0;
                for (int c = 0; c < dstChannels; c++) {
                    float v = buffer[i * srcChannels + c];
                    mono += v;
                    int s = Math.round(v * volume * 32767);
                    bytes[b++] = (byte) s;
                    bytes[b++] = (byte) (s >> 8);
                }
                fftInput[fftFill++] = mono / dstChannels;
                if (fftFill == FFT_SIZE) {
                    fftFill = 0;
                    fft.forward(fftInput);
                    updateAmplitudes(fft);
                }
            }
            // blocks until the line has space, outside the lock
            try {
                line.write(bytes, 0, b);
            } catch (RuntimeException ignored) {
                // closed by another track
            }
        }
    }

    private void updateAmplitudes(FFT fft) {
        final int len = Math.min(fft.getAverageSize() - 5, SPECTRUM_BANDS);
        synchronized (mAmplitudes) {
            Arrays.fill(mAmplitudes, 0);
            for (int i = 0; i < len; i++) {
                mAmplitudes[i] = fft.getAverage(i + 5) / fft.getBandSize();
            }
        }
        mAmplitudesTime = Minecraft.getSystemTime();
    }
}
