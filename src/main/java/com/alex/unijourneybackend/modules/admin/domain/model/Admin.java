package com.alex.unijourneybackend.modules.admin.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Administrator profile of an account, keyed by the account id. The person's data (names, e-mail)
 * belong to the user module: the profile references the account by id only.
 */
public class Admin {

    private final UserId id;
    private final AdminCode adminCode;

    public Admin(UserId accountId, AdminCode adminCode) {
        this.id = Objects.requireNonNull(accountId, "accountId must not be null");
        this.adminCode = Objects.requireNonNull(adminCode, "adminCode must not be null");
    }

    public static Admin restore(UserId accountId, AdminCode adminCode) {
        return new Admin(accountId, adminCode);
    }

    /** The id of the account this profile belongs to. */
    public UserId getId() { return id; }
    public AdminCode getAdminCode() { return adminCode; }


    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Admin other && id.equals(other.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }


}
