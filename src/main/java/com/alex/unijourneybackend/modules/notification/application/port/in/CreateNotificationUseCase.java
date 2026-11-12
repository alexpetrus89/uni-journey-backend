package com.alex.unijourneybackend.modules.notification.application.port.in;

import com.alex.unijourneybackend.modules.notification.application.command.CreateNotificationCommand;

public interface CreateNotificationUseCase {

    /**
     * Creates the notification and its channel deliveries.
     *
     * All persistence operations must participate in the caller's
     * transaction.
     *
     * @param command notification creation data
     * @return true if the notification was created, false if it already existed
     */
    boolean create(CreateNotificationCommand command);


}