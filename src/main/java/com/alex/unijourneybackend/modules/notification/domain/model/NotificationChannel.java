package com.alex.unijourneybackend.modules.notification.domain.model;

import java.util.EnumSet;
import java.util.Set;

public enum NotificationChannel {
    EMAIL,
    WEB_SOCKET;

    public static Set<NotificationChannel> selected(boolean email, boolean webSocket) {
        Set<NotificationChannel> channels = EnumSet.noneOf(NotificationChannel.class);
        if (email) channels.add(EMAIL);
        if (webSocket) channels.add(WEB_SOCKET);
        return channels;
    }


}