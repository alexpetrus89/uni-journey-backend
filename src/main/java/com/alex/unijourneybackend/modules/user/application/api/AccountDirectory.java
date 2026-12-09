package com.alex.unijourneybackend.modules.user.application.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Look-up of active accounts (soft-deleted accounts are never returned). */
public interface AccountDirectory {

    Optional<AccountSummary> findById(UserId id);

    Optional<AccountSummary> findByUsername(String username);

    /** The accounts with the given ids that exist (missing ids are simply absent from the map). */
    Map<UserId, AccountSummary> findAllById(Collection<UserId> ids);

    /** Sign-in state (lock, failed attempts, password expiry) of an active account. */
    Optional<AccountSecurity> securityOf(UserId id);

    /** Active accounts that are locked now, most recent failed sign-in first. */
    List<UserId> findLocked();

    /** The active account with this tax code; empty for an unknown or malformed one. */
    Optional<AccountSummary> findByTaxCode(String taxCode);

    /** True if an active account already uses this e-mail (username) or this tax code. */
    boolean existsByUsernameOrTaxCode(String username, String taxCode);

    default AccountSummary requireById(UserId id) {
        return findById(id).orElseThrow(() -> new NoSuchElementException("Account with id '%s' not found.".formatted(id)));
    }

    default AccountSummary requireByUsername(String username) {
        return findByUsername(username)
            .orElseThrow(() -> new NoSuchElementException("Account '%s' not found.".formatted(username)));
    }
}
