package com.alex.unijourneybackend.modules.examination.domain.model;

import java.time.LocalDate;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public final class Examination {

    public static final int MIN_GRADE = 18;
    public static final int MAX_GRADE = 30;
    public static final int COURSE_NAME_SNAPSHOT_MAX_LENGTH = 255;

    private final ExaminationId id;
    private final CourseId courseId;
    private final String courseNameSnapshot;     // snapshot: non cambia se il corso viene rinominato
    private final Register register;             // snapshot della matricola
    private final String studentFirstName;
    private final String studentLastName;
    private int grade;
    private boolean withHonors;
    private final LocalDate date;

    private Examination(
        ExaminationId id,
        CourseId courseId,
        String courseNameSnapshot,
        Register register,
        String studentFirstName,
        String studentLastName,
        int grade,
        boolean withHonors,
        LocalDate date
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
            studentFirstName, studentLastName, grade, withHonors, date);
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
        LocalDate date
    ) {
        return new Examination(id, courseId, courseNameSnapshot, register, studentFirstName, studentLastName, grade, withHonors, date);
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

    @Override public boolean equals(Object o) { return this == o || (o instanceof Examination e && id.equals(e.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() {
        return "Examination{id=" + id + ", register=" + register + ", courseId=" + courseId + ", grade=" + grade
            + ", withHonors=" + withHonors + ", date=" + date + '}';
    }


}