package com.alex.unijourneybackend.modules.examination_outcome.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

class ExaminationOutcomeTest {

    private static final Register STUDENT = new Register("100001");

    @Test
    void pendingOutcomeAwaitsTheProfessorNotTheStudent() {
        ExaminationOutcome outcome = ExaminationOutcome.pending(1L, STUDENT);

        assertThat(outcome.isAwaitingDecision()).isFalse();
        assertThat(outcome.canBeAccepted()).isFalse();
        assertThat(outcome.canBeRegraded()).isTrue();
    }

    @Test
    void passingGradeCanBeAcceptedOrResolvedFailingOnlyResolved() {
        ExaminationOutcome passed = ExaminationOutcome.graded(1L, STUDENT, true, 27, false);
        ExaminationOutcome failed = ExaminationOutcome.graded(1L, STUDENT, true, 15, false);

        assertThat(passed.canBeAccepted()).isTrue();
        assertThat(passed.isAwaitingDecision()).isTrue();
        assertThat(failed.canBeAccepted()).isFalse();
        assertThat(failed.isAwaitingDecision()).isTrue();
    }

    @Test
    void resolvedOutcomeIsClosedForEveryone() {
        ExaminationOutcome outcome = ExaminationOutcome.graded(1L, STUDENT, true, 27, false);

        outcome.resolve("Refused by the student");

        assertThat(outcome.isAwaitingDecision()).isFalse();
        assertThat(outcome.canBeAccepted()).isFalse();
        assertThat(outcome.canBeRegraded()).isFalse();
        assertThatThrownBy(() -> outcome.recordResult(true, 30, false)).isInstanceOf(StateConflictException.class);
    }
}
