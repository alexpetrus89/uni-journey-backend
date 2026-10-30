package com.alex.unijourneybackend.modules.password.application.command.send;

import com.alex.unijourneybackend.common.application.bus.command.Command;

public record SendPasswordResetCommand(String email) implements Command<Void> {}
