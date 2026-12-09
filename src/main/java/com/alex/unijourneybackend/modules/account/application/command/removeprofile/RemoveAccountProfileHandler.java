package com.alex.unijourneybackend.modules.account.application.command.removeprofile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.support.AccountAdministration;
import com.alex.unijourneybackend.modules.account.application.support.AccountViewAssembler;
import com.alex.unijourneybackend.modules.admin.application.api.AdminProfiles;
import com.alex.unijourneybackend.modules.professor.application.api.ProfessorProfiles;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class RemoveAccountProfileHandler implements CommandHandler<RemoveAccountProfileCommand, AccountView> {

    private final AccountAdministration administration;
    private final StudentProfiles students;
    private final ProfessorProfiles professors;
    private final AdminProfiles admins;
    private final AccountViewAssembler assembler;

    public RemoveAccountProfileHandler(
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
    public AccountView handle(RemoveAccountProfileCommand command) {
        UserId actor = administration.requireOtherAccount(command.actorUsername(), command.accountId());

        switch (command.role()) {
            case STUDENT -> students.removeProfile(command.accountId());
            case PROFESSOR -> professors.removeProfile(command.accountId());
            case ADMIN -> admins.removeProfile(command.accountId());
        }
        return assembler.assemble(command.accountId(), actor);
    }


}
