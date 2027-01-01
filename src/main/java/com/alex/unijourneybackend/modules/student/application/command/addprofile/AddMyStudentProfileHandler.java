package com.alex.unijourneybackend.modules.student.application.command.addprofile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.student.application.api.StudentProfiles;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.readmodel.AccountRolesView;
import com.alex.unijourneybackend.modules.user.domain.model.User;

@Service
public class AddMyStudentProfileHandler implements CommandHandler<AddMyStudentProfileCommand, AccountRolesView> {

    private final AccountDirectory accounts;
    private final StudentProfiles profiles;

    public AddMyStudentProfileHandler(AccountDirectory accounts, StudentProfiles profiles) {
        this.accounts = accounts;
        this.profiles = profiles;
    }

    @Override
    @Transactional
    public AccountRolesView handle(AddMyStudentProfileCommand command) {
        User account = profiles.addProfile(
            accounts.requireByUsername(command.username()).id(),
            command.degreeCourseName(),
            command.curriculum(),
            command.ordering(),
            command.externalDegree());
        return AccountRolesView.of(account);
    }
}
