package com.alex.unijourneybackend.modules.degree_change.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.alex.unijourneybackend.modules.degree_change.domain.model.Attachment;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public interface DegreeChangeRepositoryPort {

    /** Every request of the account, the newest first. */
    List<DegreeChangeRequest> findByAccount(UserId account);

    /** Locks the request until the transaction ends: two changes at the same moment follow each other. */
    Optional<DegreeChangeRequest> findForUpdate(UUID id);

    /** @throws com.alex.unijourneybackend.common.domain.exception.StateConflictException when the account has an open request already */
    void create(DegreeChangeRequest request);

    /** Everything but the attachments. */
    void update(DegreeChangeRequest request);

    /** With its attachments. */
    void delete(UUID id);

    void addAttachment(UUID request, Attachment attachment, byte[] content);

    void removeAttachment(UUID attachment);

    byte[] contentOf(UUID attachment);

    /** @return how many attachments of requests closed before then were deleted */
    int deleteAttachmentsClosedBefore(Instant cutoff);

    /** @return how many drafts nobody has touched since then were deleted, with their attachments */
    int deleteDraftsUntouchedSince(Instant cutoff);
}
