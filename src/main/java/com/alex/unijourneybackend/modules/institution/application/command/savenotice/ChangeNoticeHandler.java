package com.alex.unijourneybackend.modules.institution.application.command.savenotice;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

@Service
public class ChangeNoticeHandler implements CommandHandler<ChangeNoticeCommand, List<Notice>> {

    private final InstitutionAdministration institution;

    public ChangeNoticeHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public List<Notice> handle(ChangeNoticeCommand command) {
        return institution.changeNotice(command.notice());
    }
}
