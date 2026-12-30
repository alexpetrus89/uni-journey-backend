package com.alex.unijourneybackend.modules.curriculum.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A curriculum students enroll, or enrolled, with.
 *
 * @param withdrawnAt null while it is offered
 */
public record PublishedCurriculum(CurriculumId id, Curriculum curriculum, Instant withdrawnAt) {

    /** Longer than a registration waits for its e-mail (24 hours): who chose it while it was offered still gets it. */
    public static final Duration GRACE = Duration.ofHours(48);

    public PublishedCurriculum {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(curriculum, "curriculum must not be null");
    }

    public boolean isOffered() { return withdrawnAt == null; }

    /** Offered, or withdrawn so recently that who asks may have chosen it before. */
    public boolean isHonouredAt(Instant now) { return isOffered() || withdrawnAt.plus(GRACE).isAfter(now); }
}
