package com.alex.unijourneybackend.modules.professor_duty.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.web.controller.ProfessorDutyController;
import com.alex.unijourneybackend.modules.professor_duty.web.model.DutyModel.HolderModel;

@Component
public class DutyModelAssembler implements RepresentationModelAssembler<DutyView, DutyModel> {

    @Override
    public DutyModel toModel(DutyView view) {
        UUID degreeCourse = UUID.fromString(view.degreeCourseId());
        List<HolderModel> professors = view.professors().stream()
            .map(holder -> new HolderModel(holder).add(linkTo(methodOn(ProfessorDutyController.class)
                .withdraw(degreeCourse, view.duty(), holder.professorCode())).withRel(Rels.WITHDRAW)))
            .toList();
        return new DutyModel(view, professors).add(linkTo(methodOn(ProfessorDutyController.class)
            .entrust(degreeCourse, view.duty(), null)).withRel(Rels.ENTRUST));
    }
}
