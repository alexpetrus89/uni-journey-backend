package com.alex.unijourneybackend.modules.examination_outcome.application.readmodel;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;

/** Builds the student's {@link OutcomeView}s, with the actions allowed by the outcome's state. */
@Component
public class OutcomeViewAssembler {

    private final ExaminationAppealRepositoryPort appealPort;
    private final AppealViewAssembler appealAssembler;

    public OutcomeViewAssembler(ExaminationAppealRepositoryPort appealPort, AppealViewAssembler appealAssembler) {
        this.appealPort = appealPort;
        this.appealAssembler = appealAssembler;
    }

    public OutcomeView assemble(ExaminationOutcome outcome) {
        return assembleAll(List.of(outcome)).get(0);
    }

    public List<OutcomeView> assembleAll(Collection<ExaminationOutcome> outcomes) {
        if (outcomes.isEmpty()) return List.of();
        Set<Long> appealIds = outcomes.stream()
            .map(o -> Objects.requireNonNull(o.getAppealId(), "Appeal ID cannot be null for outcome " + o.getId()))
            .collect(Collectors.toSet());
        Map<Long, AppealView> appeals = appealAssembler.plain(appealPort.findAllByIds(appealIds)).stream()
            .collect(Collectors.toMap(view -> view.id(), Function.identity())); // NOSONAR java:S1612
        return outcomes.stream().map(o -> toView(o, appeals.get(o.getAppealId()))).toList();
    }

    private static OutcomeView toView(ExaminationOutcome outcome, AppealView appeal) {
        if (appeal == null)
            throw new IllegalStateException("Appeal not found for outcome " + outcome.getId());
        return new OutcomeView(
            outcome.getId(),
            outcome.getRegister().value(),
            appeal,
            outcome.getGrade(),
            outcome.isPresent(),
            outcome.isWithHonors(),
            outcome.isResolved(),
            outcome.getMessage(),
            actions(outcome));
    }

    private static Set<OutcomeAction> actions(ExaminationOutcome outcome) {
        Set<OutcomeAction> actions = EnumSet.noneOf(OutcomeAction.class);
        if (outcome.canBeAccepted()) actions.add(OutcomeAction.ACCEPT);
        if (outcome.isAwaitingDecision()) actions.add(OutcomeAction.RESOLVE);
        return actions;
    }
}
