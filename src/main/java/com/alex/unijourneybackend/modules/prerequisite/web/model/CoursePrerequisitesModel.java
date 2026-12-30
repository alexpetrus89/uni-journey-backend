package com.alex.unijourneybackend.modules.prerequisite.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;

/**
 * HAL representation of a course and its prerequisites. Each prerequisite carries the {@code remove-prerequisite} link, each
 * candidate the {@code add-prerequisite} one.
 */
@Relation(itemRelation = "course", collectionRelation = "courses")
public class CoursePrerequisitesModel extends RepresentationModel<CoursePrerequisitesModel> {

    private final CoursePrerequisitesView view;
    private final List<ItemModel> prerequisites;
    private final List<ItemModel> candidates;

    public CoursePrerequisitesModel(CoursePrerequisitesView view, List<ItemModel> prerequisites, List<ItemModel> candidates) {
        this.view = view;
        this.prerequisites = List.copyOf(prerequisites);
        this.candidates = List.copyOf(candidates);
    }

    public String getId() { return view.id(); }
    public String getName() { return view.name(); }
    public Integer getCfu() { return view.cfu(); }
    public Integer getYearOfStudy() { return view.yearOfStudy(); }
    public int getSemester() { return view.semester(); }
    public List<ItemModel> getPrerequisites() { return prerequisites; }
    public List<ItemModel> getCandidates() { return candidates; }

    /** Another course of the same degree course. */
    public static class ItemModel extends RepresentationModel<ItemModel> {

        private final CoursePrerequisitesView.Item view;

        public ItemModel(CoursePrerequisitesView.Item view) {
            this.view = view;
        }

        public String getId() { return view.id(); }
        public String getName() { return view.name(); }
        public Integer getYearOfStudy() { return view.yearOfStudy(); }
        public int getSemester() { return view.semester(); }
    }
}
