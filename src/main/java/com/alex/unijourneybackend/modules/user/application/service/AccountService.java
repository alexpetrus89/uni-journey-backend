package com.alex.unijourneybackend.modules.user.application.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.port.out.AccountSessionsPort;
import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.application.api.NewAccount;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Accounts for the profile modules. Write methods join the caller's transaction, which owns the
 * profile change as well (a profile and its role are created or removed together).
 */
@Service
public class AccountService implements AccountDirectory, AccountManagement {

    private static final String ID_NOT_NULL = "id must not be null";

    private final UserRepositoryPort port;
    private final PasswordEncoderPort encoder;
    private final PasswordRuleEngine ruleEngine;
    private final AccountSessionsPort sessions;

    public AccountService(
        UserRepositoryPort port,
        PasswordEncoderPort encoder,
        PasswordRuleEngine ruleEngine,
        AccountSessionsPort sessions
    ) {
        this.port = port;
        this.encoder = encoder;
        this.ruleEngine = ruleEngine;
        this.sessions = sessions;
    }

    // =========================
    // AccountDirectory
    // =========================
    @Override
    @Transactional(readOnly = true)
    public Optional<AccountSummary> findById(UserId id) {
        return port.findById(Objects.requireNonNull(id, ID_NOT_NULL)).map(AccountSummary::of);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountSummary> findByUsername(String username) {
        if (username == null) return Optional.empty();
        return port.findByUsername(username).map(AccountSummary::of);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UserId, AccountSummary> findAllById(Collection<UserId> ids) {
        if (ids.isEmpty()) return Map.of();
        return port
            .findAllById(ids)
            .stream()
            .map(AccountSummary::of)
            .collect(Collectors.toMap(summary -> Objects.requireNonNull(summary).id(), Function.identity(), (a, b) -> a));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountSecurity> securityOf(UserId id) {
        return port.findById(Objects.requireNonNull(id, ID_NOT_NULL)).map(AccountSecurity::of);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserId> findLocked() {
        return port.findLockedIds();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountSummary> findByTaxCode(String taxCode) {
        if (taxCode == null) return Optional.empty();
        String normalized = taxCode.trim().toUpperCase(java.util.Locale.ROOT);
        if (!normalized.matches("\\w{" + TaxCode.LENGTH + "}")) return Optional.empty();
        return port.findByTaxCode(new TaxCode(normalized)).map(AccountSummary::of);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByUsernameOrTaxCode(String username, String taxCode) {
        boolean usernameTaken = username != null && !username.isBlank() && port.existsByUsername(username.trim());
        // a malformed tax code cannot belong to an account (the request validation reports it)
        if (usernameTaken || taxCode == null) {
            return usernameTaken;
        }
        String trimmedTaxCode = taxCode.trim();
        return trimmedTaxCode.matches("\\w{" + TaxCode.LENGTH + "}") && port.existsByTaxCode(new TaxCode(trimmedTaxCode));
    }

    // =========================
    // AccountManagement
    // =========================
    @Override
    @Transactional
    public User open(NewAccount data, RoleType role) {
        Objects.requireNonNull(data, "account data must not be null");
        User user = new User(
            data.username(),
            data.firstName(),
            data.lastName(),
            data.dob(),
            new TaxCode(data.taxCode()),
            role,
            new Address(data.street(), data.city(), data.country(), data.zip()));
        user.changePhone(new PhoneNumber(data.phone()));
        if (data.password() == null) {
            // created by an administrator: nobody may know the password, the holder sets it by e-mail
            user.encodePassword(encoder, ruleEngine, unknownPassword());
            user.requirePasswordSetup();
        } else {
            user.encodePassword(encoder, ruleEngine, data.password());
        }
        return port.create(user);   // same instance: the UserRegisteredEvent stays on it
    }

    @Override
    @Transactional
    public User grantRole(UserId id, RoleType role) {
        User user = load(id);
        user.grantRole(role);
        port.save(user);
        return user;
    }

    @Override
    @Transactional
    public User revokeRole(UserId id, RoleType role) {
        User user = load(id);
        user.revokeRole(role);
        port.save(user);
        // the session may act with the removed role: the holder signs in again with the others
        sessions.endAllSessions(user.getUsername());
        return user;
    }

    @Override
    @Transactional
    public User unlock(UserId id) {
        User user = load(id);
        user.unlock(AccountUnlockedEvent.Reason.ADMINISTRATOR);
        port.save(user);
        return user;
    }

    @Override
    @Transactional
    public User setPassword(UserId id, String rawPassword) {
        User user = load(id);
        user.changePassword(encoder, ruleEngine, rawPassword);
        user.unlock(AccountUnlockedEvent.Reason.ADMINISTRATOR_SET_PASSWORD);
        port.save(user);
        sessions.endAllSessions(user.getUsername());
        return user;
    }

    @Override
    @Transactional
    public User updateContactDetails(UserId id, Address address, PhoneNumber phone) {
        User user = load(id);
        user.updateContactDetails(address, phone);
        port.save(user);
        return user;
    }

    @Override
    @Transactional
    public RoleRevocation revokeRoleOrClose(UserId id, RoleType role) {
        User user = load(id);
        if (!user.hasRole(role))
            throw new NoSuchElementException("The account has no %s profile.".formatted(role.name()));
        boolean last = user.getRoles().size() == 1;
        if (last) user.markDeleted();   // the role stays recorded on the deleted account
        else user.revokeRole(role);
        port.save(user);
        sessions.endAllSessions(user.getUsername());
        return new RoleRevocation(user, last);
    }

    private User load(UserId id) {
        return port
            .findById(Objects.requireNonNull(id, ID_NOT_NULL))
            .orElseThrow(() -> new NoSuchElementException("Account with id '%s' not found.".formatted(id)));
    }



    /**
     * 256 random bits, never shown nor stored in clear: it only fills the credentials until the
     * holder chooses a password. The fixed prefix satisfies the policy's character classes.
     */
    static String unknownPassword() {
        return "Aa1!" + OneTimeTokens.newToken();
    }
}
