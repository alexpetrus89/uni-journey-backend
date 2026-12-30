package com.alex.unijourneybackend.modules.curriculum.application.service;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.curriculum.application.port.out.CurriculumRepositoryPort;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

@Service
public class CurriculumCatalogService implements CurriculumCatalog {

    private final CurriculumRepositoryPort port;

    public CurriculumCatalogService(CurriculumRepositoryPort port) {
        this.port = port;
    }

    @Override
    public Optional<Curriculum> choose(DegreeCourseId degreeCourse, String name) {
        List<Curriculum> curricula = port.findByDegreeCourse(degreeCourse);
        if (name == null || name.isBlank()) return curricula.stream().findFirst();
        String wanted = name.trim();
        return Optional.of(curricula.stream()
            .filter(curriculum -> curriculum.name().equals(wanted))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Curriculum '%s' not found.".formatted(wanted))));
    }
}
