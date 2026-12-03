package com.alex.unijourneybackend.modules.professor.domain.model;

import java.time.LocalDate;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.InvalidDomainStateException;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.model.UserSnapshot;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

public class Professor extends User {

    private final ProfessorCode professorCode;

    public Professor(
        String username,
        String firstName,
        String lastName,
        LocalDate dob,
        TaxCode taxCode,
        Address address,
        ProfessorCode professorCode
    ) {
        super(username, firstName, lastName, dob, taxCode, RoleType.PROFESSOR, address);
        this.professorCode = Objects.requireNonNull(professorCode, "professorCode must not be null");
    }

    private Professor(UserSnapshot snapshot, ProfessorCode professorCode) {
        super(requireProfessorRole(snapshot));
        this.professorCode = Objects.requireNonNull(professorCode, "professorCode must not be null");
    }

    private static UserSnapshot requireProfessorRole(UserSnapshot snapshot) {
        if (!snapshot.roles().contains(RoleType.PROFESSOR))
            throw new InvalidDomainStateException("User [%s] is stored as professor but has roles %s".formatted(snapshot.username(), snapshot.roles()));
        return snapshot;
    }

    public static Professor restore(UserSnapshot snapshot, ProfessorCode professorCode) {
        return new Professor(snapshot, professorCode);
    }

    public ProfessorCode getProfessorCode() { return professorCode; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        Professor professor = (Professor) o;
        return professorCode.equals(professor.professorCode);
    }

    @Override public int hashCode() {
        return Objects.hash(super.hashCode(), professorCode);
    }


}