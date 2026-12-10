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
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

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

        Register register = query.register() == null
            ? Objects.requireNonNull(student.getRegister(), "Student register must not be null")
            // another career of the same student (e.g. the bachelor's booklet during the master)
            : studentPort.findCareers(student.getId()).stream()
                .map(Student::getRegister)
                .filter(own -> own.value().equals(query.register()))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Career with register '%s' not found.".formatted(query.register())));

        return assembler.assembleAll(port.findByRegister(register));
    }


}
