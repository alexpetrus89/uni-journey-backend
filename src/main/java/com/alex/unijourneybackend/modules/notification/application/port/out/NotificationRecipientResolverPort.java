package com.alex.unijourneybackend.modules.notification.application.port.out;

import java.util.UUID;

public interface NotificationRecipientResolverPort {

    String resolveUsername(UUID userId);


}