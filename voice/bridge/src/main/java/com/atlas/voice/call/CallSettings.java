package com.atlas.voice.call;

import java.time.Duration;

/** Limits applied to every call. */
public record CallSettings(Duration maxCallDuration, int maxInvalidAttempts, Duration hangupGrace) {
}
