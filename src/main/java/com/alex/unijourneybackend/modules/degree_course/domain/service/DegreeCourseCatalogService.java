package com.alex.unijourneybackend.modules.degree_course.domain.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;

@Service
public class DegreeCourseCatalogService {

    private final DegreeCourseRepositoryPort port;

    public DegreeCourseCatalogService(DegreeCourseRepositoryPort port) {
        this.port = port;
    }

    @Transactional(readOnly = true)
    public List<DegreeCourse> getCatalog() {
        return port
            .findAll(PageQuery.unpaged())
            .content()
            .stream()
            .sorted(Comparator
                .comparingInt((DegreeCourse d) -> d.getGraduationClass().getLevel())
                .thenComparing(
                    degreeCourse -> {
                        String name = degreeCourse.getName();
                        if (name == null) throw new IllegalArgumentException("degree course name cannot be null");
                        return name;
                    },
                    String.CASE_INSENSITIVE_ORDER))
            .toList();
    }


}
