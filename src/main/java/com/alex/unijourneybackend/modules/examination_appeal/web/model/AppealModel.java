package com.alex.unijourneybackend.modules.examination_appeal.web.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealAction;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;

/** HAL representation of an examination appeal; the links depend on who is asking (see AppealModelAssembler). */
@Relation(itemRelation = "appeal", collectionRelation = "appeals")
public class AppealModel extends RepresentationModel<AppealModel> {

    private final Long id;
    private final String courseId;
    private final String course;
    private final String degreeCourse;
    private final Integer courseCfu;
    private final AppealView.Module module;
    private final String professorCode;
    private final String professorFullName;
    private final String description;
    private final LocalDate date;
    private final LocalDate opensOn;
    private final List<AppealView.Student> students;
    private final AppealView view;

    public AppealModel(AppealView view) {
        this.id = view.id();
        this.courseId = view.courseId();
        this.course = view.course();
        this.degreeCourse = view.degreeCourse();
        this.courseCfu = view.courseCfu();
        this.module = view.module();
        this.professorCode = view.professorCode();
        this.professorFullName = view.professorFullName();
        this.description = view.description();
        this.date = view.date();
        this.opensOn = view.opensOn();
        this.students = view.students();
        this.view = view;
    }

    public Long getId() { return id; }
    public String getCourseId() { return courseId; }
    public String getCourse() { return course; }
    public String getDegreeCourse() { return degreeCourse; }
    public Integer getCourseCfu() { return courseCfu; }
    /** The module examined, for an integrated course; absent otherwise. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public AppealView.Module getModule() { return module; }
    public String getProfessorCode() { return professorCode; }
    public String getProfessorFullName() { return professorFullName; }
    public String getDescription() { return description; }
    public LocalDate getDate() { return date; }
    /** First day the student can sit this exam, while it is later than the appeal; absent otherwise. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public LocalDate getOpensOn() { return opensOn; }
    /** Names of the courses the student must pass before booking this exam; absent when there are none. */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public List<String> getMissingPrerequisites() { return view.missingPrerequisites(); }
    public List<AppealView.Student> getStudents() { return students; }

    /**
     * Whether the viewer may perform the action. Not a JSON property: other modules use it to add
     * their own links (see the RepresentationModelProcessor implementations).
     */
    public boolean allows(AppealAction action) { return view.allows(action); }

}
