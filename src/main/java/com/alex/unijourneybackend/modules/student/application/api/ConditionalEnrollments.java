package com.alex.unijourneybackend.modules.student.application.api;

import java.util.Optional;
import java.util.Set;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Students enrolled in a master's degree course with a degree of another university nobody has verified yet: they sit no exams. */
public interface ConditionalEnrollments {

    /** @throws com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeNotVerifiedException when the student is one of them */
    void requireVerified(UserId student);

    boolean isConditional(UserId student);

    Set<UserId> all();

    /** What the account declared, for the export of its personal data. */
    Optional<ExternalDegreeView> declaredBy(UserId account);
}
