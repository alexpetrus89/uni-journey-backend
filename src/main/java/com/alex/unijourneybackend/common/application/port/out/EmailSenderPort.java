package com.alex.unijourneybackend.common.application.port.out;

/**
 * Sends an e-mail straight away (asynchronously, not through the notification outbox). Used for
 * messages that carry a one-time token, which must not be stored in clear text anywhere.
 */
public interface EmailSenderPort {

    void send(EmailMessage email);
}
