package com.alex.unijourneybackend.infrastructure.config;

import java.time.Month;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;

/** Tells the domain, once, in which month the university begins its academic year. */
@Configuration
public class AcademicYearConfig {

    public AcademicYearConfig(@Value("${app.academic-year.first-month}") int firstMonth) {
        AcademicYear.beginIn(Month.of(firstMonth));
    }
}
