package com.alex.unijourneybackend.modules.student.application.query.getcareers;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareersView;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Service
public class GetCareersHandler implements QueryHandler<GetCareersQuery, CareersView> {

    private final StudentRepositoryPort port;
    private final AccountDirectory accounts;
    private final CareerViewAssembler assembler;

    public GetCareersHandler(StudentRepositoryPort port, AccountDirectory accounts, CareerViewAssembler assembler) {
        this.port = port;
        this.accounts = accounts;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public CareersView handle(GetCareersQuery query) {
        UserId id = query.id() != null
            ? query.id()
            : accounts.requireByUsername(Objects.requireNonNull(query.username(), "username must not be null")).id();
        List<Student> careers = port.findCareers(id);
        Student current = port.findById(id).orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(id)));
        CareersView view = assembler.all(careers, current);
        if (query.id() == null) return view;
        // the administrator does not enroll the student: only the student's own list offers it
        return new CareersView(view.careers(), assembler.adminActions(current));
    }
}
