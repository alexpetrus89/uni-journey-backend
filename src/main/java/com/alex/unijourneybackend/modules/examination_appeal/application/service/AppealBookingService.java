package com.alex.unijourneybackend.modules.examination_appeal.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AbstractExaminationAppealApplicationService;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Service
public class AppealBookingService extends AbstractExaminationAppealApplicationService implements CourseBookingsPort {

    private final ExaminationAppealRepositoryPort port;
    private final Clock clock;

    public AppealBookingService(ExaminationAppealRepositoryPort port, Clock clock, DomainEventPublisher publisher) {
        super(publisher);
        this.port = port;
        this.clock = clock;
    }

    /**
     * Disdice le prenotazioni dello studente per gli appelli ancora disdicibili di un corso
     * (usato quando il corso esce dal suo piano di studi). Gli appelli già svolti restano
     * nello storico: hanno esiti collegati.
     *
     * @return il numero di prenotazioni disdette
     */
    @Override
    @Transactional
    public int cancelOpenBookings(Student student, String username, Course course) {
        Register register = student.getRegister();
        LocalDate today = LocalDate.now(clock);

        List<ExaminationAppeal> toCancel = port
            .findBookedBy(Objects.requireNonNull(register, "Register must not be null"))
            .stream()
            .filter(appeal -> appeal.getCourseId().equals(course.getId()))
            .filter(appeal -> appeal.isCancellable(today))
            .toList();

        for (ExaminationAppeal appeal : toCancel) {
            appeal.cancelBooking(register, today);
            port.save(appeal);
            publishAppealBookingCancelledEvent(username, student, course.getName());
        }
        return toCancel.size();
    }


}