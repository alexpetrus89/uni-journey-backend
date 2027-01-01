package com.alex.unijourneybackend.modules.student.application.command.externaldegree;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;

@Service
public class CorrectExternalDegreeHandler implements CommandHandler<CorrectExternalDegreeCommand, MyExternalDegree> {

    private final DegreeDeclarations declarations;

    public CorrectExternalDegreeHandler(DegreeDeclarations declarations) {
        this.declarations = declarations;
    }

    @Override
    public MyExternalDegree handle(CorrectExternalDegreeCommand command) {
        return declarations.correct(command.username(), command.degree());
    }
}
