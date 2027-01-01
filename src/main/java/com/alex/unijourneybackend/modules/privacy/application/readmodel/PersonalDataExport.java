package com.alex.unijourneybackend.modules.privacy.application.readmodel;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.alex.unijourneybackend.modules.audit.application.readmodel.AuditEntryView;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.CreditRecognitionHistory;
import com.alex.unijourneybackend.modules.degree_change.application.api.DegreeChangeHistory;
import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;

/** Everything held about one account, as downloaded by its owner. */
public record PersonalDataExport(
    Instant exportedAt,
    Account account,
    SignIn signIn,
    Student student,
    List<DegreeChangeHistory.Entry> degreeChanges,
    List<CreditRecognitionHistory.Entry> creditRecognitions,
    ExternalDegreeView externalDegree,
    Professor professor,
    List<Notification> notifications,
    List<AuditEntryView> activity
) {

    public record Account(
        String id, String username, String firstName, String lastName, LocalDate dateOfBirth, String taxCode,
        String phone, String street, String city, String country, String zipCode, Set<String> roles
    ) {}

    public record SignIn(boolean locked, int failedSignInsInARow, Instant lastFailedSignIn, LocalDate passwordValidUntil) {}

    public record Student(String register, String degreeCourse, List<Exam> booklet) {}

    public record Exam(String course, int grade, boolean withHonors, LocalDate date) {}

    public record Professor(String professorCode) {}

    public record Notification(String type, String message, LocalDateTime createdAt, boolean read) {}
}
