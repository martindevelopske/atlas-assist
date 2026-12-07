package com.atlas.assist.client;

import com.atlas.assist.exception.NotificationFailedException;
import com.atlas.assist.model.CaseNotification;

/** Boundary to the SMS/notification provider (mocked in this project). */
public interface NotificationClient {

    /** @throws NotificationFailedException if the notification couldn't be delivered */
    void send(CaseNotification notification);
}
