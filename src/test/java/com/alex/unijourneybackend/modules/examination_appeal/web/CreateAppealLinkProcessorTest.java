package com.alex.unijourneybackend.modules.examination_appeal.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.course.application.readmodel.TeachingCourseView;
import com.alex.unijourneybackend.modules.course.web.model.TeachingCourseModel;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.CreateAppealLinkProcessor;

class CreateAppealLinkProcessorTest {

    @Test
    void addsTheCreateAppealLinkToEveryTaughtCourse() {
        TeachingCourseModel model = new CreateAppealLinkProcessor()
            .process(new TeachingCourseModel(new TeachingCourseView("C1", "Analisi", 9, 1, "Informatica")));

        assertThat(model.getLink(Rels.CREATE_APPEAL))
            .hasValueSatisfying(link -> assertThat(link.getHref()).endsWith("/api/v1/teaching/appeals"));
    }
}
