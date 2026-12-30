package com.alex.unijourneybackend.modules.examination.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public final class Examination {

    public static final int MIN_GRADE = 18;
    public static final int MAX_GRADE = 30;
    public static final int COURSE_NAME_SNAPSHOT_MAX_LENGTH = 255;
    public static final int RECOGNIZED_FROM_MAX_LENGTH = 1000;

    private final ExaminationId id;
    private final CourseId courseId;
    private final String courseNameSnapshot;     // snapshot: non cambia se il corso viene rinominato
    private final Register register;             // snapshot della matricola
    private final String studentFirstName;
    private final String studentLastName;
    private int grade;
    private boolean withHonors;
    private final LocalDate date;
    private final String recognizedFrom;         // esami di un'altra carriera da cui deriva, null se sostenuto qui

    private Examination(
        ExaminationId id,
        CourseId courseId,
        String courseNameSnapshot,
        Register register,
        String studentFirstName,
        String studentLastName,
        int grade,
        boolean withHonors,
        LocalDate date,
        String recognizedFrom
    ) {
        this.id = id;
        this.courseId = courseId;
        this.courseNameSnapshot = courseNameSnapshot;
        this.register = register;
        this.studentFirstName = studentFirstName;
        this.studentLastName = studentLastName;
        this.grade = grade;
        this.withHonors = withHonors;
        this.date = date;
        this.recognizedFrom = recognizedFrom;
    }

    /**
     * Registra un esame sul libretto, congelando i dati di corso e studente (nome e cognome
     * vengono dall'account dello studente).
     */
    public static Examination of(
        Course course, Register register, String studentFirstName, String studentLastName,
        int grade, boolean withHonors, LocalDate date
    ) {
        Objects.requireNonNull(course, "course must not be null");
        Objects.requireNonNull(register, "register must not be null");
        Objects.requireNonNull(date, "date must not be null");
        validateGrade(grade, withHonors);
        return new Examination(ExaminationId.newId(), course.getId(), course.getName(), register,
            studentFirstName, studentLastName, grade, withHonors, date, null);
    }

    /**
     * A course that counts as passed because of exams of another career of the same student.
     *
     * @param recognizedFrom names of those exams, cut to {@link #RECOGNIZED_FROM_MAX_LENGTH} characters
     */
    public static Examination recognized(
        Course course, Register register, String studentFirstName, String studentLastName,
        int grade, boolean withHonors, LocalDate date, String recognizedFrom
    ) {
        Guard.isTrue(recognizedFrom != null && !recognizedFrom.isBlank(), "A recognised exam names the ones it comes from");
        Examination entry = of(course, register, studentFirstName, studentLastName, grade, withHonors, date);
        String origin = recognizedFrom.length() <= RECOGNIZED_FROM_MAX_LENGTH
            ? recognizedFrom
            : recognizedFrom.substring(0, RECOGNIZED_FROM_MAX_LENGTH - 1) + "…";
        return new Examination(entry.id, entry.courseId, entry.courseNameSnapshot, register,
            studentFirstName, studentLastName, grade, withHonors, date, origin);
    }

    /**
     * Records an integrated course from the results of its modules (one per module, same student):
     * grade = CFU-weighted mean rounded half up, honours only when every module has them, date
     * of the last module. See {@link IntegratedExamProgress#record}.
     */
    static Examination ofModules(
        Course course, Register register, String studentFirstName, String studentLastName, Collection<ModuleResult> results
    ) {
        Objects.requireNonNull(course, "course must not be null");
        Objects.requireNonNull(register, "register must not be null");
        Guard.isTrue(course.isIntegrated(), "Only an integrated course is recorded from its modules");
        Guard.isTrue(results.size() == course.getModules().size()
            && results.stream().map(r -> r.getModuleId()).distinct().count() == results.size()
            && results.stream().allMatch(r -> course.findModule(r.getModuleId()).isPresent()),
            "One result per module of the course is needed");

        int totalCfu = results.stream().mapToInt(r -> r.getCfu()).sum();
        int weighted = results.stream().mapToInt(r -> r.getGrade() * r.getCfu()).sum();
        int grade = BigDecimal.valueOf(weighted).divide(BigDecimal.valueOf(totalCfu), 0, RoundingMode.HALF_UP).intValue();
        boolean honors = results.stream().allMatch(r -> r.isWithHonors());
        LocalDate date = results.stream().map(r -> r.getDate()).max(Comparator.naturalOrder()).orElseThrow();
        return of(course, register, studentFirstName, studentLastName, grade, honors, date);
    }

    public static Examination restore(
        ExaminationId id,
        CourseId courseId,
        String courseNameSnapshot,
        Register register,
        String studentFirstName,
        String studentLastName,
        int grade,
        boolean withHonors,
        LocalDate date,
        String recognizedFrom
    ) {
        return new Examination(id, courseId, courseNameSnapshot, register, studentFirstName, studentLastName, grade, withHonors, date, recognizedFrom);
    }

    /** Correzione di una voce già registrata: voto e lode cambiano sempre insieme. */
    public void correctGrade(int grade, boolean withHonors) {
        validateGrade(grade, withHonors);
        this.grade = grade;
        this.withHonors = withHonors;
    }

    private static void validateGrade(int grade, boolean withHonors) {
        Guard.isTrue(grade >= MIN_GRADE && grade <= MAX_GRADE, "Grade must be between 18 and 30");
        Guard.isTrue(!withHonors || grade == MAX_GRADE, "Honors can only be awarded with the maximum grade");
    }

    public ExaminationId getId() { return id; }
    public CourseId getCourseId() { return courseId; }
    public String getCourseNameSnapshot() { return courseNameSnapshot; }
    public Register getRegister() { return register; }
    public String getStudentFirstName() { return studentFirstName; }
    public String getStudentLastName() { return studentLastName; }
    public int getGrade() { return grade; }
    public boolean isWithHonors() { return withHonors; }
    public LocalDate getDate() { return date; }
    /** The exams of the career left that this entry was recognised from; empty for an exam passed in this career. */
    public Optional<String> getRecognizedFrom() { return Optional.ofNullable(recognizedFrom); }

    @Override public boolean equals(Object o) { return this == o || (o instanceof Examination e && id.equals(e.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() {
        return "Examination{id=" + id + ", register=" + register + ", courseId=" + courseId + ", grade=" + grade
            + ", withHonors=" + withHonors + ", date=" + date + '}';
    }


}