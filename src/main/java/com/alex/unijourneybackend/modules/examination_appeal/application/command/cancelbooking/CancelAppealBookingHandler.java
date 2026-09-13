package com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.port.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;

@Service
public class CancelAppealBookingHandler {

    private final ExaminationAppealRepositoryPort port;
    private final StudentResolver studentResolver;

    public CancelAppealBookingHandler(ExaminationAppealRepositoryPort port, StudentResolver studentResolver) {
        this.port = port;
        this.studentResolver = studentResolver;
    }

    @Transactional
    public void handle(CancelAppealBookingCommand command) {
        Objects.requireNonNull(command.appealId(), "appealId must not be null");

        Student student = studentResolver.resolveByUsername(command.username());

        ExaminationAppeal appeal = port
            .findById(Objects.requireNonNull(command.appealId(), "appealId must not be null"))
            .orElseThrow(() -> new NoSuchElementException(
                "Examination appeal with id '%s' not found.".formatted(command.appealId())));

        appeal.removeRegister(student.getRegister());
        port.save(appeal);
    }
}
