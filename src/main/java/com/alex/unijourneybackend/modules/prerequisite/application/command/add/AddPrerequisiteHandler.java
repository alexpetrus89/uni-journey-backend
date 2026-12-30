package com.alex.unijourneybackend.modules.prerequisite.application.command.add;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;

@Service
public class AddPrerequisiteHandler implements CommandHandler<AddPrerequisiteCommand, List<CoursePrerequisitesView>> {

    private final PrerequisiteAdministration prerequisites;

    public AddPrerequisiteHandler(PrerequisiteAdministration prerequisites) {
        this.prerequisites = prerequisites;
    }

    @Override
    public List<CoursePrerequisitesView> handle(AddPrerequisiteCommand command) {
        return prerequisites.add(command.courseId(), command.prerequisiteId());
    }
}
