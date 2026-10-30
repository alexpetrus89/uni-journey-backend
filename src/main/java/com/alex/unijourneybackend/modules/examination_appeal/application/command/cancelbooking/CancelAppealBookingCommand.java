package com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking;

import com.alex.unijourneybackend.common.application.bus.command.Command;

public record CancelAppealBookingCommand(String username, Long appealId) implements Command<Void> {}
