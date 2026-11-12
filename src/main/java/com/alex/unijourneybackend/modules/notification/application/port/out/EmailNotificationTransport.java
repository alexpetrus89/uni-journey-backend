
package com.alex.unijourneybackend.modules.notification.application.port.out;

public interface EmailNotificationTransport {

    void send(String recipient, String subject, String message);


}
