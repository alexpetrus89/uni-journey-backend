package com.alex.unijourneybackend.modules.examination_appeal.application.readmodel;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.MissingPrerequisites;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * Builds {@link AppealView}s: courses, professors and degree courses are looked up with one
 * query each per response, however many the appeals, and the allowed actions are derived from the domain rules for the given viewer.
 */
@Component
public class AppealViewAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final ProfessorRepositoryPort professorPort;
    private final StudentRepositoryPort studentPort;
    private final AccountDirectory accounts;
    private final ExamAccess access;
    private final MissingPrerequisites prerequisites;
    private final ConditionalEnrollments conditional;

    public AppealViewAssembler(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        ProfessorRepositoryPort professorPort,
        StudentRepositoryPort studentPort,
        AccountDirectory accounts,
        ExamAccess access,
        MissingPrerequisites prerequisites,
        ConditionalEnrollments conditional
    ) {
        this.prerequisites = prerequisites;
        this.conditional = conditional;
        this.access = access;
        this.accounts = accounts;
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.professorPort = professorPort;
        this.studentPort = studentPort;
    }

    /** Appeals as seen by a student: book / cancel-booking according to the enrollment, access, prerequisites, dates and bookings. */
    public List<AppealView> forStudent(Collection<ExaminationAppeal> appeals, Student student, LocalDate today) {
        Objects.requireNonNull(student, "student must not be null");
        Lookups lookups = new Lookups(appeals);
        Map<CourseId, List<String>> waitingFor = prerequisites.of(student, lookups.courses.keySet());
        boolean verified = !conditional.isConditional(student.getId());
        return appeals
            .stream()
            .map(a -> {
                LocalDate opensOn = access.opensOn(student, lookups.course(a.getCourseId()), a.getModuleId());
                boolean open = !a.getDate().isBefore(opensOn);
                // a booking made before the prerequisite was introduced stays
                List<String> missing = a.isBookedBy(student.getRegister()) ? List.of() : waitingFor.getOrDefault(a.getCourseId(), List.of());
                return build(a, lookups, open ? null : opensOn, missing, List.of(),
                    studentActions(a, student.getRegister(), verified && open && missing.isEmpty(), today));
            })
            .toList();
    }

    public AppealView forStudent(ExaminationAppeal appeal, Student student, LocalDate today) {
        return forStudent(List.of(appeal), student, today).get(0);
    }

    /** Appeals as seen by the professor who manages them: booked students, delete / record outcomes. */
    public List<AppealView> forProfessor(Collection<ExaminationAppeal> appeals, LocalDate today) {
        Lookups lookups = new Lookups(appeals);
        Map<Register, AccountSummary> students = studentsOf(appeals);
        return appeals
            .stream()
            .map(a -> build(a, lookups, null, List.of(), bookedStudents(a, students), professorActions(a, today)))
            .toList();
    }

    public AppealView forProfessor(ExaminationAppeal appeal, LocalDate today) {
        return forProfessor(List.of(appeal), today).get(0);
    }

    /** Appeals embedded in another resource (e.g. an outcome): data only, no actions. */
    public List<AppealView> plain(Collection<ExaminationAppeal> appeals) {
        Lookups lookups = new Lookups(appeals);
        return appeals.stream().map(a -> build(a, lookups, null, List.of(), List.of(), Set.of())).toList();
    }

    // ----- rules -> actions
    private static Set<AppealAction> studentActions(ExaminationAppeal appeal, Register student, boolean open, LocalDate today) {
        Set<AppealAction> actions = EnumSet.noneOf(AppealAction.class);
        boolean booked = appeal.isBookedBy(student);
        if (!booked && open && appeal.isBookable(today)) actions.add(AppealAction.BOOK);
        if (booked && appeal.isCancellable(today)) actions.add(AppealAction.CANCEL_BOOKING);
        return actions;
    }

    private static Set<AppealAction> professorActions(ExaminationAppeal appeal, LocalDate today) {
        Set<AppealAction> actions = EnumSet.noneOf(AppealAction.class);
        if (!appeal.hasBookings()) actions.add(AppealAction.DELETE);
        if (appeal.hasBookings() && appeal.isGradable(today)) actions.add(AppealAction.RECORD_OUTCOMES);
        return actions;
    }

    // ----- building
    private AppealView build(ExaminationAppeal appeal, Lookups lookups, LocalDate opensOn, List<String> missing,
                             List<AppealView.Student> students, Set<AppealAction> actions) {
        Course course = lookups.course(appeal.getCourseId());
        return new AppealView(
            appeal.getId(),
            appeal.getCourseId().id().toString(),
            course.getName(),
            lookups.degreeCourseName(course.getDegreeCourseId()),
            course.getCfu(),
            appeal.getModuleId() == null ? null : course.findModule(appeal.getModuleId())
                .map(module -> new AppealView.Module(module.id().toString(), module.name(), module.cfu()))
                .orElse(null),
            appeal.getProfessorCode().value(),
            lookups.professorFullName(appeal.getProfessorCode()),
            appeal.getDescription(),
            appeal.getDate(),
            opensOn,
            missing,
            students,
            actions
        );
    }

    /** The account (names) of each booked student, by register. */
    private Map<Register, AccountSummary> studentsOf(Collection<ExaminationAppeal> appeals) {
        Set<Register> registers = appeals.stream()
            .flatMap(a -> a.getRegisters().stream())
            .collect(Collectors.toSet());
        if (registers.isEmpty()) return Map.of();
        List<Student> students = studentPort.findByRegisters(registers);
        Map<UserId, AccountSummary> byAccount = accounts.findAllById(students.stream().map(booker -> Objects.requireNonNull(booker).getId()).toList());
        return students.stream()
            .filter(student -> byAccount.containsKey(student.getId()))
            .collect(Collectors.toMap(booker -> Objects.requireNonNull(booker).getRegister(), student -> byAccount.get(student.getId()), (a, b) -> a));
    }

    private static List<AppealView.Student> bookedStudents(ExaminationAppeal appeal, Map<Register, AccountSummary> students) {
        return appeal
            .getRegisters()
            .stream()
            .sorted(Comparator.comparing(r -> r.value())) // NOSONAR java:S1612
            .map(r -> {
                AccountSummary s = students.get(r);
                return new AppealView.Student(r.value(), s != null ? s.firstName() : null, s != null ? s.lastName() : null);
            })
            .toList();
    }

    /** What the appeals of one response refer to, loaded in blocks: a query per appeal would make long lists slow. */
    private final class Lookups {
        private final Map<CourseId, Course> courses;
        private final Map<ProfessorCode, String> professorNames;
        private final Map<DegreeCourseId, String> degreeNames = new HashMap<>();   // few: usually the student's only

        Lookups(Collection<ExaminationAppeal> appeals) {
            courses = coursePort.findAllByIds(appeals.stream().map(ExaminationAppeal::getCourseId).collect(Collectors.toSet()));
            professorNames = namesOf(appeals.stream().map(ExaminationAppeal::getProfessorCode).collect(Collectors.toSet()));
        }

        private Map<ProfessorCode, String> namesOf(Set<ProfessorCode> codes) {
            Map<ProfessorCode, Professor> professors = professorPort.findAllByProfessorCodes(codes);
            Map<UserId, AccountSummary> byId = accounts.findAllById(professors.values().stream().map(Professor::getId).toList());
            Map<ProfessorCode, String> names = new HashMap<>();
            professors.forEach((code, professor) -> {
                AccountSummary account = byId.get(professor.getId());
                if (account != null) names.put(code, account.firstName() + " " + account.lastName());
            });
            return names;
        }

        Course course(CourseId id) {
            Course course = courses.get(id);
            if (course == null) throw new IllegalStateException("Course not found: " + id);
            return course;
        }

        String degreeCourseName(DegreeCourseId id) {
            return degreeNames
                .computeIfAbsent(id, i -> degreeCoursePort
                    .findById(Objects.requireNonNull(i, "Id cannot be null"))
                    .map(degreeCourse -> degreeCourse.getName()) // NOSONAR java:S1612
                    .orElse(null));
        }

        /** Null when the professor's profile or account no longer exists. */
        String professorFullName(ProfessorCode code) { return professorNames.get(code); }
    }


}
