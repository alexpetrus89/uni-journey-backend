package com.alex.unijourneybackend.modules.examination.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination.web.controller.ExaminationController;
import com.alex.unijourneybackend.modules.student.web.model.CareerModel;

/**
 * Adds {@code booklet} to each career in the student's own list (GET /student/careers): the
 * booklet of that career's register. The student module doesn't know about the booklet: this
 * module, which depends on it, contributes the link.
 */
@Component
public class CareerBookletLinkProcessor implements RepresentationModelProcessor<CareerModel> {

    @Override
    public CareerModel process(CareerModel model) {
        if (!model.mine()) return model;   // the booklet endpoint serves the logged-in student only
        return model.add(linkTo(methodOn(ExaminationController.class).getBooklet(model.register(), null)).withRel(Rels.BOOKLET));
    }
}
