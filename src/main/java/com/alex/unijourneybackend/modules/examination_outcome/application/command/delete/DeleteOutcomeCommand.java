package com.alex.unijourneybackend.modules.examination_outcome.application.command.delete;

import com.alex.unijourneybackend.common.application.bus.command.Command;

public record DeleteOutcomeCommand(String username, Long id) implements Command<Void> {}
