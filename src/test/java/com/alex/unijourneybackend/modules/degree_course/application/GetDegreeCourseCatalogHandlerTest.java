package com.alex.unijourneybackend.modules.degree_course.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.DegreeCourseCatalog;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.GetDegreeCourseCatalogHandler;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.GetDegreeCourseCatalogQuery;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

class GetDegreeCourseCatalogHandlerTest {

    private static DegreeCourse course(String name, DegreeType type) {
        return DegreeCourse.restore(DegreeCourseId.newId(), name, type, 3);
    }

    @Test
    void catalogIsOrderedByLevelThenByNameIgnoringCase() {
        DegreeCourseRepositoryPort port = mock(DegreeCourseRepositoryPort.class);
        when(port.findAll(any())).thenReturn(new PageResult<>(List.of(
            course("INGEGNERIA INFORMATICA MAGISTRALE", DegreeType.MASTER),
            course("matematica", DegreeType.BACHELOR),
            course("Dottorato in Fisica", DegreeType.PHD),
            course("Fisica", DegreeType.BACHELOR)), 4));

        DegreeCourseCatalog catalog = new GetDegreeCourseCatalogHandler(port).handle(new GetDegreeCourseCatalogQuery());

        assertThat(catalog.degreeCourses())
            .extracting(entry -> entry.name()) // NOSONAR java:S1612
            .containsExactly("Fisica", "matematica", "INGEGNERIA INFORMATICA MAGISTRALE", "Dottorato in Fisica");
    }
}
