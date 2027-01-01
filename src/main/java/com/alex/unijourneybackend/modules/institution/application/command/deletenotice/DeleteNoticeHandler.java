package com.alex.unijourneybackend.modules.institution.application.command.deletenotice;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.institution.application.service.InstitutionAdministration;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;

@Service
public class DeleteNoticeHandler implements CommandHandler<DeleteNoticeCommand, List<Notice>> {

    private final InstitutionAdministration institution;

    public DeleteNoticeHandler(InstitutionAdministration institution) {
        this.institution = institution;
    }

    @Override
    public List<Notice> handle(DeleteNoticeCommand command) {
        return institution.deleteNotice(command.id());
    }
}
