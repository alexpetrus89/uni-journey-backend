package com.alex.unijourneybackend.modules.examination_appeal.domain.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.domain.exception.ResourceOwnershipException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public final class ExaminationAppeal {

    public static final int DESCRIPTION_MAX_LENGTH = 255;
    private static final String REGISTER_NOT_NULL = "register must not be null";

    private final Long id;  // null finché l'appello non è persistito
    private final CourseId courseId;
    private final CourseModuleId moduleId;     // the module examined, null for a course examined as a whole
    private final ProfessorCode professorCode; // snapshot: non cambia se il docente del corso cambia
    private String description;
    private final LocalDate date;
    private final Set<Register> registers;

    private ExaminationAppeal(
        Long id, CourseId courseId,
        CourseModuleId moduleId,
        ProfessorCode professorCode,
        String description,
        LocalDate date,
        Set<Register> registers
    ) {
        this.id = id;
        this.courseId = courseId;
        this.moduleId = moduleId;
        this.professorCode = professorCode;
        this.description = validateDescription(description);
        this.date = Objects.requireNonNull(date, "date must not be null");
        this.registers = new HashSet<>(registers == null ? Set.of() : registers);
    }

    public static ExaminationAppeal of(Course course, String description, LocalDate date) {
        return of(course, description, date, Set.of());
    }

    public static ExaminationAppeal of(Course course, String description, LocalDate date, Set<Register> registers) {
        Objects.requireNonNull(course, "course must not be null");
        if (course.isIntegrated())
            throw new StateConflictException("An integrated course is examined module by module: choose the module of the appeal.");
        Guard.notNull(course.getProfessorCode(), "A course without an assigned professor cannot have appeals");
        return new ExaminationAppeal(null, course.getId(), null, course.getProfessorCode(), description, date, registers);
    }

    /** An appeal for one module of an integrated course, held by the module's professor. */
    public static ExaminationAppeal ofModule(Course course, CourseModuleId moduleId, String description, LocalDate date) {
        Objects.requireNonNull(course, "course must not be null");
        CourseModule module = course.requireModule(Objects.requireNonNull(moduleId, "moduleId must not be null"));
        Guard.notNull(module.professorCode(), "A module without an assigned professor cannot have appeals");
        return new ExaminationAppeal(null, course.getId(), module.id(), module.professorCode(), description, date, Set.of());
    }

    public static ExaminationAppeal restore(
        Long id,
        CourseId courseId,
        ProfessorCode professorCode,
        String description,
        LocalDate date,
        Set<Register> registers
    ) {
        return restore(id, courseId, null, professorCode, description, date, registers);
    }

    public static ExaminationAppeal restore(
        Long id,
        CourseId courseId,
        CourseModuleId moduleId,
        ProfessorCode professorCode,
        String description,
        LocalDate date,
        Set<Register> registers
    ) {
        return new ExaminationAppeal(id, courseId, moduleId, professorCode, description, date, registers);
    }

    // ----- regole di business
    /** Si può prenotare solo prima del giorno dell'appello. */
    public boolean isBookable(LocalDate today) { return date.isAfter(today); }

    public boolean isBookedBy(Register register) { return registers.contains(register); }

    public boolean hasBookings() { return !registers.isEmpty(); }

    public void book(Register register, LocalDate today) {
        Objects.requireNonNull(register, REGISTER_NOT_NULL);
        if (!isBookable(today))
            throw new StateConflictException("This appeal is no longer open for booking.");
        if (!registers.add(register))
            throw new StateConflictException("This appeal is already booked by the student.");
    }

    /**
     * Una prenotazione si disdice fino al giorno prima dell'appello, come si prenota. Dal giorno
     * dell'appello il docente può registrare il voto ({@link #isGradable}): da lì lo studente non
     * esce più dall'appello, ma decide sull'esito (accettarlo o rifiutarlo, anche se >= 18).
     */
    public boolean isCancellable(LocalDate today) { return today.isBefore(date); }

    public void cancelBooking(Register register, LocalDate today) {
        Objects.requireNonNull(register, REGISTER_NOT_NULL);
        Objects.requireNonNull(today, "today must not be null");
        if (!registers.contains(register))
            throw new StateConflictException("This appeal is not booked by the student.");
        if (!isCancellable(today))
            throw new StateConflictException("A booking can be cancelled only before the day of the appeal: from that day the result is accepted or refused instead.");
        registers.remove(register);
    }

    /**
     * Conflict of interest: a student who is also a professor cannot book an appeal they manage.
     * @param bookersProfessorCode the professor code of the booking student's account, empty if not a professor
     */
    public void assertNotManagedByBooker(Optional<ProfessorCode> bookersProfessorCode) {
        if (bookersProfessorCode.filter(professorCode::equals).isPresent())
            throw new ConflictOfInterestException("You cannot book an appeal you manage as professor.");
    }

    // ----- regole lato professore
    /** Il docente che ha creato l'appello è l'unico a poterlo gestire. */
    public void assertManagedBy(ProfessorCode professor) {
        Objects.requireNonNull(professor, "professor must not be null");
        if (!professorCode.equals(professor))
            throw new ResourceOwnershipException("This appeal is not managed by the authenticated professor");
    }

    /** Un appello con studenti prenotati non può essere eliminato (gli esiti dipendono dalle prenotazioni). */
    public void assertDeletable() {
        if (hasBookings())
            throw new StateConflictException("An appeal with booked students cannot be deleted.");
    }

    /** I voti si registrano dal giorno dell'appello in poi. */
    public boolean isGradable(LocalDate today) { return !today.isBefore(date); }

    public void assertGradable(Register register, LocalDate today) {
        Objects.requireNonNull(register, REGISTER_NOT_NULL);
        if (!isGradable(today))
            throw new StateConflictException("Results can be recorded only from the date of the appeal.");
        if (!registers.contains(register))
            throw new StateConflictException("The student is not booked for this appeal.");
    }

    /** Scaduto e senza prenotati: può essere eliminato da un job di pulizia. */
    public boolean isExpiredAndEmpty(LocalDate today) { return today.isAfter(date) && registers.isEmpty(); }

    public void changeDescription(String description) { this.description = validateDescription(description); }

    private static String validateDescription(String description) {
        if (description == null) return null;
        String trimmed = description.trim();
        Guard.isTrue(trimmed.length() <= DESCRIPTION_MAX_LENGTH, "description must be at most " + DESCRIPTION_MAX_LENGTH + " characters");
        return trimmed;
    }

    public Long getId() { return id; }
    public CourseId getCourseId() { return courseId; }
    public CourseModuleId getModuleId() { return moduleId; }
    public boolean isForModule() { return moduleId != null; }
    public ProfessorCode getProfessorCode() { return professorCode; }
    public String getDescription() { return description; }
    public LocalDate getDate() { return date; }
    public Set<Register> getRegisters() { return Collections.unmodifiableSet(registers); }

    @Override public boolean equals(Object o) {
        return this == o || (o instanceof ExaminationAppeal a && id != null && id.equals(a.id));
    }
    @Override public int hashCode() { return Objects.hashCode(id); }
    @Override public String toString() {
        return "ExaminationAppeal{id=" + id + ", courseId=" + courseId + ", moduleId=" + moduleId + ", date=" + date + '}';
    }


}
