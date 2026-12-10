package com.alex.unijourneybackend.modules.examination.application.query.getpartialexams;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.examination.application.readmodel.PartialExamView;
import com.alex.unijourneybackend.modules.examination.application.service.CareerRegisters;

@Service
public class GetPartialExamsHandler implements QueryHandler<GetPartialExamsQuery, List<PartialExamView>> {

    private final ModuleResultRepositoryPort moduleResultPort;
    private final CareerRegisters careers;
    private final BookletEntryViewAssembler assembler;
    private final Clock clock;

    public GetPartialExamsHandler(
        ModuleResultRepositoryPort moduleResultPort,
        CareerRegisters careers,
        BookletEntryViewAssembler assembler,
        Clock clock
    ) {
        this.moduleResultPort = moduleResultPort;
        this.careers = careers;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartialExamView> handle(GetPartialExamsQuery query) {
        return assembler.partials(
            moduleResultPort.findByRegister(careers.resolve(query.username(), query.register())),
            LocalDate.now(clock));
    }
}
