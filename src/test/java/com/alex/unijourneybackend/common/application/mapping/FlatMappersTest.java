package com.alex.unijourneybackend.common.application.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.admin.web.dto.NewAdminRequest;
import com.alex.unijourneybackend.modules.admin.application.mapper.AdminMapperImpl;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.admin.web.mapper.AdminRegistrationMapperImpl;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.notification.domain.model.Notification;
import com.alex.unijourneybackend.modules.notification.web.dto.NotificationDto;
import com.alex.unijourneybackend.modules.notification.web.mapper.NotificationDtoMapperImpl;
import com.alex.unijourneybackend.modules.professor.application.mapper.ProfessorMapperImpl;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.web.mapper.ProfessorRegistrationMapperImpl;
import com.alex.unijourneybackend.modules.student.application.mapper.StudentMapperImpl;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapperImpl;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.web.dto.request.StaffAccountRequest;

/**
 * The MapStruct mappers match fields by name: every field gets a different value here, so a
 * swapped or forgotten field (e.g. firstName/lastName, street/city) shows up.
 */
class FlatMappersTest {

    private static final LocalDate DOB = LocalDate.of(2001, 2, 3);
    private static final UUID PROFILE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final RegistrationRequest REQUEST = new RegistrationRequest(
        "user@example.com", "pw-1", "pw-2", "First", "Last", DOB, "TAXCODE", "Street", "City",
        "IT", "00100", "+39000", RoleType.STUDENT, "DEGREE", "CURRICULUM", "ORD270", "INVITE",
        new ExternalDegreeRequest("Université de Lyon", "Licence", "FR", DOB, "14/20"));

    private static final StaffAccountRequest STAFF_REQUEST = new StaffAccountRequest(
        "user@example.com", "First", "Last", DOB, "TAXCODE", "Street", "City", "IT", "00100", "+39000");

    private static final AccountSummary ACCOUNT = new AccountSummary(
        new UserId(UUID.randomUUID()), "user@example.com", "First", "Last", DOB, 25, "TAXCODE", "+39000",
        "Street", "City", "IT", "00100", Set.of(RoleType.STUDENT));

    @Test
    void registrationRequestToTheStudentAndInvitedProfessorCommands() {
        var student = new StudentRegistrationMapperImpl().toCommand(REQUEST);
        assertThat(student).extracting("username", "password", "confirm", "firstName", "lastName", "dob", "taxCode",
                "street", "city", "country", "zip", "phone", "degreeCourse", "curriculum", "ordering")
            .containsExactly("user@example.com", "pw-1", "pw-2", "First", "Last", DOB, "TAXCODE",
                "Street", "City", "IT", "00100", "+39000", "DEGREE", "CURRICULUM", "ORD270");

        var invited = new ProfessorRegistrationMapperImpl().toInvitedCommand(REQUEST);
        assertThat(invited.invitationCode()).isEqualTo("INVITE");
        assertThat(invited.registration()).extracting("username", "password", "confirm", "firstName", "lastName", "dob",
                "taxCode", "street", "city", "country", "zip", "phone")
            .containsExactly("user@example.com", "pw-1", "pw-2", "First", "Last", DOB, "TAXCODE",
                "Street", "City", "IT", "00100", "+39000");
    }

    @Test
    void staffAccountRequestToTheAdminAndProfessorCommands() {
        var admin = new AdminRegistrationMapperImpl().toCommand(
            new NewAdminRequest(STAFF_REQUEST, Set.of(AdminPermission.STUDENTS, AdminPermission.AUDIT_LOG)));
        assertThat(admin).extracting("username", "firstName", "lastName", "dob", "taxCode",
                "street", "city", "country", "zip", "phone", "permissions")
            .containsExactly("user@example.com", "First", "Last", DOB, "TAXCODE",
                "Street", "City", "IT", "00100", "+39000", Set.of(AdminPermission.STUDENTS, AdminPermission.AUDIT_LOG));

        var professor = new ProfessorRegistrationMapperImpl().toCommand(STAFF_REQUEST);
        assertThat(professor).extracting("username", "firstName", "lastName", "dob", "taxCode",
                "street", "city", "country", "zip", "phone")
            .containsExactly("user@example.com", "First", "Last", DOB, "TAXCODE",
                "Street", "City", "IT", "00100", "+39000");
    }

    @Test
    void adminView() {
        Admin admin = mock(Admin.class);
        when(admin.getId()).thenReturn(new UserId(PROFILE_ID));
        when(admin.getAdminCode()).thenReturn(new AdminCode("ADM12345678"));
        when(admin.getPermissions()).thenReturn(Set.of(AdminPermission.SERVER));

        AdminView view = new AdminMapperImpl().toResponse(admin, ACCOUNT);

        assertThat(view).isEqualTo(new AdminView(PROFILE_ID.toString(), "user@example.com", "ADMIN", "First", "Last",
            DOB, 25, "TAXCODE", "+39000", "ADM12345678", "Street", "City", "IT", "00100",
            false, Set.of(AdminPermission.SERVER)));
    }

    @Test
    void professorView() {
        Professor professor = mock(Professor.class);
        when(professor.getId()).thenReturn(new UserId(PROFILE_ID));
        when(professor.getProfessorCode()).thenReturn(new ProfessorCode("PRF12345"));

        ProfessorView view = new ProfessorMapperImpl().toResponse(professor, ACCOUNT);

        assertThat(view).isEqualTo(new ProfessorView(PROFILE_ID.toString(), "user@example.com", "First", "Last",
            DOB, 25, "TAXCODE", "+39000", "PRF12345", "Street", "City", "IT", "00100"));
    }

    @Test
    void studentViewWithAndWithoutDegreeCourse() {
        Student student = mock(Student.class);
        when(student.getId()).thenReturn(new UserId(PROFILE_ID));
        when(student.getRegister()).thenReturn(new Register("100001"));
        UUID degreeId = UUID.randomUUID();
        DegreeCourse degree = mock(DegreeCourse.class);
        when(degree.getId()).thenReturn(new DegreeCourseId(degreeId));
        when(degree.getName()).thenReturn("INGEGNERIA");
        when(degree.getGraduationClass()).thenReturn(DegreeType.MASTER);
        when(degree.getDuration()).thenReturn(2);
        StudyPlanView plan = new StudyPlanView("ORD270", null, List.of(), List.of());
        StudentMapperImpl mapper = new StudentMapperImpl();

        StudentView view = mapper.toResponse(student, ACCOUNT, degree, plan, null, Set.of());

        assertThat(view).isEqualTo(new StudentView(PROFILE_ID.toString(), "user@example.com", "First", "Last",
            DOB, 25, "TAXCODE", "+39000", "100001", "Street", "City", "IT", "00100",
            new StudentView.DegreeCourse(degreeId.toString(), "INGEGNERIA", "MASTER", 2), plan, null, Set.of()));
        assertThat(mapper.toResponse(student, ACCOUNT, null, plan, null, Set.of()).degreeCourse()).isNull();
    }

    @Test
    void notificationDto() {
        Notification notification = mock(Notification.class);
        LocalDateTime created = LocalDateTime.of(2026, 12, 1, 10, 0);
        LocalDateTime expires = created.plusDays(7);
        when(notification.getId()).thenReturn(42L);
        when(notification.getType()).thenReturn("EXAM_OUTCOME");
        when(notification.getMessage()).thenReturn("text");
        when(notification.getCreatedAt()).thenReturn(created);
        when(notification.getExpiresAt()).thenReturn(expires);
        when(notification.isRead()).thenReturn(true);

        assertThat(new NotificationDtoMapperImpl().toDto(notification))
            .isEqualTo(new NotificationDto(42L, "EXAM_OUTCOME", "text", created, expires, true));
    }
}
