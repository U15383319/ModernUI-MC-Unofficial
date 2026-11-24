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

import com.jcraft.jogg.Packet;
import com.jcraft.jogg.Page;
import com.jcraft.jogg.StreamState;
import com.jcraft.jogg.SyncState;
import com.jcraft.jorbis.Block;
import com.jcraft.jorbis.Comment;
import com.jcraft.jorbis.DspState;
import com.jcraft.jorbis.Info;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import javax.annotation.Nonnull;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Ogg Vorbis decoder based on JOrbis (bundled with Minecraft). Seeking uses an index of
 * Ogg pages: decoding restarts at the page before the target and skips to the exact frame.
 */
public final class OggDecoder implements AudioDecoder {

    private static final int CHUNK = 8192;

    private final RandomAccessFile mFile;

    private final SyncState mSync = new SyncState();
    private final StreamState mStream = new StreamState();
    private final Page mPage = new Page();
    private final Packet mPacket = new Packet();
    private final Info mInfo = new Info();
    private final Comment mComment = new Comment();
    private DspState mDsp;
    private Block mBlock;

    private final int mSerial;

    // page index for seeking, (file offset, granule position) of audio pages
    private final LongArrayList mPageOffsets = new LongArrayList();
    private final LongArrayList mPageGranules = new LongArrayList();
    private final long mLengthFrames;

    private final float[][][] mPcmOut = new float[1][][];
    private final int[] mPcmIndex;

    // decoded frames not consumed yet
    private float[][] mPending;
    private int mPendingOffset;
    private int mPendingFrames;

    // frames to skip after seeking
    private long mSkipFrames;
    // the seek target, until the position is anchored by a packet granule position, then -1
    private long mSeekTarget = -1;
    // the granule position of the last packet given to the synthesizer, or -1
    private long mAnchorGranule = -1;
    private boolean mEndOfStream;

    public OggDecoder(@Nonnull File file) throws IOException {
        mFile = new RandomAccessFile(file, "r");
        try {
            mSync.init();
            // the first page
            if (!nextPage()) {
                throw new IOException("Not an Ogg file");
            }
            mSerial = mPage.serialno();
            mStream.init(mSerial);
            mInfo.init();
            mComment.init();
            mStream.pagein(mPage);
            if (mStream.packetout(mPacket) != 1 || mInfo.synthesis_headerin(mComment, mPacket) < 0) {
                throw new IOException("Not an Ogg Vorbis file");
            }
            // the comment and codebook headers
            int headers = 0;
            while (headers < 2) {
                int result = mStream.packetout(mPacket);
                if (result == 1) {
                    if (mInfo.synthesis_headerin(mComment, mPacket) < 0) {
                        throw new IOException("Corrupt Vorbis header");
                    }
                    headers++;
                } else if (result == 0) {
                    if (!nextPage()) {
                        throw new IOException("Unexpected end of Vorbis headers");
                    }
                    mStream.pagein(mPage);
                }
            }
            mPcmIndex = new int[mInfo.channels];
            initDsp();
            mLengthFrames = buildPageIndex(file.length());
        } catch (IOException | RuntimeException e) {
            mFile.close();
            throw e;
        }
    }

    private void initDsp() {
        mDsp = new DspState();
        mDsp.synthesis_init(mInfo);
        mBlock = new Block(mDsp);
    }

    /**
     * Reads the next page of our stream from the file.
     *
     * @return false at the end of file
     */
    private boolean nextPage() throws IOException {
        while (true) {
            int result = mSync.pageout(mPage);
            if (result == 1) {
                return true;
            }
            int index = mSync.buffer(CHUNK);
            int bytes = mFile.read(mSync.data, index, CHUNK);
            if (bytes <= 0) {
                return false;
            }
            mSync.wrote(bytes);
        }
    }

    /**
     * Scans the page headers of the whole file.
     *
     * @return the total frames
     */
    private long buildPageIndex(long fileLength) throws IOException {
        final long resume = mFile.getFilePointer();
        byte[] header = new byte[27];
        byte[] segments = new byte[255];
        long offset = 0;
        long lastGranule = 0;
        while (offset + 27 <= fileLength) {
            mFile.seek(offset);
            mFile.readFully(header);
            if (header[0] != 'O' || header[1] != 'g' || header[2] != 'g' || header[3] != 'S') {
                break;
            }
            long granule = 0;
            for (int i = 7; i >= 0; i--) {
                granule = (granule << 8) | (header[6 + i] & 0xFF);
            }
            int count = header[26] & 0xFF;
            mFile.readFully(segments, 0, count);
            int bodySize = 0;
            for (int i = 0; i < count; i++) {
                bodySize += segments[i] & 0xFF;
            }
            if (granule > 0) {
                mPageOffsets.add(offset);
                mPageGranules.add(granule);
                lastGranule = granule;
            }
            offset += 27 + count + bodySize;
        }
        mFile.seek(resume);
        return lastGranule;
    }

    @Override
    public int getSampleRate() {
        return mInfo.rate;
    }

    @Override
    public int getChannels() {
        return mInfo.channels;
    }

    @Override
    public long getLengthFrames() {
        return mLengthFrames;
    }

    /**
     * Decodes more frames into the pending buffer.
     *
     * @return false at the end of stream
     */
    private boolean decodeMore() throws IOException {
        while (true) {
            int samples = mDsp.synthesis_pcmout(mPcmOut, mPcmIndex);
            if (samples > 0) {
                int channels = mInfo.channels;
                if (mPending == null || mPending[0].length < samples) {
                    mPending = new float[channels][Math.max(samples, 4096)];
                }
                float[][] pcm = mPcmOut[0];
                for (int c = 0; c < channels; c++) {
                    System.arraycopy(pcm[c], mPcmIndex[c], mPending[c], 0, samples);
                }
                mPendingOffset = 0;
                mPendingFrames = samples;
                mDsp.synthesis_read(samples);
                if (mAnchorGranule >= 0) {
                    // these samples end at the anchor, so the exact position is known
                    resolveSeek(mAnchorGranule - samples);
                }
                return true;
            }
            if (mAnchorGranule >= 0) {
                // the anchor packet produced no samples, the next sample starts at the anchor
                resolveSeek(mAnchorGranule);
            }
            int result = mStream.packetout(mPacket);
            if (result == 1) {
                if (mBlock.synthesis(mPacket) == 0) {
                    mDsp.synthesis_blockin(mBlock);
                }
                if (mSeekTarget >= 0 && mPacket.granulepos >= 0) {
                    mAnchorGranule = mPacket.granulepos;
                }
                continue;
            }
            if (result == -1) {
                // a hole in data, continue
                continue;
            }
            if (mEndOfStream || !nextPage()) {
                return false;
            }
            if (mPage.serialno() == mSerial) {
                mStream.pagein(mPage);
                if (mPage.eos() != 0) {
                    mEndOfStream = true;
                }
            }
        }
    }

    /**
     * @param position the absolute frame position of the first pending frame
     */
    private void resolveSeek(long position) {
        if (mSeekTarget >= 0) {
            mSkipFrames = Math.max(0, mSeekTarget - position);
            mSeekTarget = -1;
        }
        mAnchorGranule = -1;
    }

    @Override
    public int read(float[] buffer, int maxFrames) throws IOException {
        final int channels = mInfo.channels;
        int frames = 0;
        while (frames < maxFrames) {
            if (mPendingFrames == 0) {
                if (!decodeMore()) {
                    break;
                }
                continue;
            }
            if (mSeekTarget >= 0) {
                // the position is unknown yet, drop until anchored
                mPendingFrames = 0;
                continue;
            }
            if (mSkipFrames > 0) {
                int skip = (int) Math.min(mSkipFrames, mPendingFrames);
                mPendingOffset += skip;
                mPendingFrames -= skip;
                mSkipFrames -= skip;
                continue;
            }
            int n = Math.min(maxFrames - frames, mPendingFrames);
            for (int i = 0; i < n; i++) {
                int dst = (frames + i) * channels;
                for (int c = 0; c < channels; c++) {
                    float v = mPending[c][mPendingOffset + i];
                    buffer[dst + c] = v > 1 ? 1 : (v < -1 ? -1 : v);
                }
            }
            mPendingOffset += n;
            mPendingFrames -= n;
            frames += n;
        }
        return frames == 0 ? -1 : frames;
    }

    @Override
    public void seek(long frame) throws IOException {
        frame = Math.max(0, Math.min(frame, mLengthFrames));
        // find the last page that ends at or before the target
        int page = -1;
        for (int i = 0; i < mPageGranules.size(); i++) {
            if (mPageGranules.getLong(i) > frame) {
                break;
            }
            page = i;
        }
        mPending = null;
        mPendingFrames = 0;
        mPendingOffset = 0;
        mEndOfStream = false;
        mAnchorGranule = -1;
        mSync.reset();
        mStream.reset();
        initDsp();
        if (page < 0) {
            // within the first audio page, decode from the start like a new stream, exact
            mFile.seek(mPageOffsets.isEmpty() ? 0 : mPageOffsets.getLong(0));
            mSeekTarget = -1;
            mSkipFrames = frame;
        } else {
            // decode from that page, the first packet after restarting produces no output, so the position
            // is unknown until a packet with granule position (the last packet of the page) is decoded,
            // which is still before the target
            mFile.seek(mPageOffsets.getLong(page));
            mSeekTarget = frame;
            mSkipFrames = 0;
        }
    }

    @Override
    public void close() throws IOException {
        mFile.close();
    }
}
