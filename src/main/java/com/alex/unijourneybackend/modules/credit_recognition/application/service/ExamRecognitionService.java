package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Service
@Transactional(readOnly = true)
public class ExamRecognitionService implements ExamRecognition {

    private final CourseRepositoryPort courses;
    private final ExaminationRepositoryPort booklet;
    private final ModuleResultRepositoryPort modules;

    public ExamRecognitionService(CourseRepositoryPort courses, ExaminationRepositoryPort booklet, ModuleResultRepositoryPort modules) {
        this.courses = courses;
        this.booklet = booklet;
        this.modules = modules;
    }

    @Override
    public List<PassedExam> passedExams(Register register) {
        return exams(register, booklet.findByRegister(register));
    }

    /** Only those taken in that career: one recognised there is found where it comes from, or it would count twice. */
    List<PassedExam> examsTaken(Register register) {
        return exams(register, booklet.findByRegister(register).stream().filter(entry -> entry.getRecognizedFrom().isEmpty()).toList());
    }

    private List<PassedExam> exams(Register register, List<Examination> entries) {
        Map<CourseId, Course> byId = byId(entries.stream().map(entry -> entry.getCourseId()));
        List<ModuleResult> results = modules.findByRegister(register);
        return entries.stream()
            .filter(entry -> entry.getCourseId() != null && byId.containsKey(entry.getCourseId()))
            .filter(entry -> byId.get(entry.getCourseId()).getActivity() == CourseActivity.TAUGHT)
            .flatMap(entry -> parts(entry, byId.get(entry.getCourseId()), results.stream().filter(result -> result.isRecordedIn(entry)).toList()))
            .toList();
    }

    /** The modules of an integrated exam, each with its grade. The whole exam when it has none, or they no longer add up to its CFU. */
    private static Stream<PassedExam> parts(Examination entry, Course course, List<ModuleResult> results) {
        UUID id = entry.getId().id();
        if (results.isEmpty() || results.stream().mapToInt(ModuleResult::getCfu).sum() != course.getCfu())
            return Stream.of(new PassedExam(id, id, course.getId(), entry.getRegister(), entry.getCourseNameSnapshot(), null, course.getType(),
                course.getCfu(), entry.getGrade(), entry.isWithHonors(), entry.getDate()));
        Map<CourseModuleId, Integer> positions = course.getModules().stream().collect(Collectors.toMap(CourseModule::id, CourseModule::position));
        return results.stream().map(result -> new PassedExam(
            result.getId(), id, course.getId(), entry.getRegister(), entry.getCourseNameSnapshot(),
            new PassedExam.Module(result.getModuleNameSnapshot(), positions.getOrDefault(result.getModuleId(), 0), results.size()),
            course.getType(), result.getCfu(), result.getGrade(), result.isWithHonors(), result.getDate()));
    }

    @Override
    public List<RecognizedCourse> recognized(List<PassedExam> exams, List<Recognition> decisions) {
        // a decision made before the modules counted one by one names the whole exam: all its modules
        Map<UUID, List<PassedExam>> passed = new HashMap<>(exams.stream().collect(Collectors.groupingBy(PassedExam::examination)));
        exams.forEach(exam -> passed.putIfAbsent(exam.id(), List.of(exam)));
        Map<CourseId, Course> byId = byId(decisions.stream().map(Recognition::course));
        return decisions.stream()
            .filter(decision -> byId.containsKey(decision.course()) && passed.keySet().containsAll(decision.exams()))
            .map(decision -> {
                Course course = byId.get(decision.course());
                return new RecognizedCourse(course.getId(), course.getName(), course.getCfu(), decision.exams().stream().map(passed::get).flatMap(List::stream).toList());
            })
            .sorted(Comparator.comparing(RecognizedCourse::name))
            .toList();
    }

    @Override
    @Transactional
    public void record(List<RecognizedCourse> recognized, Register career, AccountSummary student) {
        Map<CourseId, Course> byId = byId(recognized.stream().map(RecognizedCourse::course));
        for (RecognizedCourse found : recognized) {
            String origin = String.join(", ", found.origins());
            booklet.save(Examination.recognized(byId.get(found.course()), career, student.firstName(), student.lastName(),
                found.grade(), found.honors(), found.date(), origin));
        }
    }

    private Map<CourseId, Course> byId(Stream<CourseId> ids) {
        Set<CourseId> wanted = ids.filter(Objects::nonNull).collect(Collectors.toSet());
        return wanted.isEmpty() ? Map.of() : courses.findAllByIds(wanted);
    }
}
