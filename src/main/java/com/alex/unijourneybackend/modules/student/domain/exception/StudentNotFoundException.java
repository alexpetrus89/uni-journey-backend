package com.alex.unijourneybackend.modules.student.domain.exception;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;


public class StudentNotFoundException extends RuntimeException {

    public StudentNotFoundException(UserId userId) {
        super("Student not found for user: " + userId.toString());
    }

}
