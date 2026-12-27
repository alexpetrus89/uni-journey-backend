package com.alex.unijourneybackend.modules.mfa.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.admin.web.model.AdminModel;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.mfa.web.controller.SecondFactorResetController;

/** Adds {@code reset-second-factor} to an admin who has one; the super admin's is reset on the server only. */
@Component
public class SecondFactorResetLinkProcessor implements RepresentationModelProcessor<AdminModel> {

    private final SecondFactors secondFactors;

    public SecondFactorResetLinkProcessor(SecondFactors secondFactors) { this.secondFactors = secondFactors; }

    @Override
    public AdminModel process(AdminModel model) {
        if (!model.superAdmin() && secondFactors.enrolled(model.accountId()))
            model.add(linkTo(methodOn(SecondFactorResetController.class).reset(model.accountId())).withRel(Rels.RESET_SECOND_FACTOR));
        return model;
    }
}
