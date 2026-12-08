package com.atlas.voice.audiosocket;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Reads and writes AudioSocket frames: 1 byte type, 2 bytes big-endian payload length, then the payload.
 * Audio payloads are 16-bit signed little-endian PCM, mono, 8 kHz.
 */
public final class AudioSocketCodec {

    private AudioSocketCodec() {
    }

    /** Returns the next frame, or null when the peer closed the connection cleanly. */
    public static Frame read(InputStream in) throws IOException {
        DataInputStream data = in instanceof DataInputStream d ? d : new DataInputStream(in);
        int type = data.read();
        if (type < 0) {
            return null;
        }
        int length;
        byte[] payload;
        try {
            length = data.readUnsignedShort();
            payload = new byte[length];
            data.readFully(payload);
        } catch (EOFException e) {
            throw new IOException("AudioSocket connection closed mid-frame", e);
        }
        return new Frame(FrameType.fromCode(type), payload);
    }

    /**
     * Writes the whole frame in a single call. Asterisk reads the payload with one read(), so a header and
     * payload sent as separate TCP segments can make it drop the call.
     */
    public static void write(OutputStream out, Frame frame) throws IOException {
        byte[] payload = frame.payload();
        byte[] bytes = new byte[3 + payload.length];
        bytes[0] = (byte) frame.type().code();
        bytes[1] = (byte) (payload.length >>> 8);
        bytes[2] = (byte) payload.length;
        System.arraycopy(payload, 0, bytes, 3, payload.length);
        out.write(bytes);
        out.flush();
    }
}
