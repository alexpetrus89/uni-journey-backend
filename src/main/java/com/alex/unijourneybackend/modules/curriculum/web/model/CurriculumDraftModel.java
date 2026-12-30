package com.alex.unijourneybackend.modules.curriculum.web.model;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumDraftView;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a draft: {@code save}, {@code delete} and, when every rule is respected, {@code publish}. */
public class CurriculumDraftModel extends RepresentationModel<CurriculumDraftModel> {

    private final CurriculumDraftView view;

    public CurriculumDraftModel(CurriculumDraftView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public CurriculumDraftView getView() { return view; }
}
