package com.alex.unijourneybackend.modules.examination_appeal.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

class ExaminationAppealConflictOfInterestTest {

    private static final ProfessorCode MANAGER = new ProfessorCode("PROF0001");

    private final ExaminationAppeal appeal = ExaminationAppeal.restore(
        1L, new CourseId(UUID.randomUUID()), MANAGER, "Appello", LocalDate.of(2026, 12, 22), Set.of());

    @Test
    void theProfessorOfTheAppealCannotBookItAsStudent() {
        assertThatThrownBy(() -> appeal.assertNotManagedByBooker(Optional.of(MANAGER)))
            .isInstanceOf(ConflictOfInterestException.class);
    }

    @Test
    void otherStudentsAndOtherProfessorsCanBook() {
        assertThatCode(() -> appeal.assertNotManagedByBooker(Optional.empty())).doesNotThrowAnyException();
        assertThatCode(() -> appeal.assertNotManagedByBooker(Optional.of(new ProfessorCode("PROF0002"))))
            .doesNotThrowAnyException();
    }
}
