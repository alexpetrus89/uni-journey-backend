package com.alex.unijourneybackend.modules.degree_change.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.degree_change.domain.service.EntryYear;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

class EntryYearTest {

    @Test
    void onlyABachelorHasThresholdsForTheYear() {
        assertThat(EntryYear.thresholds(DegreeType.BACHELOR)).containsEntry(2, 18).containsEntry(3, 42);
        assertThat(EntryYear.thresholds(DegreeType.MASTER)).isEmpty();
    }
}
