package com.alex.unijourneybackend.modules.examination_appeal.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.modules.examination_appeal.application.command.book.BookAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.book.BookAppealHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking.CancelAppealBookingCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.cancelbooking.CancelAppealBookingHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getavailable.GetAvailableAppealsHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getavailable.GetAvailableAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked.GetBookedAppealsHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked.GetBookedAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

/**
 * Student-facing REST endpoints for examination appeals.
 * Professor/admin endpoints are intentionally out of scope here.
 */
@RestController
@RequestMapping(path = "/api/v1/examination-appeal")
public class ExaminationAppealController {

    private final GetAvailableAppealsHandler getAvailableAppealsHandler;
    private final GetBookedAppealsHandler getBookedAppealsHandler;
    private final BookAppealHandler bookAppealHandler;
    private final CancelAppealBookingHandler cancelAppealBookingHandler;

    public ExaminationAppealController(
        GetAvailableAppealsHandler getAvailableAppealsHandler,
        GetBookedAppealsHandler getBookedAppealsHandler,
        BookAppealHandler bookAppealHandler,
        CancelAppealBookingHandler cancelAppealBookingHandler
    ) {
        this.getAvailableAppealsHandler = getAvailableAppealsHandler;
        this.getBookedAppealsHandler = getBookedAppealsHandler;
        this.bookAppealHandler = bookAppealHandler;
        this.cancelAppealBookingHandler = cancelAppealBookingHandler;
    }


    /**
     * Appeals the authenticated student can still book: courses in their
     * study plan not yet taken, with a future date, not already booked.
     */
    @GetMapping(path = "/available")
    public ResponseEntity<List<ExaminationAppealDto>> getAvailableAppeals(Principal principal) {
        return ResponseEntity.ok(getAvailableAppealsHandler.handle(new GetAvailableAppealsQuery(principal.getName())));
    }


    /**
     * Appeals the authenticated student has already booked.
     */
    @GetMapping(path = "/booked")
    public ResponseEntity<List<ExaminationAppealDto>> getBookedAppeals(Principal principal) {
        return ResponseEntity.ok(getBookedAppealsHandler.handle(new GetBookedAppealsQuery(principal.getName())));
    }


    /**
     * Books an appeal for the authenticated student.
     */
    @PostMapping(path = "/{id}/booking")
    public ResponseEntity<ExaminationAppealDto> bookAppeal(Principal principal, @PathVariable Long id) {
        return ResponseEntity.ok(bookAppealHandler.handle(new BookAppealCommand(principal.getName(), id)));
    }


    /**
     * Cancels the authenticated student's reservation for an appeal.
     */
    @DeleteMapping(path = "/{id}/booking")
    public ResponseEntity<Void> cancelBooking(Principal principal, @PathVariable Long id) {
        cancelAppealBookingHandler.handle(new CancelAppealBookingCommand(principal.getName(), id));
        return ResponseEntity.noContent().build();
    }
}
