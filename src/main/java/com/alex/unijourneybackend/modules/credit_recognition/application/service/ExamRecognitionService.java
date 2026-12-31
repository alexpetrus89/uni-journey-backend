package com.alex.unijourneybackend.modules.credit_recognition.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.application.api.ExamRecognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Service
@Transactional(readOnly = true)
public class ExamRecognitionService implements ExamRecognition {

    private final CourseRepositoryPort courses;
    private final ExaminationRepositoryPort booklet;

    public ExamRecognitionService(CourseRepositoryPort courses, ExaminationRepositoryPort booklet) {
        this.courses = courses;
        this.booklet = booklet;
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
        return entries.stream()
            .filter(entry -> entry.getCourseId() != null && byId.containsKey(entry.getCourseId()))
            .filter(entry -> byId.get(entry.getCourseId()).getActivity() == CourseActivity.TAUGHT)
            .map(entry -> {
                Course course = byId.get(entry.getCourseId());
                return new PassedExam(entry.getId().id(), course.getId(), register, entry.getCourseNameSnapshot(), course.getType(),
                    course.getCfu(), entry.getGrade(), entry.isWithHonors(), entry.getDate());
            })
            .toList();
    }

    @Override
    public List<RecognizedCourse> recognized(List<PassedExam> exams, List<Recognition> decisions) {
        Map<UUID, PassedExam> passed = exams.stream().collect(Collectors.toMap(PassedExam::id, Function.identity()));
        Map<CourseId, Course> byId = byId(decisions.stream().map(Recognition::course));
        return decisions.stream()
            .filter(decision -> byId.containsKey(decision.course()) && passed.keySet().containsAll(decision.exams()))
            .map(decision -> {
                Course course = byId.get(decision.course());
                return new RecognizedCourse(course.getId(), course.getName(), course.getCfu(), decision.exams().stream().map(passed::get).toList());
            })
            .sorted(Comparator.comparing(RecognizedCourse::name))
            .toList();
    }

    @Override
    @Transactional
    public void record(List<RecognizedCourse> recognized, Register career, AccountSummary student) {
        Map<CourseId, Course> byId = byId(recognized.stream().map(RecognizedCourse::course));
        for (RecognizedCourse found : recognized) {
            String origin = found.exams().stream().map(PassedExam::name).collect(Collectors.joining(", "));
            booklet.save(Examination.recognized(byId.get(found.course()), career, student.firstName(), student.lastName(),
                found.grade(), found.honors(), found.date(), origin));
        }
    }

    private Map<CourseId, Course> byId(Stream<CourseId> ids) {
        Set<CourseId> wanted = ids.filter(Objects::nonNull).collect(Collectors.toSet());
        return wanted.isEmpty() ? Map.of() : courses.findAllByIds(wanted);
    }
}
