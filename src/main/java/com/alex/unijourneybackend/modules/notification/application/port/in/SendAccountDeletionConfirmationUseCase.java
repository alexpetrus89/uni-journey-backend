package com.alex.unijourneybackend.modules.notification.application.port.in;

import java.util.UUID;

public interface SendAccountDeletionConfirmationUseCase {

    void send(String emailAddress, UUID eventId);


}