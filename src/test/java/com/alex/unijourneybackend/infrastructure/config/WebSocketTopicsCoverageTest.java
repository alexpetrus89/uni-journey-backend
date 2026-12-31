package com.alex.unijourneybackend.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.domain.event.CourseProfessorChangedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionEvaluatedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeEvaluatedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeAcceptedEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeEvent;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.notification.domain.event.FacultyNewsEvent;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;
import com.alex.unijourneybackend.modules.user.domain.event.PasswordChangedEvent;
import tools.jackson.databind.ObjectMapper;

/**
 * Every event that reaches users over WebSocket needs its own topic: an unmapped type falls back
 * to /topic/notifications, which the frontend does not subscribe to (the push is silently lost).
 */
class WebSocketTopicsCoverageTest {

    @Test
    void everyNotifiedEventTypeHasATopic() throws Exception {
        Map<String, Object> topics;
        try (InputStream in = getClass().getResourceAsStream("/path/web-socket-topics.json")) {
            @SuppressWarnings("unchecked") Map<String, Object> root = new ObjectMapper().readValue(in, Map.class);
            topics = child(child(child(root, "unijourney"), "websocket"), "topics");
        }

        assertThat(topics).containsKeys(
            AccountLockedEvent.EVENT_TYPE, AccountUnlockedEvent.EVENT_TYPE, PasswordChangedEvent.EVENT_TYPE,
            ExamAppealScheduledEvent.EVENT_TYPE, ExamAppealBookedEvent.EVENT_TYPE, ExamAppealBookingCancelledEvent.EVENT_TYPE,
            ExamOutcomeEvent.EVENT_TYPE, ExamOutcomeResolvedEvent.EVENT_TYPE, ExamOutcomeAcceptedEvent.EVENT_TYPE,
            DegreeChangeSubmittedEvent.EVENT_TYPE, DegreeChangeEvaluatedEvent.EVENT_TYPE,
            CreditRecognitionOpenedEvent.EVENT_TYPE, CreditRecognitionEvaluatedEvent.EVENT_TYPE,
            CourseProfessorChangedEvent.EVENT_TYPE, FacultyNewsEvent.EVENT_TYPE, "STUDY_PLAN_UPDATED", "PASSWORD_RESET", "USER_REGISTERED");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> child(Map<String, Object> node, String key) {
        return (Map<String, Object>) node.get(key);
    }
}
