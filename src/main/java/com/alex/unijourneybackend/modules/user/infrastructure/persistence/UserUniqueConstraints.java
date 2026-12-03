package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import java.util.Optional;

import com.alex.unijourneybackend.common.domain.exception.DuplicateTaxCodeException;
import com.alex.unijourneybackend.common.domain.exception.DuplicateUsernameException;
import com.alex.unijourneybackend.common.infrastructure.persistence.ConstraintViolationTranslator;
import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * Indici UNIQUE parziali di auth.USERS (solo utenti non cancellati) e loro traduzione in eccezioni di dominio.
 * I nomi devono coincidere con quelli di V9__unique_active_users.sql.
 */
public final class UserUniqueConstraints {

    public static final String USERNAME = "uq_user_username";
    public static final String TAX_CODE = "uq_users_tax_code";

    private UserUniqueConstraints() {}

    /** Translator per l'inserimento o l'aggiornamento di {@code user}. */
    public static ConstraintViolationTranslator translatorFor(User user) {
        return (constraintName, cause) -> {
            if (USERNAME.equalsIgnoreCase(constraintName))
                return Optional.of(new DuplicateUsernameException(user.getUsername(), cause));
            if (TAX_CODE.equalsIgnoreCase(constraintName))
                return Optional.of(new DuplicateTaxCodeException(
                    user.getTaxCode() != null ? user.getTaxCode().value() : null, cause));
            return Optional.empty();
        };
    }
}
