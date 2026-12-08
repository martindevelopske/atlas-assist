package com.atlas.voice.audio;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AudioConversionTest {

    private static byte[] pcm(int... samples) {
        short[] values = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            values[i] = (short) samples[i];
        }
        return Pcm.toBytes(values, values.length);
    }

    private static short[] samples(byte[] pcm) {
        return Pcm.toSamples(pcm);
    }

    @Test
    void pcmIsLittleEndian() {
        assertThat(pcm(0x0102, -2)).containsExactly(0x02, 0x01, 0xFE, 0xFF);
        assertThat(samples(pcm(1234, -1234))).containsExactly((short) 1234, (short) -1234);
    }

    @Test
    void upsamplerDoublesSamplesByInterpolation() {
        Upsampler upsampler = new Upsampler();

        assertThat(samples(upsampler.process(pcm(100, 200)))).containsExactly((short) 100, (short) 100, (short) 150, (short) 200);
        // continues smoothly from the previous chunk
        assertThat(samples(upsampler.process(pcm(400)))).containsExactly((short) 300, (short) 400);
    }

    @Test
    void downsamplerAveragesGroupsAndCarriesLeftovers() {
        Downsampler downsampler = new Downsampler(3);

        assertThat(samples(downsampler.process(pcm(3, 6, 9, 30, 60)))).containsExactly((short) 6);
        // the two leftover samples join the next chunk
        assertThat(samples(downsampler.process(pcm(90)))).containsExactly((short) 60);
    }

    @Test
    void downsamplerHandlesChunksThatSplitASample() {
        Downsampler downsampler = new Downsampler(3);
        byte[] all = pcm(3, 3, 3);

        assertThat(downsampler.process(new byte[]{all[0], all[1], all[2]})).isEmpty();
        assertThat(samples(downsampler.process(new byte[]{all[3], all[4], all[5]}))).containsExactly((short) 3);
    }

    @Test
    void outboundAudioHandsOutFullFramesThenPadsTheTail() {
        OutboundAudio audio = new OutboundAudio();
        audio.add(new byte[OutboundAudio.FRAME_BYTES + 100]);

        assertThat(audio.nextFrame()).hasSize(OutboundAudio.FRAME_BYTES);
        assertThat(audio.nextFrame()).isNull();
        assertThat(audio.flushFrame()).hasSize(OutboundAudio.FRAME_BYTES);
        assertThat(audio.isEmpty()).isTrue();
    }

    @Test
    void clearingOutboundAudioDropsQueuedSpeech() {
        OutboundAudio audio = new OutboundAudio();
        audio.add(new byte[OutboundAudio.FRAME_BYTES * 10]);

        audio.clear();

        assertThat(audio.isEmpty()).isTrue();
        assertThat(audio.nextFrame()).isNull();
    }
}
