package com.atlas.voice.audiosocket;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AudioSocketCodecTest {

    @Test
    void writesTypeLengthAndPayload() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AudioSocketCodec.write(out, Frame.audio(new byte[]{1, 2, 3}));

        assertThat(out.toByteArray()).containsExactly(0x10, 0x00, 0x03, 1, 2, 3);
    }

    @Test
    void writesEachFrameInASingleWrite() throws IOException {
        java.util.List<Integer> writeSizes = new java.util.ArrayList<>();
        java.io.OutputStream out = new java.io.OutputStream() {
            @Override
            public void write(int b) {
                writeSizes.add(1);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                writeSizes.add(len);
            }
        };

        AudioSocketCodec.write(out, Frame.audio(new byte[320]));

        assertThat(writeSizes).containsExactly(323);
    }

    @Test
    void roundTripsUuidAndAudioFrames() throws IOException {
        UUID id = UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AudioSocketCodec.write(out, Frame.uuid(id));
        AudioSocketCodec.write(out, Frame.audio(new byte[320]));
        AudioSocketCodec.write(out, Frame.hangup());

        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());
        assertThat(AudioSocketCodec.read(in).asUuid()).isEqualTo(id);
        Frame audio = AudioSocketCodec.read(in);
        assertThat(audio.type()).isEqualTo(FrameType.AUDIO);
        assertThat(audio.payload()).hasSize(320);
        assertThat(AudioSocketCodec.read(in).type()).isEqualTo(FrameType.HANGUP);
        assertThat(AudioSocketCodec.read(in)).isNull();
    }

    @Test
    void rejectsTruncatedFrame() {
        ByteArrayInputStream in = new ByteArrayInputStream(new byte[]{0x10, 0x00, 0x05, 1, 2});

        assertThatThrownBy(() -> AudioSocketCodec.read(in)).isInstanceOf(IOException.class);
    }

    @Test
    void rejectsUnknownFrameType() {
        ByteArrayInputStream in = new ByteArrayInputStream(new byte[]{0x42, 0x00, 0x00});

        assertThatThrownBy(() -> AudioSocketCodec.read(in)).isInstanceOf(IllegalArgumentException.class);
    }
}
