package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.credit_recognition.application.port.out.CreditRecognitionRepositoryPort;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.service.RecognitionRules;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/** Opens the file with the enrollment, when the new master has something the student has already passed in another. */
@Service
public class CreditRecognitionOpening implements EnrollmentPort {

    private final CreditRecognitionRepositoryPort files;
    private final EarnedCredits credits;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final DomainEventPublisher events;
    private final Clock clock;

    CreditRecognitionOpening(
        CreditRecognitionRepositoryPort files, EarnedCredits credits, DegreeCourseRepositoryPort degreeCourses, DomainEventPublisher events, Clock clock
    ) {
        this.files = files;
        this.credits = credits;
        this.degreeCourses = degreeCourses;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void enrolledAgain(Student career) {
        if (!credits.isSecondMaster(career)) return;
        List<PassedExam> exams = credits.examsBefore(career.getId(), career.getRegister());
        if (!RecognitionRules.haveInCommon(credits.planOf(career).courses(), exams)) return;

        files.create(CreditRecognition.open(career.getId(), career.getRegister(), career.getDegreeCourseId(), clock.instant()));
        String name = degreeCourses.findById(career.getDegreeCourseId()).map(course -> course.getName()).orElse("");
        events.publish(List.of(CreditRecognitionOpenedEvent.create(career.getId().id(), career.getDegreeCourseId().id(), name, clock.instant())));
    }
}
