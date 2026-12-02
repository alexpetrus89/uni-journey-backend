package com.alex.unijourneybackend.modules.examination_outcome.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModelAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeAction;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;
import com.alex.unijourneybackend.modules.examination_outcome.web.controller.ExaminationOutcomeController;
import com.alex.unijourneybackend.modules.examination_outcome.web.controller.GradeAcceptanceController;
import com.alex.unijourneybackend.modules.examination_outcome.web.controller.ProfessorOutcomeController;

/** Turns outcome read models into HAL models: each allowed {@link OutcomeAction} becomes a link. */
@Component
public class OutcomeModelAssembler {

    private final AppealModelAssembler appealAssembler;

    public OutcomeModelAssembler(AppealModelAssembler appealAssembler) {
        this.appealAssembler = appealAssembler;
    }

    /** Outcome as seen by its student. */
    public OutcomeModel toModel(OutcomeView view) {
        OutcomeModel model = new OutcomeModel(view, appealAssembler.toPlainModel(view.appeal()));
        model.add(linkTo(methodOn(ExaminationOutcomeController.class).getOutcome(null, view.id())).withSelfRel());
        if (view.allows(OutcomeAction.ACCEPT))
            model.add(linkTo(methodOn(GradeAcceptanceController.class).acceptGrade(null, view.id())).withRel(Rels.ACCEPT));
        if (view.allows(OutcomeAction.RESOLVE))
            model.add(linkTo(methodOn(ExaminationOutcomeController.class).resolveOutcome(null, view.id(), null)).withRel(Rels.RESOLVE));
        return model;
    }

    /** Report row as seen by the professor. */
    public AppealOutcomeRowModel toModel(AppealOutcomeRow row) {
        AppealOutcomeRowModel model = new AppealOutcomeRowModel(row);
        if (row.allows(OutcomeAction.RECORD))
            model.add(linkTo(methodOn(ProfessorOutcomeController.class).recordOutcome(null, row.appealId(), row.register(), null)).withRel(Rels.RECORD));
        return model;
    }
}
