package com.alex.unijourneybackend.modules.course.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;

/**
 * HAL representation of a course and who teaches it. The course and each module carry their own
 * {@code assign-professor} link, and {@code unassign-professor} when they have a professor.
 */
@Relation(itemRelation = "course", collectionRelation = "courses")
public class CourseAssignmentModel extends RepresentationModel<CourseAssignmentModel> {

    private final CourseAssignmentView view;
    private final List<ModuleModel> modules;

    public CourseAssignmentModel(CourseAssignmentView view, List<ModuleModel> modules) {
        this.view = view;
        this.modules = List.copyOf(modules);
    }

    public String getId() { return view.id(); }
    public String getName() { return view.name(); }
    public String getType() { return view.type(); }
    public Integer getCfu() { return view.cfu(); }
    public Integer getYearOfStudy() { return view.yearOfStudy(); }
    public CourseAssignmentView.Professor getProfessor() { return view.professor(); }
    public List<ModuleModel> getModules() { return modules; }

    /** A module of an integrated course. */
    public static class ModuleModel extends RepresentationModel<ModuleModel> {

        private final CourseAssignmentView.Module view;

        public ModuleModel(CourseAssignmentView.Module view) {
            this.view = view;
        }

        public String getId() { return view.id(); }
        public String getName() { return view.name(); }
        public Integer getCfu() { return view.cfu(); }
        public CourseAssignmentView.Professor getProfessor() { return view.professor(); }
    }
}
