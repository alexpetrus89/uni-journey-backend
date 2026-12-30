package com.alex.unijourneybackend.modules.prerequisite.application.command.remove;

import java.util.List;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.prerequisite.application.readmodel.CoursePrerequisitesView;
import com.alex.unijourneybackend.modules.prerequisite.application.service.PrerequisiteAdministration;

@Service
public class RemovePrerequisiteHandler implements CommandHandler<RemovePrerequisiteCommand, List<CoursePrerequisitesView>> {

    private final PrerequisiteAdministration prerequisites;

    public RemovePrerequisiteHandler(PrerequisiteAdministration prerequisites) {
        this.prerequisites = prerequisites;
    }

    @Override
    public List<CoursePrerequisitesView> handle(RemovePrerequisiteCommand command) {
        return prerequisites.remove(command.courseId(), command.prerequisiteId());
    }
}
