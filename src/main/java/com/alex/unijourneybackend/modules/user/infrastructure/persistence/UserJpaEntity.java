package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import java.time.LocalDate;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import com.alex.unijourneybackend.common.infrastructure.persistence.SoftDeletableJpaEntity;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.AddressEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.PhoneNumberEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.TaxCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "USERS",
    schema = "auth",
    uniqueConstraints = {
        @UniqueConstraint(name = UserUniqueConstraints.USERNAME, columnNames = "username"),
        @UniqueConstraint(name = UserUniqueConstraints.TAX_CODE, columnNames = "tax_code")
    }
)
@Inheritance(strategy = InheritanceType.JOINED)
// @Version is bound as the second parameter, so the soft delete keeps optimistic locking.
@SQLDelete(sql = "UPDATE auth.users SET deleted = true, version = version + 1 WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
public abstract class UserJpaEntity extends SoftDeletableJpaEntity {

    // =========================
    // Primary key
    // =========================
    @EmbeddedId
    private UserIdEmbeddable id;


    // =========================
    // Personal information
    // =========================
    @Column(name = "username", nullable = false, length = User.USERNAME_MAX_LENGTH)
    private String username;

    @Column(name = "first_name", nullable = false, length = User.NAME_MAX_LENGTH)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = User.NAME_MAX_LENGTH)
    private String lastName;

    @Column(name = "dob", nullable = false)
    private LocalDate dob;

    @Embedded
    private TaxCodeEmbeddable taxCode;

    @Embedded
    private PhoneNumberEmbeddable phoneNumber;   // le colonne sono dichiarate nell'embeddable


    // =========================
    // Role
    // =========================
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private RoleType role;


    // =========================
    // Address
    // =========================
    @Embedded
    private AddressEmbeddable address;


    // =========================
    // Credentials
    // =========================
    // EAGER on purpose: UserMapper.toSnapshot always reads the credentials (part of the User
    // aggregate), so LAZY would only add one more query per user. Queries loading many users
    // are batched by hibernate.default_batch_fetch_size.
    @OneToOne(
        mappedBy = "user",
        cascade = CascadeType.ALL,
        fetch = FetchType.EAGER,
        optional = false
    )
    private CredentialsJpaEntity credentials;


    // =========================
    // Accessors (oggetto di persistenza: nessuna invariante)
    // NB: niente getter derivati (es. getPermissions): MapStruct li scambia per proprietà da mappare
    // =========================
    public UserIdEmbeddable getId() { return id; }
    public void setId(UserIdEmbeddable id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public LocalDate getDob() { return dob; }
    public void setDob(LocalDate dob) { this.dob = dob; }

    public TaxCodeEmbeddable getTaxCode() { return taxCode; }
    public void setTaxCode(TaxCodeEmbeddable taxCode) { this.taxCode = taxCode; }

    public PhoneNumberEmbeddable getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(PhoneNumberEmbeddable phoneNumber) { this.phoneNumber = phoneNumber; }

    public RoleType getRole() { return role; }
    public void setRole(RoleType role) { this.role = role; }

    public AddressEmbeddable getAddress() { return address; }
    public void setAddress(AddressEmbeddable address) { this.address = address; }

    public CredentialsJpaEntity getCredentials() { return credentials; }
    public void setCredentials(CredentialsJpaEntity credentials) { this.credentials = credentials; }


}