package com.alex.unijourneybackend.modules.examination_outcome.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealAction;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModel;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.AppealOutcomesLinkProcessor;

class AppealOutcomesLinkProcessorTest {

    private final AppealOutcomesLinkProcessor processor = new AppealOutcomesLinkProcessor();

    @Test
    void addsTheOutcomesLinkWhenTheViewerMayRecordOutcomes() {
        AppealModel model = processor.process(new AppealModel(view(Set.of(AppealAction.RECORD_OUTCOMES))));

        assertThat(model.getLink(Rels.OUTCOMES))
            .hasValueSatisfying(link -> assertThat(link.getHref()).endsWith("/api/v1/teaching/appeals/7/outcomes"));
    }

    @Test
    void addsNothingOtherwise() {
        AppealModel model = processor.process(new AppealModel(view(Set.of(AppealAction.BOOK))));

        assertThat(model.getLinks()).isEmpty();
    }

    private static AppealView view(Set<AppealAction> actions) {
        return new AppealView(7L, "C1", "Analisi", "Informatica", 9, null, "P1", "Ada Lovelace", "Scritto",
            LocalDate.of(2027, 1, 20), null, List.of(), List.of(), actions);
    }
}
