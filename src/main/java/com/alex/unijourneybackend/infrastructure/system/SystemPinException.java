package com.alex.unijourneybackend.infrastructure.system;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** Restart/shutdown refused: wrong PIN, too many wrong PINs, or no PIN configured. */
public class SystemPinException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    SystemPinException(ErrorCode code) {
        super(code, code.title());
    }
}
