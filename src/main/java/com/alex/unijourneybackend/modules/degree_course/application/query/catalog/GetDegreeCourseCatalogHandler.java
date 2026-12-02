package com.alex.unijourneybackend.modules.degree_course.application.query.catalog;

import java.util.Comparator;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;

@Service
public class GetDegreeCourseCatalogHandler implements QueryHandler<GetDegreeCourseCatalogQuery, DegreeCourseCatalog> {

    public static final String CACHE_NAME = "degreeCourses";

    private static final Comparator<DegreeCourse> CATALOG_ORDER = Comparator
        .comparingInt((DegreeCourse d) -> d.getGraduationClass().getLevel())
        // Typed lambda instead of DegreeCourse::getName: the method reference triggers an unchecked
        // null-conversion warning against the @NonNull receiver.
        .thenComparing((DegreeCourse d) -> d.getName(), String.CASE_INSENSITIVE_ORDER); // NOSONAR java:S1612

    private final DegreeCourseRepositoryPort port;

    public GetDegreeCourseCatalogHandler(DegreeCourseRepositoryPort port) {
        this.port = port;
    }

    /** Degree courses rarely change (today only through migrations): Redis cache, 30-minute TTL. */
    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CACHE_NAME, key = "'catalog'")
    public DegreeCourseCatalog handle(GetDegreeCourseCatalogQuery query) {
        return new DegreeCourseCatalog(port
            .findAll(PageQuery.unpaged())
            .content()
            .stream()
            .sorted(CATALOG_ORDER)
            .map(d -> new DegreeCourseCatalog.Entry(d.getId().id(), d.getName(), d.getGraduationClass(), d.getDuration()))
            .toList());
    }


}
