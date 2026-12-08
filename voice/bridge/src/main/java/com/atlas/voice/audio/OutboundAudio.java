package com.atlas.voice.audio;

import java.io.ByteArrayOutputStream;

/**
 * Buffer of audio waiting to be played to the caller. The model sends speech faster than real time,
 * so a pacer takes one 20 ms frame at a time from here. Clearing it is how barge-in works.
 */
public final class OutboundAudio {

    /** 20 ms of 8 kHz 16-bit mono. */
    public static final int FRAME_BYTES = 320;

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private int readOffset;

    public synchronized void add(byte[] pcm) {
        buffer.writeBytes(pcm);
    }

    /** Next full frame, or null when less than a frame is buffered. */
    public synchronized byte[] nextFrame() {
        if (buffer.size() - readOffset < FRAME_BYTES) {
            return null;
        }
        byte[] all = buffer.toByteArray();
        byte[] frame = java.util.Arrays.copyOfRange(all, readOffset, readOffset + FRAME_BYTES);
        readOffset += FRAME_BYTES;
        if (readOffset > 64 * 1024) {
            compact(all);
        }
        return frame;
    }

    /** Pads any final partial frame with silence so the end of a sentence isn't cut off. */
    public synchronized byte[] flushFrame() {
        int remaining = buffer.size() - readOffset;
        if (remaining <= 0) {
            return null;
        }
        byte[] frame = new byte[FRAME_BYTES];
        byte[] all = buffer.toByteArray();
        System.arraycopy(all, readOffset, frame, 0, Math.min(remaining, FRAME_BYTES));
        readOffset += Math.min(remaining, FRAME_BYTES);
        return frame;
    }

    public synchronized boolean isEmpty() {
        return buffer.size() - readOffset <= 0;
    }

    public synchronized void clear() {
        buffer.reset();
        readOffset = 0;
    }

    private void compact(byte[] all) {
        buffer.reset();
        buffer.write(all, readOffset, all.length - readOffset);
        readOffset = 0;
    }
}
