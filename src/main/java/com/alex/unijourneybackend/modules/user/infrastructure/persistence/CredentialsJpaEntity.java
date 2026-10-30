package com.alex.unijourneybackend.modules.user.infrastructure.persistence;


import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.alex.unijourneybackend.modules.password.infrastructure.persistence.PasswordHistoryJpaEntity;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.AccountStateEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "CREDENTIALS", schema = "auth")
public class CredentialsJpaEntity {

    // =========================
    // Instance fields
    // =========================
    // PK condivisa con USERS: il nome della colonna (user_id) arriva dal @JoinColumn qui sotto
    @EmbeddedId
    private UserIdEmbeddable userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserJpaEntity user;

    @Column(nullable = false)
    private String password;


    // =========================
    // Account state
    // =========================
    @Embedded
    private AccountStateEmbeddable accountState;


    // =========================
    // Password history
    // =========================
    @OneToMany(
        mappedBy = "credentials",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private final List<PasswordHistoryJpaEntity> passwordHistory = new ArrayList<>();


    // =========================
    // Login information
    // =========================
    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "last_failed_login")
    private Instant lastFailedLogin;


    // =========================
    // Constructor
    // =========================
    protected CredentialsJpaEntity() { }   // creata solo da UserMapper (stesso package)


    // =========================
    // Accessors (oggetto di persistenza: nessuna invariante)
    // =========================
    public UserIdEmbeddable getUserId() { return userId; }   // niente setter: la deriva Hibernate da `user`

    public UserJpaEntity getUser() { return user; }
    public void setUser(UserJpaEntity user) { this.user = user; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public AccountStateEmbeddable getAccountState() { return accountState; }
    public void setAccountState(AccountStateEmbeddable accountState) { this.accountState = accountState; }

    /** Lista viva: UserMapper la sincronizza in place per non perdere l'orphan removal. */
    public List<PasswordHistoryJpaEntity> getPasswordHistory() { return passwordHistory; }

    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(int failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }

    public Instant getLastFailedLogin() { return lastFailedLogin; }
    public void setLastFailedLogin(Instant lastFailedLogin) { this.lastFailedLogin = lastFailedLogin; }


}
