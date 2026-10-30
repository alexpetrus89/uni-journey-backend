package com.alex.unijourneybackend.common.infrastructure.persistence;


import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;

import jakarta.persistence.PersistenceException;

/** Traduce le eccezioni di persistenza in DataAccessServiceException, al confine dell'adapter. */
public final class DataAccessGuard {

    private DataAccessGuard() {}

    public static <T> T call(String message, Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException | PersistenceException exception) {
            throw new DataAccessServiceException(message, exception);
        }
    }


    public static void run(String message, Runnable action) {
        try {
            action.run();
        } catch (DataAccessException | PersistenceException exception) {
            throw new DataAccessServiceException(message, exception);
        }
    }


}


