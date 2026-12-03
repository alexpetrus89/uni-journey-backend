package com.alex.unijourneybackend.modules.account.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.account.web.controller.AccountController;
import com.alex.unijourneybackend.modules.admin.web.model.AdminModel;

/**
 * Adds {@code account} to every admin profile (items of /api/v1/admins). The admin module doesn't
 * know about account management: this module, which depends on it, contributes the link.
 */
@Component
public class AdminAccountLinkProcessor implements RepresentationModelProcessor<AdminModel> {

    @Override
    public AdminModel process(AdminModel model) {
        return model.add(linkTo(methodOn(AccountController.class).getAccount(model.accountId(), null)).withRel(Rels.ACCOUNT));
    }
}
