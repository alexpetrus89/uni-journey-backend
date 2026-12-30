package com.alex.unijourneybackend.modules.professor_duty.application.service;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRemovalPort;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.application.port.out.ProfessorDutyRepositoryPort;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView.Holder;
import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * Entrusts and withdraws the duties, and says who holds them. Several professors may share a duty; a professor may
 * hold several. Removing the professor profile withdraws them all: a profile revived later starts without.
 */
@Service
@Transactional(readOnly = true)
public class ProfessorDutyService implements ProfessorDuties, ProfessorRemovalPort {

    private final ProfessorDutyRepositoryPort duties;
    private final ProfessorRepositoryPort professors;
    private final DegreeCourseRepositoryPort degreeCourses;
    private final AccountDirectory accounts;

    public ProfessorDutyService(
        ProfessorDutyRepositoryPort duties,
        ProfessorRepositoryPort professors,
        DegreeCourseRepositoryPort degreeCourses,
        AccountDirectory accounts
    ) {
        this.duties = duties;
        this.professors = professors;
        this.degreeCourses = degreeCourses;
        this.accounts = accounts;
    }

    /** Every duty, also those nobody holds. */
    public List<DutyView> ofDegreeCourse(String name) {
        return views(degreeCourses.findByName(name)
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(name))).getId());
    }

    @Transactional
    public List<DutyView> entrust(DegreeCourseId degreeCourse, Duty duty, ProfessorCode professor) {
        requireDegreeCourse(degreeCourse);
        duties.add(degreeCourse, duty, requireProfessor(professor));
        return views(degreeCourse);
    }

    @Transactional
    public List<DutyView> withdraw(DegreeCourseId degreeCourse, Duty duty, ProfessorCode professor) {
        requireDegreeCourse(degreeCourse);
        duties.remove(degreeCourse, duty, requireProfessor(professor));
        return views(degreeCourse);
    }

    public List<MyDutyView> ofProfessor(String username) {
        return accountOf(username).map(duties::findByProfessor).orElse(List.of());
    }

    @Override
    public boolean isEntrusted(String username, Duty duty, DegreeCourseId degreeCourse) {
        return accountOf(username).filter(professor -> duties.exists(professor, duty, degreeCourse)).isPresent();
    }

    @Override
    public List<DegreeCourseId> degreeCoursesOf(String username, Duty duty) {
        return ofProfessor(username).stream()
            .filter(mine -> mine.duty() == duty)
            .map(mine -> new DegreeCourseId(UUID.fromString(mine.degreeCourseId())))
            .toList();
    }

    @Override
    public List<UserId> professorsOf(Duty duty, DegreeCourseId degreeCourse) {
        return duties.findByDegreeCourse(degreeCourse).getOrDefault(duty, List.of());
    }

    @Override
    @Transactional
    public void professorRemoved(UserId professor) {
        duties.removeAll(professor);
    }

    private List<DutyView> views(DegreeCourseId degreeCourse) {
        Map<Duty, List<UserId>> held = duties.findByDegreeCourse(degreeCourse);
        Map<UserId, AccountSummary> byId = accounts.findAllById(held.values().stream().flatMap(Collection::stream).distinct().toList());
        return Arrays.stream(Duty.values())
            .map(duty -> new DutyView(degreeCourse.toString(), duty, held.getOrDefault(duty, List.of()).stream()
                .filter(byId::containsKey)
                .flatMap(id -> professors.findById(id).stream())
                .map(professor -> holder(professor, byId.get(professor.getId())))
                .sorted(Comparator.comparing(Holder::lastName).thenComparing(Holder::firstName))
                .toList()))
            .toList();
    }

    private static Holder holder(Professor professor, AccountSummary account) {
        return new Holder(professor.getProfessorCode().value(), account.firstName(), account.lastName());
    }

    private Optional<UserId> accountOf(String username) {
        return accounts.findByUsername(username).map(AccountSummary::id);
    }

    private void requireDegreeCourse(DegreeCourseId id) {
        if (degreeCourses.findById(id).isEmpty())
            throw new NoSuchElementException("Degree course with id '%s' not found.".formatted(id));
    }

    private UserId requireProfessor(ProfessorCode code) {
        return professors.findByProfessorCode(code).map(Professor::getId)
            .orElseThrow(() -> new NoSuchElementException("Professor with code '%s' not found.".formatted(code)));
    }
}
