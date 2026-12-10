package com.alex.unijourneybackend.modules.notification.application.port.out;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.dto.RenderedNotification;

/** Composes a notification from its key and data (messages + e-mail templates). */
public interface NotificationContentRenderer {

    RenderedNotification render(NotificationContent content);
}
