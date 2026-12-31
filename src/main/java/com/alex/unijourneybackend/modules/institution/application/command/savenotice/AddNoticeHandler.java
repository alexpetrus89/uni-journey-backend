package com.alex.unijourneybackend.modules.institution.application.command.savenotice;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

@Service
public class AddNoticeHandler implements CommandHandler<AddNoticeCommand, List<Notice>> {

    private final InstitutionAdministration institution;

    public AddNoticeHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public List<Notice> handle(AddNoticeCommand command) {
        return institution.addNotice(command.notice());
    }
}
