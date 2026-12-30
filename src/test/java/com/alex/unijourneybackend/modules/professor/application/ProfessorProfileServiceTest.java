package com.alex.unijourneybackend.modules.professor.application;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRemovalPort;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.application.service.ProfessorProfileService;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.service.ProfessorCodeGenerator;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class ProfessorProfileServiceTest {

    private final ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
    private final ProfessorRemovalPort removal = mock(ProfessorRemovalPort.class);
    private final ProfessorProfileService service = new ProfessorProfileService(
        professors, mock(ProfessorCodeGenerator.class), mock(AccountManagement.class), removal);

    @Test
    void bothWaysOfRemovingTheProfileTakeTheDutiesAway() {
        Professor professor = new Professor(UserId.newId(), new ProfessorCode("GF31KL07"));
        when(professors.findById(professor.getId())).thenReturn(Optional.of(professor));

        service.removeProfile(professor.getId());
        service.removeProfileOrCloseAccount(professor.getId());

        InOrder order = inOrder(professors, removal);
        for (int way = 0; way < 2; way++) {
            order.verify(professors).delete(professor);
            order.verify(removal).professorRemoved(professor.getId());
        }
    }
}
