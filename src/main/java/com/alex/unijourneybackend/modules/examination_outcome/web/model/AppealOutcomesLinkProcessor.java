package com.alex.unijourneybackend.modules.examination_outcome.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealAction;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModel;
import com.alex.unijourneybackend.modules.examination_outcome.web.controller.ProfessorOutcomeController;

/**
 * Adds the {@code outcomes} link to the appeals the professor may grade. The link points into this
 * module, so it is added here: the appeal module must not depend on outcomes.
 */
@Component
public class AppealOutcomesLinkProcessor implements RepresentationModelProcessor<AppealModel> {

    @Override
    public AppealModel process(AppealModel model) {
        if (model.allows(AppealAction.RECORD_OUTCOMES))
            model.add(linkTo(methodOn(ProfessorOutcomeController.class).getOutcomes(null, model.getId())).withRel(Rels.OUTCOMES));
        return model;
    }
}
