package com.alex.unijourneybackend.modules.examination_appeal.application.command.book;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

public record BookAppealCommand(String username, Long appealId) implements Command<ExaminationAppealDto> {}
