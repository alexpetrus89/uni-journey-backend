package com.alex.unijourneybackend.modules.professor.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Professor profile of an account, keyed by the account id. The person's data (names, e-mail)
 * belong to the user module: the profile references the account by id only.
 */
public class Professor {

    private final UserId id;
    private final ProfessorCode professorCode;

    public Professor(UserId accountId, ProfessorCode professorCode) {
        this.id = Objects.requireNonNull(accountId, "accountId must not be null");
        this.professorCode = Objects.requireNonNull(professorCode, "professorCode must not be null");
    }

    public static Professor restore(UserId accountId, ProfessorCode professorCode) {
        return new Professor(accountId, professorCode);
    }

    /** The id of the account this profile belongs to. */
    public UserId getId() { return id; }
    public ProfessorCode getProfessorCode() { return professorCode; }

    @Override public boolean equals(Object o) {
        return this == o || (o instanceof Professor other && id.equals(other.id));
    }

    @Override public int hashCode() {
        return id.hashCode();
    }


}
