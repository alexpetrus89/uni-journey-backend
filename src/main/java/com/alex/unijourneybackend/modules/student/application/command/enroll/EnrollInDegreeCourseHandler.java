package com.alex.unijourneybackend.modules.student.application.command.enroll;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;

@Service
public class EnrollInDegreeCourseHandler implements CommandHandler<EnrollInDegreeCourseCommand, CareerView> {

    private final AccountDirectory accounts;
    private final StudentProfileService profiles;
    private final CareerViewAssembler assembler;

    public EnrollInDegreeCourseHandler(AccountDirectory accounts, StudentProfileService profiles, CareerViewAssembler assembler) {
        this.accounts = accounts;
        this.profiles = profiles;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public CareerView handle(EnrollInDegreeCourseCommand command) {
        Student career = profiles.enrollInNewCareer(
            accounts.requireByUsername(command.username()).id(),
            command.degreeCourseName(),
            command.curriculum(),
            command.ordering(),
            command.externalDegree());
        return assembler.view(career, career);
    }
}
