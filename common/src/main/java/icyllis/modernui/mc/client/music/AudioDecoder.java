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

import java.io.Closeable;
import java.io.IOException;

/**
 * Decodes an audio file to PCM frames of 32-bit float samples in [-1, 1], interleaved.
 */
public interface AudioDecoder extends Closeable {

    int getSampleRate();

    int getChannels();

    /**
     * @return total frames, or -1 if unknown
     */
    long getLengthFrames();

    /**
     * Reads frames.
     *
     * @return the number of frames read, or -1 at the end of stream
     */
    int read(float[] buffer, int maxFrames) throws IOException;

    /**
     * Seeks to the given frame, the next {@link #read} starts from there.
     */
    void seek(long frame) throws IOException;

    @Override
    void close() throws IOException;
}
