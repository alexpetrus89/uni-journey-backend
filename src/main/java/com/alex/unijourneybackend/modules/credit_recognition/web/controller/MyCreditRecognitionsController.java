package com.alex.unijourneybackend.modules.credit_recognition.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.credit_recognition.application.query.getmine.GetMyCreditRecognitionsQuery;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;

/** The signed-in student's files on the credits already earned, only to read: they open by themselves with the enrollment. */
@RestController
@RequestMapping("/api/v1/student/credit-recognitions")
public class MyCreditRecognitionsController {

    private final QueryBus queryBus;

    public MyCreditRecognitionsController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<List<CreditRecognitionView>> getMine(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetMyCreditRecognitionsQuery(principal.getName())));
    }
}
