package com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class GetStudentBookletHandler
    implements QueryHandler<GetStudentBookletQuery, List<BookletEntryView>> {

    private final ExaminationRepositoryPort port;
    private final StudentRepositoryPort studentPort;
    private final BookletEntryViewAssembler assembler;

    public GetStudentBookletHandler(ExaminationRepositoryPort port, StudentRepositoryPort studentPort, BookletEntryViewAssembler assembler) {
        this.port = port;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookletEntryView> handle(GetStudentBookletQuery query) {

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(query.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(query.username())));

        return assembler.assembleAll(port.findByRegister(Objects.requireNonNull(student.getRegister(), "Student register must not be null")));
    }


}
