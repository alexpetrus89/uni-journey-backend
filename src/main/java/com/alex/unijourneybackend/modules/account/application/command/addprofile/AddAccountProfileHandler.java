package com.alex.unijourneybackend.modules.account.application.command.addprofile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.admin.application.api.AdminProfiles;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class AddAccountProfileHandler implements CommandHandler<AddAccountProfileCommand, AccountView> {

    /** Default ordering of a new study plan, as in the registration form. */
    static final String DEFAULT_ORDERING = "ORD270";

    private final AccountAdministration administration;
    private final StudentProfiles students;
    private final ProfessorProfiles professors;
    private final AdminProfiles admins;
    private final AccountViewAssembler assembler;

    public AddAccountProfileHandler(
        AccountAdministration administration,
        StudentProfiles students,
        ProfessorProfiles professors,
        AdminProfiles admins,
        AccountViewAssembler assembler
    ) {
        this.administration = administration;
        this.students = students;
        this.professors = professors;
        this.admins = admins;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public AccountView handle(AddAccountProfileCommand command) {
        UserId actor = administration.requireOtherAccount(command.actorUsername(), command.accountId());

        switch (command.role()) {
            case STUDENT -> {
                if (command.degreeCourseName() == null || command.degreeCourseName().isBlank())
                    throw new DomainValidationException("degreeCourseName is required for a student profile");
                String ordering = command.ordering() == null || command.ordering().isBlank()
                    ? DEFAULT_ORDERING : command.ordering();
                students.addProfile(command.accountId(), command.degreeCourseName(), command.curriculum(), ordering, command.externalDegree());
            }
            case PROFESSOR -> professors.addProfile(command.accountId());
            case ADMIN -> admins.addProfile(command.accountId());
        }
        return assembler.assemble(command.accountId(), actor);
    }


}
