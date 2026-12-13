package com.alex.unijourneybackend.modules.course.application.readmodel;

/**
 * What the authenticated professor examines: a course, or one module of an integrated course.
 *
 * @param cfu        the CFU of what is examined (the module's, for a module)
 * @param moduleId   the module, null for a course examined as a whole
 * @param moduleName the module's name, null for a course examined as a whole
 * @param courseCfu  the CFU of the whole course
 */
public record TeachingCourseView(
    String id,
    String name,
    Integer cfu,
    Integer yearOfStudy,
    String degreeCourseName,
    String moduleId,
    String moduleName,
    Integer courseCfu
) {

    public TeachingCourseView(String id, String name, Integer cfu, Integer yearOfStudy, String degreeCourseName) {
        this(id, name, cfu, yearOfStudy, degreeCourseName, null, null, cfu);
    }
}
