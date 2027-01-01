package com.alex.unijourneybackend.modules.student.application.service;

import java.time.Clock;
import java.util.Collection;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.DegreeDeclarationRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;
import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeNotVerifiedException;
import com.alex.unijourneybackend.modules.student.domain.exception.ExternalDegreeRequiredException;
import com.alex.unijourneybackend.modules.student.domain.model.DegreeDeclaration;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.CareerEnrollmentPolicy;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The degrees of other universities students declare to enter a master's degree course, and what the administration answers. */
@Service
public class DegreeDeclarations implements ConditionalEnrollments {

    static final String DECIDED_TEMPLATE = "external-degree-decided";

    private final DegreeDeclarationRepositoryPort declarations;
    private final StudentRepositoryPort students;
    private final CareerViewAssembler careers;
    private final AccountDirectory accounts;
    private final EmailSenderPort email;
    private final Clock clock;
    private final String careersUrl;

    public DegreeDeclarations(
        DegreeDeclarationRepositoryPort declarations,
        StudentRepositoryPort students,
        CareerViewAssembler careers,
        AccountDirectory accounts,
        EmailSenderPort email,
        Clock clock,
        @Value("${app.frontend.base-url}") String frontendBaseUrl
    ) {
        this.declarations = declarations;
        this.students = students;
        this.careers = careers;
        this.accounts = accounts;
        this.email = email;
        this.clock = clock;
        this.careersUrl = frontendBaseUrl + "/user_student/careers";
    }

    // ----- enrollment, in its transaction

    /**
     * What lets the account into a degree course of this type: nothing for a first degree; for a master a bachelor's degree of this
     * university, one declared before or the one declared now, which is saved.
     */
    @Transactional
    public void admit(UserId account, DegreeType target, Collection<DegreeType> degreesHere, ExternalDegree declared) {
        if (target != DegreeType.MASTER || CareerEnrollmentPolicy.opensMaster(degreesHere)) return;
        Optional<DegreeDeclaration> known = declarations.findByAccount(account);
        if (declared == null) {
            if (known.filter(declaration -> declaration.status().opensMaster()).isEmpty()) throw new ExternalDegreeRequiredException();
        } else if (known.isEmpty()) {
            declarations.create(DegreeDeclaration.of(account, declared, clock.instant()));
        } else if (known.get().canBeCorrected()) {
            declarations.update(known.get().correct(declared, clock.instant()));
        }
    }

    // ----- student

    @Transactional(readOnly = true)
    public MyExternalDegree mine(String username) {
        UserId account = accounts.requireByUsername(username).id();
        Optional<DegreeDeclaration> known = declarations.findByAccount(account);
        boolean needed = known.filter(declaration -> declaration.status().opensMaster()).isEmpty()
            && !CareerEnrollmentPolicy.opensMaster(degreesHere(students.findCareers(account)));
        return new MyExternalDegree(known.map(ExternalDegreeView::of).orElse(null), needed);
    }

    @Transactional
    public MyExternalDegree correct(String username, ExternalDegree corrected) {
        UserId account = accounts.requireByUsername(username).id();
        declarations.update(require(account).correct(corrected, clock.instant()));
        return mine(username);
    }

    // ----- administration

    @Transactional(readOnly = true)
    public PageResult<DeclaredDegreeView> all(PageQuery query) {
        PageResult<DegreeDeclaration> page = declarations.findAll(query);
        Map<UserId, AccountSummary> holders = accounts.findAllById(page.content().stream().map(DegreeDeclaration::account).toList());
        return new PageResult<>(
            page.content().stream().filter(declaration -> holders.containsKey(declaration.account()))
                .map(declaration -> view(declaration, holders.get(declaration.account()))).toList(),
            page.totalElements());
    }

    @Transactional
    public DeclaredDegreeView verify(UUID student, long version) {
        return decide(new UserId(student), version, declaration -> declaration.verify(clock.instant()));
    }

    @Transactional
    public DeclaredDegreeView reject(UUID student, long version, String reasons) {
        return decide(new UserId(student), version, declaration -> declaration.reject(reasons, clock.instant()));
    }

    /** On the version read: the student may have changed the declaration meanwhile. */
    private DeclaredDegreeView decide(UserId account, long version, UnaryOperator<DegreeDeclaration> decision) {
        DegreeDeclaration read = require(account);
        if (read.version() != version) throw new ConcurrentUpdateException(null);
        DegreeDeclaration decided = decision.apply(read);
        declarations.update(decided);
        AccountSummary holder = accounts.requireById(account);
        email.send(EmailMessage.of(holder.username(), DECIDED_TEMPLATE, Map.of(
            "firstName", holder.firstName(),
            "degree", decided.degree().title(),
            "verified", decided.reasons() == null,
            "reasons", decided.reasons() == null ? "" : decided.reasons(),
            "link", careersUrl)));
        return view(decided, holder);
    }

    // ----- other modules

    @Override
    @Transactional(readOnly = true)
    public void requireVerified(UserId student) {
        if (declarations.isConditionallyEnrolled(student)) throw new ExternalDegreeNotVerifiedException();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isConditional(UserId student) { return declarations.isConditionallyEnrolled(student); }

    @Override
    @Transactional(readOnly = true)
    public Set<UserId> all() { return declarations.findConditionallyEnrolled(); }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExternalDegreeView> declaredBy(UserId account) { return declarations.findByAccount(account).map(ExternalDegreeView::of); }

    private Collection<DegreeType> degreesHere(Collection<Student> all) {
        return CareerEnrollmentPolicy.degreesHeld(careers.degreeTypes(all.stream().toList()));
    }

    private DegreeDeclaration require(UserId account) {
        return declarations.findByAccount(account).orElseThrow(() -> new NoSuchElementException("No degree of another university declared."));
    }

    private static DeclaredDegreeView view(DegreeDeclaration declaration, AccountSummary holder) {
        return new DeclaredDegreeView(holder.id().id(), holder.firstName(), holder.lastName(), holder.username(), ExternalDegreeView.of(declaration));
    }
}
