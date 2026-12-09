package com.alex.unijourneybackend.modules.examination_appeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

class ExaminationAppealTest {

    private static final LocalDate APPEAL_DATE = LocalDate.of(2026, 12, 22);
    private static final ProfessorCode PROFESSOR = new ProfessorCode("PROF0001");
    private static final Register STUDENT = new Register("100001");
    private static final Register OTHER_STUDENT = new Register("100002");

    private static ExaminationAppeal appeal(Register... booked) {
        return ExaminationAppeal.restore(1L, new CourseId(UUID.randomUUID()), PROFESSOR, "Appello", APPEAL_DATE, Set.of(booked));
    }

    @Nested
    class Booking {

        @Test
        void studentCanBookBeforeTheAppealDay() {
            ExaminationAppeal appeal = appeal();

            appeal.book(STUDENT, APPEAL_DATE.minusDays(1));

            assertThat(appeal.isBookedBy(STUDENT)).isTrue();
        }

        @Test
        void bookingClosesOnTheAppealDay() {
            assertThatThrownBy(() -> appeal().book(STUDENT, APPEAL_DATE))
                .isInstanceOf(StateConflictException.class);
        }

        @Test
        void sameStudentCannotBookTwice() {
            ExaminationAppeal appeal = appeal(STUDENT);

            assertThatThrownBy(() -> appeal.book(STUDENT, APPEAL_DATE.minusDays(3)))
                .isInstanceOf(StateConflictException.class);
        }
    }

    @Nested
    class Cancellation {

        @Test
        void bookingCanBeCancelledUpToTheDayBeforeTheAppeal() {
            ExaminationAppeal appeal = appeal(STUDENT);

            appeal.cancelBooking(STUDENT, APPEAL_DATE.minusDays(1));

            assertThat(appeal.isBookedBy(STUDENT)).isFalse();
        }

        /**
         * From the appeal day the professor may record the result: the student then accepts or
         * refuses it (also a passing grade), but no longer drops out of the appeal.
         */
        @Test
        void bookingCannotBeCancelledOnTheAppealDay() {
            ExaminationAppeal appeal = appeal(STUDENT);

            assertThat(appeal.isCancellable(APPEAL_DATE)).isFalse();
            assertThat(appeal.isGradable(APPEAL_DATE)).isTrue();
            assertThatThrownBy(() -> appeal.cancelBooking(STUDENT, APPEAL_DATE))
                .isInstanceOf(StateConflictException.class);
            assertThat(appeal.isBookedBy(STUDENT)).isTrue();
        }

        @Test
        void bookingCannotBeCancelledAfterTheAppealDay() {
            ExaminationAppeal appeal = appeal(STUDENT);

            assertThatThrownBy(() -> appeal.cancelBooking(STUDENT, APPEAL_DATE.plusDays(1)))
                .isInstanceOf(StateConflictException.class);
            assertThat(appeal.isBookedBy(STUDENT)).isTrue();
        }

        @Test
        void cannotCancelABookingThatDoesNotExist() {
            assertThatThrownBy(() -> appeal(OTHER_STUDENT).cancelBooking(STUDENT, APPEAL_DATE.minusDays(1)))
                .isInstanceOf(StateConflictException.class);
        }
    }

    @Nested
    class ProfessorRules {

        @Test
        void onlyTheOwningProfessorManagesTheAppeal() {
            assertThatCode(() -> appeal().assertManagedBy(PROFESSOR)).doesNotThrowAnyException();
            assertThatThrownBy(() -> appeal().assertManagedBy(new ProfessorCode("PROF0002")))
                .isInstanceOf(ResourceOwnershipException.class);
        }

        @Test
        void appealWithBookedStudentsCannotBeDeleted() {
            assertThatCode(() -> appeal().assertDeletable()).doesNotThrowAnyException();
            assertThatThrownBy(() -> appeal(STUDENT).assertDeletable())
                .isInstanceOf(StateConflictException.class);
        }

        @Test
        void gradesOnlyFromTheAppealDayAndOnlyForBookedStudents() {
            ExaminationAppeal appeal = appeal(STUDENT);

            assertThatThrownBy(() -> appeal.assertGradable(STUDENT, APPEAL_DATE.minusDays(1)))
                .isInstanceOf(StateConflictException.class);
            assertThatCode(() -> appeal.assertGradable(STUDENT, APPEAL_DATE)).doesNotThrowAnyException();
            assertThatThrownBy(() -> appeal.assertGradable(OTHER_STUDENT, APPEAL_DATE))
                .isInstanceOf(StateConflictException.class);
        }

        @Test
        void expiredAndEmptyOnlyAfterTheDayWithoutBookings() {
            assertThat(appeal().isExpiredAndEmpty(APPEAL_DATE)).isFalse();
            assertThat(appeal().isExpiredAndEmpty(APPEAL_DATE.plusDays(1))).isTrue();
            assertThat(appeal(STUDENT).isExpiredAndEmpty(APPEAL_DATE.plusDays(1))).isFalse();
        }
    }

    @Test
    void descriptionIsTrimmedAndLengthChecked() {
        ExaminationAppeal appeal = appeal();

        appeal.changeDescription("  Sessione invernale  ");

        assertThat(appeal.getDescription()).isEqualTo("Sessione invernale");
        assertThatThrownBy(() -> appeal.changeDescription("x".repeat(ExaminationAppeal.DESCRIPTION_MAX_LENGTH + 1)))
            .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void registersAreNotModifiableFromOutside() {
        assertThatThrownBy(() -> appeal(STUDENT).getRegisters().clear())
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
