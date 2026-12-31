package com.alex.unijourneybackend.modules.credit_recognition.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditRecognition;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public interface CreditRecognitionRepositoryPort {

    /** Every file of the account, the newest first. */
    List<CreditRecognition> findByAccount(UserId account);

    /** Those of these degree courses: first the open ones, the oldest on top. */
    List<CreditRecognition> findByDegreeCourses(Collection<DegreeCourseId> degreeCourses);

    Optional<CreditRecognition> findById(UUID id);

    /** Locks the file until the transaction ends: two answers at the same moment follow each other. */
    Optional<CreditRecognition> findForUpdate(UUID id);

    void create(CreditRecognition file);

    /** Writes the answer, once. */
    void saveAnswer(CreditRecognition file);
}
