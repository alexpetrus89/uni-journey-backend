package com.alex.unijourneybackend.modules.account.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.account.web.controller.AccountController;
import com.alex.unijourneybackend.modules.student.web.model.StudentModel;

/**
 * Adds {@code account} to every student profile (items of /api/v1/students). The student module doesn't
 * know about account management: this module, which depends on it, contributes the link.
 */
@Component
public class StudentAccountLinkProcessor implements RepresentationModelProcessor<StudentModel> {

    @Override
    public StudentModel process(StudentModel model) {
        return model.add(linkTo(methodOn(AccountController.class).getAccount(model.accountId(), null)).withRel(Rels.ACCOUNT));
    }
}
