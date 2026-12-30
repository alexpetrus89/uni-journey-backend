package com.alex.unijourneybackend.modules.curriculum.application.service;

import java.time.Clock;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.curriculum.domain.model.PublishedCurriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

@Service
public class CurriculumCatalogService implements CurriculumCatalog {

    private final CurriculumRepositoryPort port;
    private final Clock clock;

    public CurriculumCatalogService(CurriculumRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Override
    public Optional<Curriculum> choose(DegreeCourseId degreeCourse, String name) {
        List<PublishedCurriculum> curricula = port.findByDegreeCourse(degreeCourse);
        if (name == null || name.isBlank())
            return curricula.stream().filter(PublishedCurriculum::isOffered).map(PublishedCurriculum::curriculum).findFirst();
        String wanted = name.trim();
        return Optional.of(curricula.stream()
            .filter(published -> published.isHonouredAt(clock.instant()))
            .map(PublishedCurriculum::curriculum)
            .filter(curriculum -> curriculum.name().equals(wanted))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Curriculum '%s' not found.".formatted(wanted))));
    }
}
