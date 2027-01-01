package com.alex.unijourneybackend.modules.institution.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionDirectory;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;
import com.alex.unijourneybackend.modules.institution.application.port.out.InstitutionRepositoryPort;
import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Logo;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

/**
 * Reads and changes the profile and the notices. Every page asks for the profile and almost nobody changes it: it is
 * cached, and a change takes it out of the cache when it commits.
 */
@Service
public class InstitutionAdministration implements InstitutionDirectory {

    public static final String CACHE_NAME = "institution";
    /** All the notices, over or not: a page that shows more than a few shows none. */
    public static final int MAX_NOTICES = 50;

    private static final String KEY = "'profile'";

    private final InstitutionRepositoryPort port;
    private final Clock clock;

    public InstitutionAdministration(InstitutionRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Override
    @Cacheable(cacheNames = CACHE_NAME, key = KEY)
    @Transactional(readOnly = true)
    public InstitutionProfile current() {
        InstitutionSettings settings = port.find();
        return InstitutionProfile.of(settings.institution(), settings.logoVersion());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InstitutionLogo> logo() {
        return port.findLogo();
    }

    /** What an administrator changes, straight from the database, with the version to send back. */
    @Transactional(readOnly = true)
    public InstitutionSettings settings() {
        return port.find();
    }

    @CacheEvict(cacheNames = CACHE_NAME, key = KEY)
    @Transactional
    public InstitutionSettings update(Institution institution, long version) {
        port.update(institution, version);
        return port.find();
    }

    @CacheEvict(cacheNames = CACHE_NAME, key = KEY)
    @Transactional
    public InstitutionSettings changeLogo(byte[] content) {
        port.saveLogo(Logo.received(content), UUID.randomUUID().toString());
        return port.find();
    }

    @CacheEvict(cacheNames = CACHE_NAME, key = KEY)
    @Transactional
    public InstitutionSettings removeLogo() {
        port.removeLogo();
        return port.find();
    }

    @Transactional(readOnly = true)
    public List<Notice> notices() {
        return port.findNotices();
    }

    @Transactional(readOnly = true)
    public List<Notice> noticesOfToday() {
        return port.findNoticesOn(LocalDate.now(clock));
    }

    @Transactional
    public List<Notice> addNotice(Notice notice) {
        if (port.countNotices() >= MAX_NOTICES)
            throw new StateConflictException("There are already %d notices: delete those that are over.".formatted(MAX_NOTICES));
        port.saveNotice(notice);
        return port.findNotices();
    }

    @Transactional
    public List<Notice> changeNotice(Notice notice) {
        if (!port.noticeExists(notice.id())) throw new NoSuchElementException("Notice with id '%s' not found.".formatted(notice.id()));
        port.saveNotice(notice);
        return port.findNotices();
    }

    @Transactional
    public List<Notice> deleteNotice(UUID id) {
        port.deleteNotice(id);
        return port.findNotices();
    }
}
