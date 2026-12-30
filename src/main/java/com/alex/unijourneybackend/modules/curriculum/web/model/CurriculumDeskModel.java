package com.alex.unijourneybackend.modules.curriculum.web.model;

import java.time.Instant;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;

/** HAL representation of a professor's desk: {@code create-draft} here, the other actions on each curriculum and draft. */
public class CurriculumDeskModel extends RepresentationModel<CurriculumDeskModel> {

    private final CurriculumDeskView view;
    private final List<PublishedModel> curricula;
    private final List<DraftSummaryModel> drafts;

    public CurriculumDeskModel(CurriculumDeskView view, List<PublishedModel> curricula, List<DraftSummaryModel> drafts) {
        this.view = view;
        this.curricula = List.copyOf(curricula);
        this.drafts = List.copyOf(drafts);
    }

    public String getDegreeCourse() { return view.degreeCourse(); }
    public DegreeType getGraduationClass() { return view.graduationClass(); }
    public int getDuration() { return view.duration(); }
    public List<CurriculumDeskView.Course> getCourses() { return view.courses(); }
    public List<PublishedModel> getCurricula() { return curricula; }
    public List<DraftSummaryModel> getDrafts() { return drafts; }

    /** {@code revise}, and {@code retire} or {@code offer}. */
    public static class PublishedModel extends RepresentationModel<PublishedModel> {

        private final CurriculumDeskView.Published view;

        public PublishedModel(CurriculumDeskView.Published view) {
            this.view = view;
        }

        public String getId() { return view.id(); }
        public String getName() { return view.name(); }
        public String getDescription() { return view.description(); }
        public int getCfu() { return view.cfu(); }
        public boolean isOffered() { return view.offered(); }
        public boolean isHasDraft() { return view.hasDraft(); }
    }

    /** {@code draft}: the whole of it. */
    public static class DraftSummaryModel extends RepresentationModel<DraftSummaryModel> {

        private final CurriculumDeskView.DraftSummary view;

        public DraftSummaryModel(CurriculumDeskView.DraftSummary view) {
            this.view = view;
        }

        public String getId() { return view.id(); }
        public String getName() { return view.name(); }
        public Instant getUpdatedAt() { return view.updatedAt(); }
        public boolean isRevision() { return view.revision(); }
    }
}
