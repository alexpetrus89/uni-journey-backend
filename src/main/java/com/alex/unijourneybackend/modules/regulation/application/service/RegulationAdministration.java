package com.alex.unijourneybackend.modules.regulation.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.regulation.application.port.out.RegulationRepositoryPort;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView.State;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.VersionedRegulation;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/**
 * Reads and writes the regulations.
 * <p>
 * The audience of an appeal asks for the calendar once for each student, so the regulations are kept in memory and not in
 * Redis. Another instance may see a change up to {@link #MEMORY} later, which harms nobody: what can change is only what
 * has not begun.
 */
@Service
public class RegulationAdministration implements RegulationDirectory {

    static final Duration MEMORY = Duration.ofMinutes(1);

    private record Remembered(List<Regulation> regulations, Instant until) {}

    private final RegulationRepositoryPort port;
    private final Clock clock;
    private volatile Remembered remembered;

    public RegulationAdministration(RegulationRepositoryPort port, Clock clock) {
        this.port = port;
        this.clock = clock;
    }

    @Override
    public Regulation inForceIn(AcademicYear year) {
        Remembered known = remembered;
        if (known == null || !clock.instant().isBefore(known.until())) {
            known = new Remembered(port.findAll().stream().map(VersionedRegulation::regulation).toList(), clock.instant().plus(MEMORY));
            remembered = known;
        }
        return Regulation.inForceIn(year, known.regulations());
    }

    @Transactional(readOnly = true)
    public List<RegulationView> list() {
        List<VersionedRegulation> all = port.findAll();
        Regulation inForce = Regulation.inForceIn(current(), all.stream().map(VersionedRegulation::regulation).toList());
        return all.stream().map(one -> new RegulationView(one.regulation(), one.version(), state(one.regulation(), inForce))).toList();
    }

    @Transactional
    public List<RegulationView> add(Regulation regulation) {
        requireToCome(regulation.firstYear());
        if (!port.add(regulation))
            throw new StateConflictException("A regulation already begins in the academic year %s.".formatted(regulation.firstYear()));
        return changed();
    }

    /** The first year stays: a regulation for another year is another regulation. */
    @Transactional
    public List<RegulationView> change(Regulation regulation, long version) {
        require(regulation.firstYear());
        requireToCome(regulation.firstYear());
        port.update(regulation, version);
        return changed();
    }

    @Transactional
    public List<RegulationView> delete(AcademicYear firstYear) {
        require(firstYear);
        requireToCome(firstYear);
        port.delete(firstYear);
        return changed();
    }

    private List<RegulationView> changed() {
        remembered = null;
        return list();
    }

    private State state(Regulation regulation, Regulation inForce) {
        if (regulation.equals(inForce)) return State.IN_FORCE;
        return regulation.hasBegun(current()) ? State.PAST : State.TO_COME;
    }

    private void require(AcademicYear firstYear) {
        if (port.findAll().stream().noneMatch(one -> one.regulation().firstYear().equals(firstYear)))
            throw new NoSuchElementException("No regulation begins in the academic year %s.".formatted(firstYear));
    }

    private void requireToCome(AcademicYear firstYear) {
        if (!current().isBefore(firstYear))
            throw new StateConflictException("The academic year %s has begun: its rules can no longer change.".formatted(firstYear));
    }

    private AcademicYear current() { return AcademicYear.of(LocalDate.now(clock)); }
}
