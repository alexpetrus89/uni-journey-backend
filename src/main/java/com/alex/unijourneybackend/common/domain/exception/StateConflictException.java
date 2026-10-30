package com.alex.unijourneybackend.common.domain.exception;


public class StateConflictException extends RuntimeException {
    public StateConflictException(String message) { super(message); }
}

