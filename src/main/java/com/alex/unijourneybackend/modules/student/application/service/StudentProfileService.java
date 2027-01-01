package com.alex.unijourneybackend.modules.student.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfileSummary;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.student.application.api.CareerTransfers;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeRequiredException;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.service.CareerEnrollmentPolicy;
import com.alex.unijourneybackend.modules.student.domain.service.RegisterGenerator;
import com.alex.unijourneybackend.modules.student.domain.service.StudyPlanConflictOfInterest;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement.RoleRevocation;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Lifecycle of the student profile of an account. Runs in the caller's transaction: the profile
 * and the account's STUDENT role change together.
 */
@Service
public class StudentProfileService implements StudentProfiles, CareerTransfers {

    private static final int MAX_STUDENT_REGISTER_GENERATION_ATTEMPTS = 5;

    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final CourseRepositoryPort coursePort;
    private final CurriculumCatalog curricula;
    private final ProfessorRepositoryPort professorPort;
    private final StudentFactory factory;
    private final RegisterGenerator generator;
    private final AccountManagement accounts;
    private final CareerViewAssembler careers;
    private final EnrollmentPort enrollments;
    private final DegreeDeclarations declarations;
    private final Clock clock;

    public StudentProfileService(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        CourseRepositoryPort coursePort,
        CurriculumCatalog curricula,
        ProfessorRepositoryPort professorPort,
        StudentFactory factory,
        RegisterGenerator generator,
        AccountManagement accounts,
        CareerViewAssembler careers,
        EnrollmentPort enrollments,
        DegreeDeclarations declarations,
        Clock clock
    ) {
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.coursePort = coursePort;
        this.curricula = curricula;
        this.professorPort = professorPort;
        this.factory = factory;
        this.generator = generator;
        this.accounts = accounts;
        this.careers = careers;
        this.enrollments = enrollments;
        this.declarations = declarations;
        this.clock = clock;
    }

    @Override
    @Transactional
    public User addProfile(UserId accountId, String degreeCourseName, String curriculum, String ordering, ExternalDegree declared) {
        Objects.requireNonNull(accountId, "accountId must not be null");
        if (port.findById(accountId).isPresent())
            throw new ProfileExistsException(RoleType.STUDENT.name());

        User account = accounts.grantRole(accountId, RoleType.STUDENT);
        enroll(accountId, degreeCourseName, curriculum, ordering, declared, true);
        return account;
    }

    /**
     * Creates the student profile of {@code accountId} (whose STUDENT role is already granted):
     * register, degree course and the initial study plan ({@link #initialPlan}).
     * A profile removed earlier is revived with its register.
     *
     * @param declared the bachelor's degree of another university, for a master. {@link #requireEntry} asked for it when the
     *                 registration was requested: null here is a request accepted before that rule, which is honoured
     */
    @Transactional
    public Student enroll(UserId accountId, String degreeCourseName, String curriculum, String ordering, ExternalDegree declared) {
        return enroll(accountId, degreeCourseName, curriculum, ordering, declared, declared != null);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireEntry(String degreeCourseName, ExternalDegree declared) {
        if (declared == null && degreeCoursePort.findByName(degreeCourseName).filter(course -> course.getGraduationClass() == DegreeType.MASTER).isPresent())
            throw new ExternalDegreeRequiredException();
    }

    private Student enroll(UserId accountId, String degreeCourseName, String curriculum, String ordering, ExternalDegree declared, boolean checkEntry) {
        DegreeCourse degreeCourse = require(degreeCourseName);
        DegreeCourseId degreeCourseId = Objects.requireNonNull(degreeCourse.getId(), "Degree course id cannot be null");
        StudyPlan plan = initialPlan(degreeCourseId, curriculum, ordering);

        checkConflictOfInterest(accountId, plan.getCourseIds());

        boolean again = port.restoreRemoved(accountId);
        Map<Student, DegreeType> past = careers.degreeTypes(port.findCareers(accountId));
        if (checkEntry) declarations.admit(accountId, degreeCourse.getGraduationClass(), CareerEnrollmentPolicy.degreesHeld(past), declared);
        if (again) {
            Student student = port.findById(accountId)
                .orElseThrow(() -> new IllegalStateException("Restored student profile not found: " + accountId));
            if (student.isActive()) {
                student.reenroll(degreeCourseId, plan);
                port.save(student);
                return student;
            }
            // the restored careers are all closed: the new enrollment is a new career
            CareerEnrollmentPolicy.check(past, degreeCourseId, degreeCourse.getGraduationClass());
        }

        Student student = factory.create(accountId, degreeCourseId, plan, generateUniqueRegister());
        Student created = port.create(Objects.requireNonNull(student, "Created student cannot be null"));
        if (again) enrollments.enrolledAgain(created);
        return created;
    }

    /**
     * A new career of an existing student (a master degree after the bachelor, or a five-year one): new register,
     * study plan and booklet; the previous careers stay as they are.
     */
    @Transactional
    public Student enrollInNewCareer(UserId accountId, String degreeCourseName, String curriculum, String ordering, ExternalDegree declared) {
        Objects.requireNonNull(accountId, "accountId must not be null");
        List<Student> existing = port.findCareers(accountId);
        if (existing.isEmpty())
            throw new StateConflictException("The account has no student profile.");
        DegreeCourse degreeCourse = require(degreeCourseName);
        DegreeCourseId degreeCourseId = Objects.requireNonNull(degreeCourse.getId(), "Degree course id cannot be null");
        Map<Student, DegreeType> past = careers.degreeTypes(existing);
        CareerEnrollmentPolicy.check(past, degreeCourseId, degreeCourse.getGraduationClass());
        declarations.admit(accountId, degreeCourse.getGraduationClass(), CareerEnrollmentPolicy.degreesHeld(past), declared);

        StudyPlan plan = initialPlan(degreeCourseId, curriculum, ordering);
        checkConflictOfInterest(accountId, plan.getCourseIds());

        Student student = factory.create(accountId, degreeCourseId, plan, generateUniqueRegister());
        Student created = port.create(Objects.requireNonNull(student, "Created student cannot be null"));
        enrollments.enrolledAgain(created);
        return created;
    }

    @Override
    @Transactional
    public Student close(UserId account, Register register) {
        port.lockForClosing(register);
        Student career = port.findById(account)
            .filter(current -> current.getRegister().equals(register))
            .orElseThrow(() -> new StateConflictException("This career is closed."));
        career.transferOut(LocalDate.now(clock));
        port.save(career);
        return career;
    }

    @Override
    @Transactional
    public Student start(UserId account, DegreeCourseId destination, String curriculum, String ordering, int entryYear) {
        if (port.findCareers(account).stream().anyMatch(career -> career.hasGraduatedFrom(destination)))
            throw new StateConflictException("The student already holds the degree of this degree course.");
        StudyPlan plan = initialPlan(destination, curriculum, ordering);
        checkConflictOfInterest(account, plan.getCourseIds());
        return port.create(Student.transferredIn(account, generateUniqueRegister(), destination, plan, LocalDate.now(clock), entryYear));
    }

    /** A copy of the chosen curriculum; in a degree course without curricula, all its courses. */
    private StudyPlan initialPlan(DegreeCourseId degreeCourseId, String curriculum, String ordering) {
        return curricula.choose(degreeCourseId, curriculum)
            .map(chosen -> StudyPlan.of(ordering, chosen))
            .orElseGet(() -> new StudyPlan(ordering, coursePort.findCourseIdsByDegreeCourseId(degreeCourseId)));
    }

    /** A professor cannot study the courses they teach. */
    private void checkConflictOfInterest(UserId accountId, Set<CourseId> planCourseIds) {
        Optional<ProfessorCode> ownCode = professorPort.findById(accountId).map(professor -> Objects.requireNonNull(professor).getProfessorCode());
        if (ownCode.isEmpty()) return;
        StudyPlanConflictOfInterest.checkPlan(ownCode, coursePort.findByProfessorCode(ownCode.get()).content().stream()
            .filter(course -> planCourseIds.contains(course.getId()))
            .toList());
    }

    @Override
    @Transactional
    public User removeProfile(UserId accountId) {
        Student student = require(accountId);
        User account = accounts.revokeRole(accountId, RoleType.STUDENT);   // LAST_PROFILE
        port.delete(student);
        return account;
    }

    /** Removes the student profile; if it was the last profile, the account is deleted too. */
    @Transactional
    public RoleRevocation removeProfileOrCloseAccount(UserId accountId) {
        Student student = require(accountId);
        RoleRevocation revocation = accounts.revokeRoleOrClose(accountId, RoleType.STUDENT);
        port.delete(student);
        return revocation;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StudentProfileSummary> findProfile(UserId accountId) {
        return port.findById(accountId).map(student -> new StudentProfileSummary(
            student.getRegister().value(),
            degreeCoursePort.findById(Objects.requireNonNull(student.getDegreeCourseId()))
                .map(degree -> Objects.requireNonNull(degree).getName())
                .orElse(null)));
    }

    private DegreeCourse require(String degreeCourseName) {
        return degreeCoursePort.findByName(Objects.requireNonNull(degreeCourseName, "Degree course cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(degreeCourseName)));
    }

    private Student require(UserId accountId) {
        return port.findById(Objects.requireNonNull(accountId, "accountId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(accountId)));
    }

    private Register generateUniqueRegister() {
        for (int attempt = 0; attempt < MAX_STUDENT_REGISTER_GENERATION_ATTEMPTS; attempt++) {
            Register candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated register cannot be null");
            if (!port.existsByRegister(candidate)) return candidate;
        }
        throw new DataAccessServiceException("Unable to generate a unique student code after multiple attempts.");
    }
}
