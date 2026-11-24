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

import javax.annotation.Nonnull;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;

/**
 * WAV (and other formats supported by Java Sound) decoder, converted to 16-bit PCM.
 */
public final class WavDecoder implements AudioDecoder {

    private final File mFile;
    private AudioInputStream mStream;
    private final AudioFormat mFormat;
    private final long mLengthFrames;
    private byte[] mBytes = new byte[0];

    public WavDecoder(@Nonnull File file) throws IOException {
        mFile = file;
        mStream = open();
        mFormat = mStream.getFormat();
        mLengthFrames = mStream.getFrameLength();
    }

    @Nonnull
    private AudioInputStream open() throws IOException {
        try {
            AudioInputStream source = AudioSystem.getAudioInputStream(mFile);
            AudioFormat src = source.getFormat();
            AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, src.getSampleRate(), 16,
                    src.getChannels(), src.getChannels() * 2, src.getSampleRate(), false);
            return AudioSystem.getAudioInputStream(target, source);
        } catch (UnsupportedAudioFileException | IllegalArgumentException e) {
            throw new IOException("Unsupported audio file " + mFile.getName(), e);
        }
    }

    @Override
    public int getSampleRate() {
        return Math.round(mFormat.getSampleRate());
    }

    @Override
    public int getChannels() {
        return mFormat.getChannels();
    }

    @Override
    public long getLengthFrames() {
        return mLengthFrames;
    }

    @Override
    public int read(float[] buffer, int maxFrames) throws IOException {
        final int channels = mFormat.getChannels();
        final int frameBytes = channels * 2;
        int need = maxFrames * frameBytes;
        if (mBytes.length < need) {
            mBytes = new byte[need];
        }
        int total = 0;
        while (total < need) {
            int n = mStream.read(mBytes, total, need - total);
            if (n <= 0) {
                break;
            }
            total += n;
        }
        int frames = total / frameBytes;
        if (frames == 0) {
            return -1;
        }
        for (int i = 0, n = frames * channels; i < n; i++) {
            int sample = (short) ((mBytes[i * 2] & 0xFF) | (mBytes[i * 2 + 1] << 8));
            buffer[i] = sample / 32768f;
        }
        return frames;
    }

    @Override
    public void seek(long frame) throws IOException {
        mStream.close();
        mStream = open();
        long bytes = Math.max(0, frame) * mFormat.getChannels() * 2;
        while (bytes > 0) {
            long skipped = mStream.skip(bytes);
            if (skipped <= 0) {
                break;
            }
            bytes -= skipped;
        }
    }

    @Override
    public void close() throws IOException {
        mStream.close();
    }
}
