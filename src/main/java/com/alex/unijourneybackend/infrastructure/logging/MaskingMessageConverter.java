package com.alex.unijourneybackend.infrastructure.logging;

import java.util.regex.Pattern;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * {@code %maskedMsg} in logback-spring.xml: the log message with personal data masked, so files
 * and Loki don't become a second, unprotected copy of the user base.
 * <ul>
 *   <li>e-mail addresses keep their first letter and domain: {@code m***@example.com}</li>
 *   <li>Italian tax codes (codice fiscale) become {@code [tax code]}</li>
 * </ul>
 * Who did what stays in the audit trail, which only administrators read.
 */
public class MaskingMessageConverter extends MessageConverter {

    private static final Pattern EMAIL =
        Pattern.compile("\\b([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");
    private static final Pattern TAX_CODE =
        Pattern.compile("\\b[A-Z]{6}[0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{2}[A-Z][0-9LMNPQRSTUV]{3}[A-Z]\\b");

    @Override
    public String convert(ILoggingEvent event) {
        return mask(super.convert(event));
    }

    static String mask(String message) {
        if (message == null || message.isEmpty()) return message;
        String masked = EMAIL.matcher(message).replaceAll("$1***@$2");
        return TAX_CODE.matcher(masked).replaceAll("[tax code]");
    }
}
