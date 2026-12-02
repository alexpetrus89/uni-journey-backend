package com.alex.unijourneybackend.modules.degree_course.application.query.catalog;

import com.alex.unijourneybackend.common.application.bus.query.Query;

/** Public degree-course catalog, ordered by level and then by name. */
public record GetDegreeCourseCatalogQuery() implements Query<DegreeCourseCatalog> {}
