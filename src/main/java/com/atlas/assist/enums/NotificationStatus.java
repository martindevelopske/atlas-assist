package com.atlas.assist.enums;

public enum NotificationStatus {
    /** Case saved; notification not attempted yet. */
    PENDING,
    SENT,
    /** Last attempt failed; the retry job will try again. */
    FAILED
}
