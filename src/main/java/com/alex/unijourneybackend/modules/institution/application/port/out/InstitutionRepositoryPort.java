package com.alex.unijourneybackend.modules.institution.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Logo;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

public interface InstitutionRepositoryPort {

    /** The profile is always there: the migration that makes the table fills it. */
    InstitutionSettings find();

    /**
     * Saves over the version read.
     * @throws com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException if somebody saved in the meantime
     */
    void update(Institution institution, long version);

    Optional<InstitutionLogo> findLogo();

    void saveLogo(Logo logo, String logoVersion);

    void removeLogo();

    /** All, the last to start first. */
    List<Notice> findNotices();

    /** Those to show on that day, the warnings first. */
    List<Notice> findNoticesOn(LocalDate day);

    boolean noticeExists(UUID id);

    int countNotices();

    /** Adds it, or replaces the one with its id. */
    void saveNotice(Notice notice);

    /** Nothing happens when it is not there. */
    void deleteNotice(UUID id);
}
