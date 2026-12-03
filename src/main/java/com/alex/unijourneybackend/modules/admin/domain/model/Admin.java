package com.alex.unijourneybackend.modules.admin.domain.model;

import java.time.LocalDate;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.model.UserSnapshot;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

public class Admin extends User {

    private final AdminCode adminCode;

    // Creazione di un nuovo admin: il ruolo è sempre ADMIN, non si passa dall'esterno
    public Admin(
        String username,
        String firstName,
        String lastName,
        LocalDate dob,
        TaxCode taxCode,
        Address address,
        AdminCode adminCode
    ) {
        super(username, firstName, lastName, dob, taxCode, RoleType.ADMIN, address);
        this.adminCode = Objects.requireNonNull(adminCode, "adminCode must not be null");
    }

    // Ricostruzione dalla persistenza
    private Admin(UserSnapshot snapshot, AdminCode adminCode) {
        super(requireAdminSnapshot(snapshot));
        this.adminCode = Objects.requireNonNull(adminCode, "adminCode must not be null");
    }

    private static UserSnapshot requireAdminSnapshot(UserSnapshot snapshot) {
        if (!snapshot.roles().contains(RoleType.ADMIN))
            throw new InvalidDomainStateException("User [%s] is stored as admin but has roles %s".formatted(snapshot.username(), snapshot.roles()));
        return snapshot;
    }

    public static Admin restore(UserSnapshot snapshot, AdminCode adminCode) {
        return new Admin(snapshot, adminCode);
    }

    public AdminCode getAdminCode() { return adminCode; }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        Admin admin = (Admin) o;
        return adminCode.equals(admin.adminCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), adminCode);
    }


}