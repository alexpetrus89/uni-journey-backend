package com.alex.unijourneybackend.modules.privacy.application.query.export;

import java.time.Clock;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.audit.application.api.AuditHistory;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.CreditRecognitionHistory;
import com.alex.unijourneybackend.modules.degree_change.application.api.DegreeChangeHistory;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationRepositoryPort;
import com.alex.unijourneybackend.modules.privacy.application.readmodel.PersonalDataExport;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSecurity;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

/**
 * Builds the personal data export of the signed-in user from the modules that hold it. Activity is
 * capped at the latest 1000 audit records.
 */
@Service
public class ExportMyDataHandler implements QueryHandler<ExportMyDataQuery, PersonalDataExport> {

    static final int ACTIVITY_LIMIT = 1000;

    private final AccountDirectory accounts;
    private final StudentProfiles students;
    private final ProfessorProfiles professors;
    private final ExaminationRepositoryPort examinations;
    private final DegreeChangeHistory degreeChanges;
    private final CreditRecognitionHistory creditRecognitions;
    private final ConditionalEnrollments declaredDegrees;
    private final NotificationRepositoryPort notifications;
    private final AuditHistory audit;
    private final Clock clock;

    @Autowired
    public ExportMyDataHandler(
        AccountDirectory accounts,
        StudentProfiles students,
        ProfessorProfiles professors,
        ExaminationRepositoryPort examinations,
        DegreeChangeHistory degreeChanges,
        CreditRecognitionHistory creditRecognitions,
        ConditionalEnrollments declaredDegrees,
        NotificationRepositoryPort notifications,
        AuditHistory audit
    ) {
        this(accounts, students, professors, examinations, degreeChanges, creditRecognitions, declaredDegrees, notifications, audit, Clock.systemUTC());
    }

    ExportMyDataHandler(
        AccountDirectory accounts,
        StudentProfiles students,
        ProfessorProfiles professors,
        ExaminationRepositoryPort examinations,
        DegreeChangeHistory degreeChanges,
        CreditRecognitionHistory creditRecognitions,
        ConditionalEnrollments declaredDegrees,
        NotificationRepositoryPort notifications,
        AuditHistory audit,
        Clock clock
    ) {
        this.accounts = accounts;
        this.students = students;
        this.professors = professors;
        this.examinations = examinations;
        this.degreeChanges = degreeChanges;
        this.creditRecognitions = creditRecognitions;
        this.declaredDegrees = declaredDegrees;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PersonalDataExport handle(ExportMyDataQuery query) {
        AccountSummary account = accounts.requireByUsername(query.username());

        PersonalDataExport.SignIn signIn = accounts.securityOf(account.id())
            .map((AccountSecurity s) -> new PersonalDataExport.SignIn(
                s.locked(), s.failedLoginAttempts(), s.lastFailedLogin(), s.passwordExpiresOn()))
            .orElse(null);

        PersonalDataExport.Student student = students.findProfile(account.id())
            .map(profile -> new PersonalDataExport.Student(profile.register(), profile.degreeCourse(),
                examinations.findByRegister(new Register(profile.register())).stream()
                    .map(exam -> new PersonalDataExport.Exam(exam.getCourseNameSnapshot(), exam.getGrade(), exam.isWithHonors(), exam.getDate()))
                    .toList()))
            .orElse(null);

        PersonalDataExport.Professor professor = professors.findProfile(account.id())
            .map(profile -> new PersonalDataExport.Professor(profile.professorCode()))
            .orElse(null);

        return new PersonalDataExport(
            clock.instant(),
            new PersonalDataExport.Account(
                account.id().toString(), account.username(), account.firstName(), account.lastName(), account.dob(),
                account.taxCode(), account.phone(), account.street(), account.city(), account.country(), account.zip(),
                account.roles().stream().map(role -> role.name()).collect(Collectors.toCollection(TreeSet::new))),
            signIn,
            student,
            degreeChanges.ofAccount(account.id()),
            creditRecognitions.ofAccount(account.id()),
            declaredDegrees.declaredBy(account.id()).orElse(null),
            professor,
            notifications.findAllByUserId(account.id()).stream()
                .map(n -> new PersonalDataExport.Notification(n.getType(), n.getMessage(), n.getCreatedAt(), n.isRead()))
                .toList(),
            audit.concerning(account.username(), account.id().toString(), ACTIVITY_LIMIT));
    }
}
