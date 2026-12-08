package com.atlas.voice.audiosocket;

/** AudioSocket frame kinds (see Asterisk's res_audiosocket). */
public enum FrameType {
    HANGUP(0x00),
    UUID(0x01),
    DTMF(0x03),
    AUDIO(0x10),
    ERROR(0xFF);

    private final int code;

    FrameType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static FrameType fromCode(int code) {
        for (FrameType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown AudioSocket frame type 0x" + Integer.toHexString(code));
    }
}
