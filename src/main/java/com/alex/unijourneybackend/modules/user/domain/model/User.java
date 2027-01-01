package com.alex.unijourneybackend.modules.user.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.common.domain.exception.LastProfileException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.common.events.domain.model.HasDomainEvents;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordChangedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordResetRequiredEvent;
import com.alex.unijourneybackend.modules.user.domain.event.UserRegisteredEvent;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The account of a person: identity, personal data, credentials and the set of roles it holds.
 * <p>
 * Every role corresponds to a profile owned by another module (student, professor, admin),
 * keyed by this account's id. An active account holds at least one role.
 */
public class User implements HasDomainEvents {

    public static final int USERNAME_MAX_LENGTH = 50;
    /** Failed logins in a row that start the first pause (see {@link SignInPause}). */
    public static final int MAX_FAILED_LOGIN_ATTEMPTS = Credentials.MAX_FAILED_ATTEMPTS;
    public static final int NAME_MAX_LENGTH = 50;

    private final UserId id;
    private String username;
    private String firstName;
    private String lastName;
    private LocalDate dob;
    private PersonalId personalId;
    private PhoneNumber phoneNumber;
    private final Set<RoleType> roles;
    private Address address;
    private final Credentials credentials;
    private boolean deleted;
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    // =========================
    // Constructors
    // =========================
    public User(
        String username,
        String firstName,
        String lastName,
        LocalDate dob,
        PersonalId personalId,
        RoleType role,
        Address address
    ) {
        this.id = UserId.newId();
        // the username is the e-mail: kept in lower case, so that OAuth2 providers (which report
        // the address in lower case) and sign-ins typed with capitals find the same account
        this.username = validateText(username, "username", USERNAME_MAX_LENGTH).toLowerCase(Locale.ROOT);
        this.firstName = validateText(firstName, "firstName", NAME_MAX_LENGTH);
        this.lastName = validateText(lastName, "lastName", NAME_MAX_LENGTH);
        this.dob = Objects.requireNonNull(dob, "dob must not be null");
        this.personalId = Objects.requireNonNull(personalId, "personalId must not be null");
        this.roles = EnumSet.of(Objects.requireNonNull(role, "role must not be null"));
        this.address = Objects.requireNonNull(address, "address must not be null");
        this.credentials = Credentials.createNew();
        validateAdult();

        registerEvent(UserRegisteredEvent.create(id.toString(), username, role));
    }

    // Ricostruzione dalla persistenza (sostituisce @PostLoad)
    public User(UserSnapshot s) {
        this.id = s.id();
        this.username = s.username();
        this.firstName = s.firstName();
        this.lastName = s.lastName();
        this.dob = s.dob();
        this.personalId = s.personalId();
        this.phoneNumber = s.phoneNumber();
        this.roles = s.roles() == null || s.roles().isEmpty()
            ? EnumSet.noneOf(RoleType.class)
            : EnumSet.copyOf(s.roles());
        this.address = s.address();
        this.credentials = Credentials.restore(s.credentials());
        this.deleted = s.deleted();
        if (!deleted && roles.isEmpty())
            throw new InvalidDomainStateException("User [%s] has no role in persistent store".formatted(username));
        if (!isAdult())
            throw new InvalidDomainStateException("User [%s] has invalid age in persistent store".formatted(username));
    }

    public UserSnapshot snapshot() {
        return new UserSnapshot(
            id,
            username,
            firstName,
            lastName,
            dob,
            personalId,
            phoneNumber,
            Set.copyOf(roles),
            address,
            credentials.snapshot(),
            deleted
        );
    }


    // =========================
    // Password management
    // =========================
    /**
     * A new account created by an administrator: the stored password is a random secret nobody
     * knows, and the holder chooses the real one from a link sent by e-mail (see the
     * {@link UserRegisteredEvent} flag).
     */
    public void requirePasswordSetup() {
        domainEvents.replaceAll(event ->
            event instanceof UserRegisteredEvent registered ? registered.withPasswordSetupRequired() : event);
    }

    public void changePassword(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String raw) {
        credentials.changePassword(encoder, ruleEngine, raw);
        registerEvent(PasswordChangedEvent.create(id.toString(), username, primaryRole()));
    }

    /**
     * An administrator starts a reset: the current password stops working at once, replaced by
     * {@code unknownPassword}, a random secret nobody sees. Only the holder chooses the next one,
     * from the link sent when {@link PasswordResetRequiredEvent} is handled.
     */
    public void requirePasswordReset(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String unknownPassword) {
        credentials.encodePassword(encoder, ruleEngine, unknownPassword);
        credentials.unlock();
        registerEvent(PasswordResetRequiredEvent.create(id.toString(), username));
    }

    public void encodePassword(PasswordEncoderPort encoder, PasswordRuleEngine ruleEngine, String raw) {
        credentials.encodePassword(encoder, ruleEngine, raw);
    }


    // =========================
    // Login management
    // =========================
    public void registerFailedLogin() {
        if (credentials.registerFailedLogin())
            registerEvent(AccountLockedEvent.create(id.toString(), username, primaryRole()));
    }
    /**
     * Lifts the lock and clears the failed attempts. If the account was locked, records an
     * {@link AccountUnlockedEvent} (the holder is told by e-mail).
     */
    public void unlock(AccountUnlockedEvent.Reason reason) {
        Objects.requireNonNull(reason, "reason must not be null");
        boolean wasLocked = credentials.isLocked();
        credentials.unlock();
        if (wasLocked)
            registerEvent(AccountUnlockedEvent.create(id.toString(), username, primaryRole(), reason));
    }


    // =========================
    // Domain state queries
    // =========================
    public boolean isLocked() { return credentials.isLocked(); }
    /** End of the current pause; null when there is none. */
    public Instant getLockedUntil() { return credentials.lockedUntil(); }

    public boolean isActive() { return credentials.isActive(); }
    public boolean hasValidCredentials() { return credentials.hasValidCredentials(); }
    public Instant getLastFailedLogin() { return credentials.lastFailedLogin(); }
    public int getFailedLoginAttempts() { return credentials.failedLoginAttempts(); }
    /** Day the password stops working (null: never set); after it the holder must reset it. */
    public LocalDate getPasswordExpiresOn() { return credentials.passwordExpiresOn(); }

    /**
     * Exposed exclusively for authentication infrastructure
     * (SecurityUserAdapter).
     * Do not use elsewhere.
     */
    public String getEncodedPasswordForAuth() { return credentials.password(); }

    // =========================
    // Getters
    // =========================
    public UserId getId() { return id; }
    public String getUsername() { return username; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public LocalDate getDob() { return dob; }
    public PersonalId getPersonalId() { return personalId; }
    public PhoneNumber getPhoneNumber() { return phoneNumber; }
    /** The roles of the account (unmodifiable). */
    public Set<RoleType> getRoles() { return Collections.unmodifiableSet(roles); }
    public boolean hasRole(RoleType role) { return roles.contains(role); }
    /** The highest role (ADMIN, then PROFESSOR, then STUDENT), used where a single role is expected. */
    public RoleType primaryRole() {
        return roles.stream().min(RoleType.BY_PRIORITY)
            .orElseThrow(() -> new InvalidDomainStateException("User [%s] has no role".formatted(username)));
    }
    public Address getAddress() { return address; }
    public boolean isDeleted() { return deleted; }
    public final int getAge() { return Period.between(dob, LocalDate.now(ZoneId.systemDefault())).getYears(); }


    // =========================
    // Commands (ex setters)
    // =========================
    public void changeUsername(String username) {
        this.username = validateText(username, "username", USERNAME_MAX_LENGTH);
    }
    public void rename(String firstName, String lastName) {
        this.firstName = validateText(firstName, "firstName", NAME_MAX_LENGTH);
        this.lastName = validateText(lastName, "lastName", NAME_MAX_LENGTH);
    }
    public void changeDob(LocalDate dob) {
        this.dob = Objects.requireNonNull(dob, "dob must not be null");
        validateAdult();
    }
    public void changePersonalId(PersonalId personalId) { this.personalId = Objects.requireNonNull(personalId, "personalId must not be null"); }
    public void changeAddress(Address a) { this.address = Objects.requireNonNull(a, "address must not be null"); }
    public void changePhone(PhoneNumber phoneNumber) { this.phoneNumber = Objects.requireNonNull(phoneNumber, "phone must not be null"); }

    /**
     * Self-service update: the account holder may change only how and where they can be reached.
     * Name, date of birth and tax code are identity data, the codes of the profiles are assigned
     * by the system: none of them changes here.
     */
    public void updateContactDetails(Address address, PhoneNumber phoneNumber) {
        changeAddress(address);
        changePhone(phoneNumber);
    }


    // =========================
    // Roles (one per profile)
    // =========================
    /** Adds a role (a new profile of the account). */
    public void grantRole(RoleType role) {
        Objects.requireNonNull(role, "role must not be null");
        if (roles.contains(role)) throw new ProfileExistsException(role.name());
        roles.add(role);
    }

    /** Removes a role; the last one cannot be removed (the account must be deleted instead). */
    public void revokeRole(RoleType role) {
        Objects.requireNonNull(role, "role must not be null");
        if (!roles.contains(role))
            throw new NoSuchElementException("The account has no %s profile.".formatted(role.name()));
        if (roles.size() == 1) throw new LastProfileException(role.name());
        roles.remove(role);
    }


    // =========================
    // Deletable management
    // =========================
    public void markDeleted() { deleted = true; }
    public void markUndeleted() { deleted = false; }


    // =========================
    // Domain events
    // =========================
    protected final void registerEvent(DomainEvent event) { domainEvents.add(Objects.requireNonNull(event)); }
    @Override
    public List<DomainEvent> getDomainEvents() { return Collections.unmodifiableList(domainEvents); }
    @Override
    public void clearEvents() { domainEvents.clear(); }


    // =========================
    // Business rules
    // =========================
    private static String validateText(String value, String fieldName, int maxLength) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        Guard.isTrue(value.length() <= maxLength, fieldName + " must be at most " + maxLength + " characters");
        return value;
    }

    private void validateAdult() {
        if (!isAdult())
            throw new DomainValidationException("User [%s] must be adult".formatted(username));
    }

    private boolean isAdult() { return getAge() >= 18; }

    @Override
    public boolean equals(Object o) { return this == o || (o instanceof User u && id.equals(u.id)); }
    @Override
    public int hashCode() { return id.hashCode(); }


}
