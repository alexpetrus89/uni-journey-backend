package com.alex.unijourneybackend.common.infrastructure.persistence;

import java.util.Optional;

/**
 * Traduce la violazione di un vincolo del DB (identificato per nome) in un'eccezione di dominio.
 * Restituisce {@link Optional#empty()} per i vincoli che non sa interpretare: in quel caso
 * {@link DataAccessGuard} ricade sulla {@code DataAccessServiceException} generica.
 */
@FunctionalInterface
public interface ConstraintViolationTranslator {

    Optional<RuntimeException> translate(String constraintName, Throwable cause);


}
