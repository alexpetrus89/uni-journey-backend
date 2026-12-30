package com.alex.unijourneybackend.modules.course.domain.model;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.MiurCourseCode;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;

/**
 * A course of a degree course: one item of the study plan and one entry of the booklet.
 * An <em>integrated</em> course is made of {@link CourseModule}s (at least two, whose CFU add up
 * to the course's), each taught and examined by its own professor; the course's professor is then
 * the coordinator.
 */
public final class Course {

    public static final int NAME_MAX_LENGTH = 100;
    public static final int MIN_MODULES = 2;
    public static final int LAST_SEMESTER = 2;

    private final CourseId id;
    private final MiurCourseCode code;
    private String name;
    private CourseType type;
    private Integer cfu;
    private Integer yearOfStudy;
    private CourseActivity activity = CourseActivity.TAUGHT;
    private Integer semester;                      // 1 or 2, null while not known
    private boolean mandatoryCourse;
    private ProfessorCode professorCode;           // facoltativo
    private final DegreeCourseId degreeCourseId;
    private List<CourseModule> modules = List.of();   // empty: a course examined as a whole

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

    /** Rebuilds an integrated course (or a plain one, with no modules) from persistence. */
    public static Course restore(
        CourseId id,
        MiurCourseCode code,
        String name, CourseType type,
        Integer cfu,
        boolean mandatoryCourse,
        Integer yearOfStudy,
        ProfessorCode professorCode,
        DegreeCourseId degreeCourseId,
        List<CourseModule> modules
    ) {
        Course course = restore(id, code, name, type, cfu, mandatoryCourse, yearOfStudy, professorCode, degreeCourseId);
        course.modules = sorted(modules == null ? List.of() : modules);
        return course;
    }

    public CourseId getId() { return id; }
    public MiurCourseCode getCode() { return code; }
    public String getName() { return name; }
    public CourseType getType() { return type; }
    public CourseActivity getActivity() { return activity; }
    public Integer getCfu() { return cfu; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    /** Semester of the lectures (1 or 2), null while not known: see {@link #teachingSemester}. */
    public Integer getSemester() { return semester; }
    public boolean isMandatoryCourse() { return mandatoryCourse; }
    public ProfessorCode getProfessorCode() { return professorCode; }
    public DegreeCourseId getDegreeCourseId() { return degreeCourseId; }
    public List<CourseModule> getModules() { return modules; }

    /**
     * The semester whose lectures prepare the exam of the course or, for an integrated one, of the
     * module: the module's own, else the course's. When nobody said it, the last one of the year, so
     * that an exam never opens before its lectures are over.
     */
    public int teachingSemester(CourseModuleId moduleId) {
        Integer own = moduleId == null ? null : requireModule(moduleId).semester();
        if (own != null) return own;
        return semester != null ? semester : LAST_SEMESTER;
    }

    /** The semester in which all the lectures are over: of an integrated course, those of its last module. */
    public int lastSemester() {
        return modules.stream().mapToInt(module -> teachingSemester(module.id())).max().orElseGet(() -> teachingSemester(null));
    }

    // ----- integrated courses
    public boolean isIntegrated() { return !modules.isEmpty(); }

    public Optional<CourseModule> findModule(CourseModuleId moduleId) {
        return modules.stream().filter(module -> module.id().equals(moduleId)).findFirst();
    }

    public CourseModule requireModule(CourseModuleId moduleId) {
        return findModule(moduleId).orElseThrow(() ->
            new NoSuchElementException("Module '%s' not found in course '%s'.".formatted(moduleId, name)));
    }

    /** True when the professor teaches the course as a whole or one of its modules. */
    public boolean isTaughtBy(ProfessorCode professor) {
        if (professor == null) return false;
        if (isIntegrated()) return modules.stream().anyMatch(module -> module.isTaughtBy(professor)) || professor.equals(professorCode);
        return professor.equals(professorCode);
    }

    /** What the professor examines: the modules they teach, or the whole course when it has none. */
    public List<CourseModule> modulesTaughtBy(ProfessorCode professor) {
        return modules.stream().filter(module -> module.isTaughtBy(professor)).toList();
    }

    /**
     * Splits the course into modules. Their CFU must add up to the course's, their names and
     * positions must be distinct; an empty list makes it a plain course again.
     */
    public void defineModules(List<CourseModule> newModules) {
        Objects.requireNonNull(newModules, "modules must not be null");
        if (newModules.isEmpty()) { this.modules = List.of(); return; }
        Guard.isTrue(newModules.size() >= MIN_MODULES, "an integrated course has at least " + MIN_MODULES + " modules");
        Guard.isTrue(newModules.stream().mapToInt(module -> module.cfu()).sum() == cfu, "the modules' CFU must add up to the course's CFU");
        Guard.isTrue(new HashSet<>(newModules.stream().map(module -> module.position()).toList()).size() == newModules.size(), "module positions must be distinct");
        Guard.isTrue(new HashSet<>(newModules.stream().map(module -> module.name().toLowerCase()).toList()).size() == newModules.size(), "module names must be distinct");
        this.modules = sorted(newModules);
    }

    private static List<CourseModule> sorted(List<CourseModule> modules) {
        return modules.stream().sorted(Comparator.comparingInt(module -> module.position())).toList();
    }

    public void changeName(String name) { this.name = validateName(name); }
    public void changeType(CourseType type) { this.type = Objects.requireNonNull(type, "course type must not be null"); }
    public void changeCfu(Integer cfu) {
        Integer valid = validateCfu(cfu);
        Guard.isTrue(!isIntegrated() || modules.stream().mapToInt(module -> module.cfu()).sum() == valid,
            "the CFU of an integrated course are the sum of its modules' CFU");
        this.cfu = valid;
    }
    public void changeYearOfStudy(Integer yearOfStudy) { this.yearOfStudy = validateYearOfStudy(yearOfStudy); }
    public void changeActivity(CourseActivity activity) {
        this.activity = Objects.requireNonNull(activity, "activity must not be null");
    }

    /** @param semester 1 or 2, null when not known */
    public void changeSemester(Integer semester) { this.semester = validateSemester(semester); }
    public void changeMandatoryCourse(boolean mandatoryCourse) { this.mandatoryCourse = mandatoryCourse; }
    public void assignProfessor(ProfessorCode professorCode) { this.professorCode = professorCode; }   // null = nessun docente

    /** Assigns the professor of one module, null to leave it without; the coordinator does not change. */
    public void assignModuleProfessor(CourseModuleId moduleId, ProfessorCode professorCode) {
        CourseModule target = requireModule(moduleId);
        this.modules = modules.stream()
            .map(module -> module.equals(target) ? target.taughtBy(professorCode) : module)
            .toList();
    }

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

    static Integer validateSemester(Integer semester) {
        Guard.isTrue(semester == null || (semester >= 1 && semester <= LAST_SEMESTER), "semester must be 1 or " + LAST_SEMESTER);
        return semester;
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
            + ", professorCode=" + professorCode + ", degreeCourseId=" + degreeCourseId + ", modules=" + modules.size() + '}';
    }


}