package com.atlas.voice.audio;

import java.io.ByteArrayOutputStream;

/**
 * Divides the sample rate by a whole factor (24 kHz model audio to 8 kHz phone audio uses 3)
 * by averaging each group of samples, which also acts as a simple low-pass filter.
 * Chunks from the model can split a sample or a group, so leftovers are carried over.
 */
public final class Downsampler {

    private final int factor;
    private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

    public Downsampler(int factor) {
        if (factor < 1) {
            throw new IllegalArgumentException("factor must be >= 1");
        }
        this.factor = factor;
    }

    public byte[] process(byte[] pcm) {
        pending.writeBytes(pcm);
        byte[] buffered = pending.toByteArray();
        int bytesPerGroup = 2 * factor;
        int groups = buffered.length / bytesPerGroup;
        int used = groups * bytesPerGroup;

        short[] in = Pcm.toSamples(java.util.Arrays.copyOf(buffered, used));
        short[] out = new short[groups];
        for (int g = 0; g < groups; g++) {
            int sum = 0;
            for (int k = 0; k < factor; k++) {
                sum += in[g * factor + k];
            }
            out[g] = Pcm.clamp(sum / factor);
        }

        pending.reset();
        pending.write(buffered, used, buffered.length - used);
        return Pcm.toBytes(out, groups);
    }

    /** Drops any carried-over partial samples, e.g. when the caller interrupts the model. */
    public void reset() {
        pending.reset();
    }
}
