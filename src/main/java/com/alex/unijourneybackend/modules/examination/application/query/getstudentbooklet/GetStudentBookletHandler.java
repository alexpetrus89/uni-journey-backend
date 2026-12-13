package com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.examination.application.service.CareerRegisters;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class GetStudentBookletHandler
    implements QueryHandler<GetStudentBookletQuery, List<BookletEntryView>> {

    private final ExaminationRepositoryPort port;
    private final ModuleResultRepositoryPort moduleResultPort;
    private final CareerRegisters careers;
    private final BookletEntryViewAssembler assembler;

    public GetStudentBookletHandler(
        ExaminationRepositoryPort port,
        ModuleResultRepositoryPort moduleResultPort,
        CareerRegisters careers,
        BookletEntryViewAssembler assembler
    ) {
        this.port = port;
        this.moduleResultPort = moduleResultPort;
        this.careers = careers;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookletEntryView> handle(GetStudentBookletQuery query) {
        Register register = careers.resolve(query.username(), query.register());
        return assembler.assembleAll(port.findByRegister(register), moduleResultPort.findByRegister(register));
    }
}
