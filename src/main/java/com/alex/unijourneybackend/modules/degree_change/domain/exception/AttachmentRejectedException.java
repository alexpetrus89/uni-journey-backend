package com.alex.unijourneybackend.modules.degree_change.domain.exception;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.common.domain.exception.UniJourneyException;

/** The file cannot be attached: its kind, its size, its name or one too many (400). */
public class AttachmentRejectedException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public AttachmentRejectedException(String message) {
        super(ErrorCode.ATTACHMENT_REJECTED, message);
    }
}
