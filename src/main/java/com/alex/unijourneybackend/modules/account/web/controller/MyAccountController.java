package com.alex.unijourneybackend.modules.account.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.account.application.command.updatecontact.UpdateMyContactDetailsCommand;
import com.alex.unijourneybackend.modules.account.application.query.getmyaccount.GetMyAccountQuery;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.account.web.dto.ContactDetailsRequest;
import com.alex.unijourneybackend.modules.account.web.model.MyAccountModel;

/**
 * Self-service on the logged-in account (any active role, or none). The holder reads all their
 * data and changes only address and phone.
 */
@RestController
@RequestMapping("/api/v1/me/account")
public class MyAccountController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public MyAccountController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<MyAccountModel> getMyAccount(Principal principal) {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetMyAccountQuery(principal.getName()))));
    }

    @PutMapping("/contact")
    public ResponseEntity<MyAccountModel> updateContactDetails(@RequestBody ContactDetailsRequest request, Principal principal) {
        MyAccountView view = commandBus.dispatch(new UpdateMyContactDetailsCommand(
            principal.getName(),
            request.street(),
            request.zipCode(),
            request.city(),
            request.country(),
            request.phone()));
        return ResponseEntity.ok(toModel(view));
    }

    private static MyAccountModel toModel(MyAccountView view) {
        MyAccountModel model = new MyAccountModel(view);
        model.add(linkTo(methodOn(MyAccountController.class).getMyAccount(null)).withSelfRel());
        model.add(linkTo(methodOn(MyAccountController.class).updateContactDetails(null, null)).withRel(Rels.UPDATE_CONTACT));
        return model;
    }
}
