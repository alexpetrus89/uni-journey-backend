package com.alex.unijourneybackend.modules.professor.application.command.delete;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.application.readmodel.DeletionResult;

public record DeleteProfessorCommand(UserId id) implements Command<DeletionResult> {}
