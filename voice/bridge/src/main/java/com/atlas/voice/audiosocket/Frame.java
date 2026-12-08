package com.atlas.voice.audiosocket;

import java.nio.ByteBuffer;
import java.util.UUID;

/** One AudioSocket frame: a type, and a payload of up to 65535 bytes. */
public record Frame(FrameType type, byte[] payload) {

    private static final byte[] EMPTY = new byte[0];

    public Frame {
        if (payload == null) {
            payload = EMPTY;
        }
        if (payload.length > 0xFFFF) {
            throw new IllegalArgumentException("AudioSocket payload too large: " + payload.length);
        }
    }

    public static Frame audio(byte[] pcm) {
        return new Frame(FrameType.AUDIO, pcm);
    }

    public static Frame hangup() {
        return new Frame(FrameType.HANGUP, EMPTY);
    }

    public static Frame uuid(UUID id) {
        ByteBuffer buffer = ByteBuffer.allocate(16);
        buffer.putLong(id.getMostSignificantBits());
        buffer.putLong(id.getLeastSignificantBits());
        return new Frame(FrameType.UUID, buffer.array());
    }

    /** Reads the call id from a UUID frame (16 raw bytes, big-endian). */
    public UUID asUuid() {
        if (type != FrameType.UUID || payload.length != 16) {
            throw new IllegalStateException("Not a UUID frame");
        }
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        return new UUID(buffer.getLong(), buffer.getLong());
    }
}
