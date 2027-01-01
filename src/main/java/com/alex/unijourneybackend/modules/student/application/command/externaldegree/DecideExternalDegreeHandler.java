package com.alex.unijourneybackend.modules.student.application.command.externaldegree;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;

@Service
public class DecideExternalDegreeHandler implements CommandHandler<DecideExternalDegreeCommand, DeclaredDegreeView> {

    private final DegreeDeclarations declarations;

    public DecideExternalDegreeHandler(DegreeDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public DeclaredDegreeView handle(DecideExternalDegreeCommand command) {
        return command.reasons() == null
            ? declarations.verify(command.student(), command.version())
            : declarations.reject(command.student(), command.version(), command.reasons());
    }
}
