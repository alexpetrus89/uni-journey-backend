package com.alex.unijourneybackend.modules.degree_change.web.model;

import java.util.List;
import java.util.Map;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;

/** A request in front of the professor, with the links to answer it while it waits. */
public class EvaluationSheetModel extends RepresentationModel<EvaluationSheetModel> {

    private final EvaluationSheet sheet;
    private final RequestToEvaluateModel request;

    public EvaluationSheetModel(EvaluationSheet sheet, RequestToEvaluateModel request) {
        this.sheet = sheet;
        this.request = request;
    }

    public RequestToEvaluateModel getRequest() { return request; }
    public List<EvaluationSheet.Exam> getExams() { return sheet.exams(); }
    public List<EvaluationSheet.Course> getPlan() { return sheet.plan(); }
    public int getLastYear() { return sheet.lastYear(); }
    public Map<Integer, Integer> getEntryThresholds() { return sheet.entryThresholds(); }
}
