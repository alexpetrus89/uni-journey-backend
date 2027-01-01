package com.alex.unijourneybackend.modules.student.application.port.out;

import java.util.Optional;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.student.domain.model.DegreeDeclaration;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** At most one declaration for each account. */
public interface DegreeDeclarationRepositoryPort {

    Optional<DegreeDeclaration> findByAccount(UserId account);

    /** Those waiting first, the oldest before; then the decided ones, the latest before. */
    PageResult<DegreeDeclaration> findAll(PageQuery query);

    void create(DegreeDeclaration declaration);

    /** @throws com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException when the row is no longer at the version of {@code declaration} */
    void update(DegreeDeclaration declaration);

    /** Who has an open master's career entered with a degree that is not verified. */
    Set<UserId> findConditionallyEnrolled();

    boolean isConditionallyEnrolled(UserId account);
}
