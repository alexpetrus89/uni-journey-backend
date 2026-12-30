package com.alex.unijourneybackend.modules.student.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.student.application.command.chooseelective.ChooseElectiveCommand;
import com.alex.unijourneybackend.modules.student.application.command.swap.SwapCourseCommand;
import com.alex.unijourneybackend.modules.student.application.query.getavailablecourses.GetAvailableCoursesQuery;
import com.alex.unijourneybackend.modules.student.application.query.getelectives.GetElectivesQuery;
import com.alex.unijourneybackend.modules.student.application.query.getstudyplan.GetStudyPlanQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.web.dto.ChooseElectiveRequest;
import com.alex.unijourneybackend.modules.student.web.dto.SwapCoursesRequest;
import com.alex.unijourneybackend.modules.student.web.model.StudyPlanCourseModel;
import com.alex.unijourneybackend.modules.student.web.model.StudyPlanModel;
import com.alex.unijourneybackend.modules.student.web.model.StudyPlanModelAssembler;

import jakarta.validation.Valid;

/**
 * Student study plan (HAL). A plan course links to its swap candidates ({@code replace}); a
 * candidate links to the swap ({@code swap}) only if it can replace that course.
 */
@RestController
@RequestMapping("/api/v1/study-plan")
public class StudyPlanController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final StudyPlanModelAssembler assembler;

    public StudyPlanController(CommandBus commandBus, QueryBus queryBus, StudyPlanModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    @GetMapping
    public ResponseEntity<StudyPlanModel> getStudyPlan(Principal principal) {
        return ResponseEntity.ok(assembler.toModel(queryBus.dispatch(new GetStudyPlanQuery(principal.getName()))));
    }

    /**
     * Courses of {@code degreeCourse} that could enter the plan. With {@code replacing} (+ its degree
     * course) the compatible ones carry a {@code swap} link.
     */
    @GetMapping("/courses")
    public ResponseEntity<CollectionModel<StudyPlanCourseModel>> getAvailableCourses(
        @RequestParam String degreeCourse,
        @RequestParam(required = false) String replacing,
        @RequestParam(required = false) String replacingDegreeCourse,
        Principal principal
    ) {
        List<StudyPlanCourseView> courses = queryBus.dispatch(new GetAvailableCoursesQuery(principal.getName(), degreeCourse, replacing, replacingDegreeCourse));
        return ResponseEntity.ok(CollectionModel.of(
            courses.stream().map(assembler::toCandidate).toList(),
            linkTo(methodOn(StudyPlanController.class).getAvailableCourses(degreeCourse, replacing, replacingDegreeCourse, null)).withSelfRel()
        ));
    }

    @PutMapping("/swap")
    public ResponseEntity<StudyPlanModel> swapCourse(@Valid @RequestBody SwapCoursesRequest request, Principal principal) {
        var command = new SwapCourseCommand(
            principal.getName(),
            request.courseToRemove(),
            request.degreeCourseOfCourseToRemove(),
            request.courseToAdd(),
            request.degreeCourseOfCourseToAdd()
        );
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(command)));
    }

    /** The courses that can fill an elective slot, each with a {@code choose} link. Without {@code degreeCourse}, the student's own. */
    @GetMapping("/slots/{slotId}/courses")
    public ResponseEntity<CollectionModel<StudyPlanCourseModel>> getElectives(
        @PathVariable UUID slotId,
        @RequestParam(required = false) String degreeCourse,
        Principal principal
    ) {
        List<StudyPlanCourseView> courses = queryBus.dispatch(new GetElectivesQuery(principal.getName(), slotId, degreeCourse));
        return ResponseEntity.ok(CollectionModel.of(
            courses.stream().map(course -> assembler.toElective(slotId, course)).toList(),
            linkTo(methodOn(StudyPlanController.class).getElectives(slotId, degreeCourse, null)).withSelfRel()
        ));
    }

    /** Fills an elective slot, or changes its course: the same request twice leaves the same plan. */
    @PutMapping("/slots/{slotId}")
    public ResponseEntity<StudyPlanModel> chooseElective(
        @PathVariable UUID slotId,
        @Valid @RequestBody ChooseElectiveRequest request,
        Principal principal
    ) {
        return ResponseEntity.ok(assembler.toModel(commandBus.dispatch(
            new ChooseElectiveCommand(principal.getName(), slotId, request.course(), request.degreeCourse()))));
    }
}
