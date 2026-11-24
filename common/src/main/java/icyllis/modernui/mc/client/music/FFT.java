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

/**
 * Radix-2 fast Fourier transform with logarithmically spaced averages, for spectrum analysis.
 * The averaging follows Minim's FFT, like the original Modern UI.
 */
public final class FFT {

    private final int mTimeSize;
    private final int mSampleRate;
    private final float mBandWidth;

    private final float[] mReal;
    private final float[] mImag;
    private final float[] mSpectrum;
    private final int[] mReverse;
    private final float[] mSinTable;
    private final float[] mCosTable;

    private float[] mAverages = new float[0];
    private int mOctaves;
    private int mAvgPerOctave;

    public FFT(int timeSize, int sampleRate) {
        if ((timeSize & (timeSize - 1)) != 0) {
            throw new IllegalArgumentException("timeSize must be a power of two");
        }
        mTimeSize = timeSize;
        mSampleRate = sampleRate;
        mBandWidth = (2f / timeSize) * (sampleRate / 2f);
        mReal = new float[timeSize];
        mImag = new float[timeSize];
        mSpectrum = new float[timeSize / 2 + 1];
        mReverse = new int[timeSize];
        mReverse[0] = 0;
        for (int limit = 1, bit = timeSize / 2; limit < timeSize; limit <<= 1, bit >>= 1) {
            for (int i = 0; i < limit; i++) {
                mReverse[i + limit] = mReverse[i] + bit;
            }
        }
        mSinTable = new float[timeSize];
        mCosTable = new float[timeSize];
        for (int i = 0; i < timeSize; i++) {
            mSinTable[i] = (float) Math.sin(-Math.PI / i);
            mCosTable[i] = (float) Math.cos(-Math.PI / i);
        }
    }

    public int getTimeSize() {
        return mTimeSize;
    }

    public int getSampleRate() {
        return mSampleRate;
    }

    /**
     * @return the number of frequency bands
     */
    public int getBandSize() {
        return mSpectrum.length;
    }

    /**
     * Sets the averages to logarithmically spaced bands.
     *
     * @param minBandwidth   the minimum bandwidth of an octave, in Hz
     * @param bandsPerOctave the number of bands per octave
     */
    public void setLogAverages(int minBandwidth, int bandsPerOctave) {
        float nyquist = mSampleRate / 2f;
        mOctaves = 1;
        while ((nyquist /= 2) > minBandwidth) {
            mOctaves++;
        }
        mAvgPerOctave = bandsPerOctave;
        mAverages = new float[mOctaves * bandsPerOctave];
    }

    public int getAverageSize() {
        return mAverages.length;
    }

    public float getAverage(int i) {
        return mAverages[i];
    }

    /**
     * Performs a forward transform on the samples, and computes the averages.
     */
    public void forward(float[] samples) {
        for (int i = 0; i < mTimeSize; i++) {
            mReal[i] = samples[mReverse[i]];
            mImag[i] = 0;
        }
        for (int halfSize = 1; halfSize < mTimeSize; halfSize *= 2) {
            float phaseShiftStepR = mCosTable[halfSize];
            float phaseShiftStepI = mSinTable[halfSize];
            float currentPhaseShiftR = 1.0f;
            float currentPhaseShiftI = 0.0f;
            for (int fftStep = 0; fftStep < halfSize; fftStep++) {
                for (int i = fftStep; i < mTimeSize; i += 2 * halfSize) {
                    int off = i + halfSize;
                    float tr = (currentPhaseShiftR * mReal[off]) - (currentPhaseShiftI * mImag[off]);
                    float ti = (currentPhaseShiftR * mImag[off]) + (currentPhaseShiftI * mReal[off]);
                    mReal[off] = mReal[i] - tr;
                    mImag[off] = mImag[i] - ti;
                    mReal[i] += tr;
                    mImag[i] += ti;
                }
                float tmpR = currentPhaseShiftR;
                currentPhaseShiftR = (tmpR * phaseShiftStepR) - (currentPhaseShiftI * phaseShiftStepI);
                currentPhaseShiftI = (tmpR * phaseShiftStepI) + (currentPhaseShiftI * phaseShiftStepR);
            }
        }
        for (int i = 0; i < mSpectrum.length; i++) {
            mSpectrum[i] = (float) Math.sqrt(mReal[i] * mReal[i] + mImag[i] * mImag[i]);
        }
        computeAverages();
    }

    private int freqToIndex(float freq) {
        if (freq < mBandWidth / 2) {
            return 0;
        }
        if (freq > mSampleRate / 2f - mBandWidth / 2) {
            return mSpectrum.length - 1;
        }
        float fraction = freq / mSampleRate;
        return Math.round(mTimeSize * fraction);
    }

    private float calcAvg(float lowFreq, float hiFreq) {
        int lowBound = freqToIndex(lowFreq);
        int hiBound = freqToIndex(hiFreq);
        float avg = 0;
        for (int i = lowBound; i <= hiBound; i++) {
            avg += mSpectrum[i];
        }
        return avg / (hiBound - lowBound + 1);
    }

    private void computeAverages() {
        for (int i = 0; i < mOctaves; i++) {
            float lowFreq = i == 0 ? 0 : (mSampleRate / 2f) / (float) Math.pow(2, mOctaves - i);
            float hiFreq = (mSampleRate / 2f) / (float) Math.pow(2, mOctaves - i - 1);
            float freqStep = (hiFreq - lowFreq) / mAvgPerOctave;
            float f = lowFreq;
            for (int j = 0; j < mAvgPerOctave; j++) {
                mAverages[j + i * mAvgPerOctave] = calcAvg(f, f + freqStep);
                f += freqStep;
            }
        }
    }
}
