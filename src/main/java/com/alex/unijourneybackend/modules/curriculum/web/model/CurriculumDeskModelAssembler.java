package com.alex.unijourneybackend.modules.curriculum.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDeskView;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;
import com.alex.unijourneybackend.modules.curriculum.web.controller.CurriculumDeskController;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDeskModel.DraftSummaryModel;
import com.alex.unijourneybackend.modules.curriculum.web.model.CurriculumDeskModel.PublishedModel;

@Component
public class CurriculumDeskModelAssembler {

    public CurriculumDeskModel toModel(CurriculumDeskView view) {
        CurriculumDeskModel model = new CurriculumDeskModel(view,
            view.curricula().stream().map(CurriculumDeskModelAssembler::toModel).toList(),
            view.drafts().stream().map(draft -> new DraftSummaryModel(draft)
                .add(linkTo(methodOn(CurriculumDeskController.class).getDraft(UUID.fromString(draft.id()), null)).withRel(Rels.DRAFT))).toList());
        model.add(linkTo(methodOn(CurriculumDeskController.class).getDesk(view.degreeCourse(), null)).withSelfRel());
        model.add(linkTo(methodOn(CurriculumDeskController.class).createDraft(null, null)).withRel(Rels.CREATE_DRAFT));
        return model;
    }

    public CurriculumDraftModel toModel(CurriculumDraftView view) {
        UUID id = UUID.fromString(view.id());
        CurriculumDraftModel model = new CurriculumDraftModel(view);
        model.add(linkTo(methodOn(CurriculumDeskController.class).getDraft(id, null)).withSelfRel());
        model.add(linkTo(methodOn(CurriculumDeskController.class).saveDraft(id, null, null)).withRel(Rels.SAVE));
        model.add(linkTo(methodOn(CurriculumDeskController.class).discardDraft(id, null)).withRel(Rels.DELETE));
        if (view.publishable()) model.add(linkTo(methodOn(CurriculumDeskController.class).publish(id, null, null)).withRel(Rels.PUBLISH));
        return model;
    }

    private static PublishedModel toModel(CurriculumDeskView.Published view) {
        UUID id = UUID.fromString(view.id());
        PublishedModel model = new PublishedModel(view);
        model.add(linkTo(methodOn(CurriculumDeskController.class).revise(id, null)).withRel(Rels.REVISE));
        if (view.withdrawable()) model.add(linkTo(methodOn(CurriculumDeskController.class).withdraw(id, null)).withRel(Rels.RETIRE));
        if (!view.offered()) model.add(linkTo(methodOn(CurriculumDeskController.class).offerAgain(id, null)).withRel(Rels.OFFER));
        return model;
    }
}
