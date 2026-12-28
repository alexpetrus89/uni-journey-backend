package com.alex.unijourneybackend.infrastructure.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;

/**
 * {@code %maskedEx} in logback-spring.xml: the stack trace, treated like the message
 * ({@link LogText}), because an exception's message often quotes what the client sent.
 */
public class MaskingThrowableConverter extends ThrowableProxyConverter {

    @Override
    protected String throwableProxyToString(IThrowableProxy proxy) {
        return LogText.sanitize(super.throwableProxyToString(proxy));
    }


}
