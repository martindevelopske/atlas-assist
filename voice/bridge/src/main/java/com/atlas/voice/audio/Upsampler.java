package com.atlas.voice.audio;

/**
 * Doubles the sample rate (8 kHz phone audio to the 16 kHz the model expects) by linear interpolation.
 * Keeps the last sample between chunks so frame boundaries don't click.
 */
public final class Upsampler {

    private short previous;
    private boolean hasPrevious;

    public byte[] process(byte[] pcm8k) {
        short[] in = Pcm.toSamples(pcm8k);
        short[] out = new short[in.length * 2];
        for (int i = 0; i < in.length; i++) {
            short before = hasPrevious ? previous : in[i];
            out[2 * i] = (short) ((before + in[i]) / 2);
            out[2 * i + 1] = in[i];
            previous = in[i];
            hasPrevious = true;
        }
        return Pcm.toBytes(out, out.length);
    }
}
