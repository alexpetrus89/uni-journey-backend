package com.alex.unijourneybackend.modules.student.domain.exception;

import java.io.Serial;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public class StudentNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public StudentNotFoundException(UserId userId) {
        super("Student not found for user: " + userId.toString());
    }

}
