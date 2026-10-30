package com.alex.unijourneybackend.modules.course.domain.model;

import java.util.Objects;

import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.MiurCourseCode;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.study.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.study.domain.enums.MiurAcronymType;

public final class Course {

    public static final int NAME_MAX_LENGTH = 100;

    private final CourseId id;
    private final MiurCourseCode code;
    private String name;
    private CourseType type;
    private Integer cfu;
    private Integer yearOfStudy;
    private boolean mandatoryCourse;
    private ProfessorCode professorCode;           // facoltativo
    private final DegreeCourseId degreeCourseId;

    // Creazione
    public Course(
        MiurAcronymType acronym,
        String name,
        CourseType type,
        Integer cfu,
        boolean mandatoryCourse,
        Integer yearOfStudy,
        ProfessorCode professorCode,
        DegreeCourseId degreeCourseId
    ) {
        this.id = CourseId.newId();
        this.code = MiurCourseCode.generate(Objects.requireNonNull(acronym, "miur course code must not be null"));
        this.name = validateName(name);
        this.type = Objects.requireNonNull(type, "course type must not be null");
        this.cfu = validateCfu(cfu);
        this.yearOfStudy = validateYearOfStudy(yearOfStudy);
        this.mandatoryCourse = mandatoryCourse;
        this.professorCode = professorCode;
        this.degreeCourseId = Objects.requireNonNull(degreeCourseId, "degreeCourseId must not be null");
    }

    private Course(
        CourseId id,
        MiurCourseCode code,
        String name,
        CourseType type,
        Integer cfu,
        boolean mandatoryCourse,
        Integer yearOfStudy,
        ProfessorCode professorCode,
        DegreeCourseId degreeCourseId
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.cfu = cfu;
        this.mandatoryCourse = mandatoryCourse;
        this.yearOfStudy = yearOfStudy;
        this.professorCode = professorCode;
        this.degreeCourseId = degreeCourseId;
    }

    // Ricostruzione dalla persistenza
    public static Course restore(
        CourseId id,
        MiurCourseCode code,
        String name, CourseType type,
        Integer cfu,
        boolean mandatoryCourse,
        Integer yearOfStudy,
        ProfessorCode professorCode,
        DegreeCourseId degreeCourseId
    ) {
        return new Course(id, code, name, type, cfu, mandatoryCourse, yearOfStudy, professorCode, degreeCourseId);
    }

    public CourseId getId() { return id; }
    public MiurCourseCode getCode() { return code; }
    public String getName() { return name; }
    public CourseType getType() { return type; }
    public Integer getCfu() { return cfu; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public boolean isMandatoryCourse() { return mandatoryCourse; }
    public ProfessorCode getProfessorCode() { return professorCode; }
    public DegreeCourseId getDegreeCourseId() { return degreeCourseId; }

    public void changeName(String name) { this.name = validateName(name); }
    public void changeType(CourseType type) { this.type = Objects.requireNonNull(type, "course type must not be null"); }
    public void changeCfu(Integer cfu) { this.cfu = validateCfu(cfu); }
    public void changeYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = validateYearOfStudy(yearOfStudy); }
    public void changeMandatoryCourse(boolean mandatoryCourse) { this.mandatoryCourse = mandatoryCourse; }
    public void assignProfessor(ProfessorCode professorCode) { this.professorCode = professorCode; }   // null = nessun docente

    private static String validateName(String name) {
        Guard.hasText(name, "name must not be blank");
        String trimmed = name.trim();
        Guard.isTrue(trimmed.length() <= NAME_MAX_LENGTH, "name must be at most " + NAME_MAX_LENGTH + " characters");
        return trimmed;
    }

    private static Integer validateCfu(Integer cfu) {
        Objects.requireNonNull(cfu, "cfu must not be null");
        Guard.isTrue(cfu > 0, "cfu must be positive");
        return cfu;
    }

    private static Integer validateYearOfStudy(Integer yearOfStudy) {
        Objects.requireNonNull(yearOfStudy, "yearOfStudy must not be null");
        Guard.isTrue(yearOfStudy > 0, "yearOfStudy must be positive");
        return yearOfStudy;
    }

    @Override public boolean equals(Object o) { return this == o || (o instanceof Course other && id.equals(other.id)); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() {
        return "Course{id=" + id + ", code=" + code + ", name='" + name + "', type=" + type + ", cfu=" + cfu
            + ", yearOfStudy=" + yearOfStudy + ", mandatoryCourse=" + mandatoryCourse
            + ", professorCode=" + professorCode + ", degreeCourseId=" + degreeCourseId + '}';
    }


}