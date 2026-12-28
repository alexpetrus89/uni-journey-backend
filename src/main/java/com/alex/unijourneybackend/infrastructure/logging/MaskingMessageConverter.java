package com.alex.unijourneybackend.infrastructure.logging;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * {@code %maskedMsg} in logback-spring.xml: the log message with personal data masked, so files
 * and Loki don't become a second, unprotected copy of the user base, and unable to forge log lines
 * ({@link LogText}).
 * Who did what stays in the audit trail, which only administrators read.
 */
public class MaskingMessageConverter extends MessageConverter {

    @Override
    public String convert(ILoggingEvent event) {
        return LogText.sanitize(super.convert(event));
    }


}
