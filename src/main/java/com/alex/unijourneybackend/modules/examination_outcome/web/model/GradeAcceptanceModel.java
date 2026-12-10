package com.alex.unijourneybackend.modules.examination_outcome.web.model;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.examination.web.model.BookletEntryModel;
import com.alex.unijourneybackend.modules.examination.web.model.PartialExamModel;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.GradeAcceptanceView;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Result of accepting a grade: {@code recorded} with the new booklet {@code entry}, or, for a
 * module of an integrated course still missing other modules, the course in progress ({@code partial}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class GradeAcceptanceModel extends RepresentationModel<GradeAcceptanceModel> {

    private final boolean recorded;
    private final BookletEntryModel entry;
    private final PartialExamModel partial;

    public GradeAcceptanceModel(GradeAcceptanceView view) {
        this.recorded = view.isRecorded();
        this.entry = view.entry() == null ? null : new BookletEntryModel(view.entry());
        this.partial = view.partial() == null ? null : new PartialExamModel(view.partial());
    }

    public boolean isRecorded() { return recorded; }
    public BookletEntryModel getEntry() { return entry; }
    public PartialExamModel getPartial() { return partial; }
}
