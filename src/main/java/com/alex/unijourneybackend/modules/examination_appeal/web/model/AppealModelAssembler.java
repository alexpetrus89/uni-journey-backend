package com.alex.unijourneybackend.modules.examination_appeal.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealAction;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.web.controller.ExaminationAppealController;
import com.alex.unijourneybackend.modules.examination_appeal.web.controller.ProfessorAppealController;
import com.alex.unijourneybackend.modules.examination_outcome.web.controller.ProfessorOutcomeController;

/**
 * Turns {@link AppealView}s into HAL models. Each {@link AppealAction} the viewer is allowed
 * becomes a link; no link means "not allowed now".
 */
@Component
public class AppealModelAssembler {

    /** Appeal as seen by a student (available / booked lists, booking response). */
    public AppealModel toStudentModel(AppealView view) {
        AppealModel model = new AppealModel(view);
        if (view.allows(AppealAction.BOOK))
            model.add(linkTo(methodOn(ExaminationAppealController.class).bookAppeal(null, view.id())).withRel(Rels.BOOK));
        if (view.allows(AppealAction.CANCEL_BOOKING))
            model.add(linkTo(methodOn(ExaminationAppealController.class).cancelBooking(null, view.id())).withRel(Rels.CANCEL_BOOKING));
        return model;
    }

    /** Appeal as seen by the professor who manages it. */
    public AppealModel toProfessorModel(AppealView view) {
        AppealModel model = new AppealModel(view);
        model.add(linkTo(methodOn(ProfessorAppealController.class).getAppeal(null, view.id())).withSelfRel());
        if (view.allows(AppealAction.DELETE))
            model.add(linkTo(methodOn(ProfessorAppealController.class).deleteAppeal(null, view.id())).withRel(Rels.DELETE));
        if (view.allows(AppealAction.RECORD_OUTCOMES))
            model.add(linkTo(methodOn(ProfessorOutcomeController.class).getOutcomes(null, view.id())).withRel(Rels.OUTCOMES));
        return model;
    }

    /** Appeal embedded in another resource: data only. */
    public AppealModel toPlainModel(AppealView view) {
        return new AppealModel(view);
    }
}
