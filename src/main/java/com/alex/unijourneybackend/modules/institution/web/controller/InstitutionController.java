package com.alex.unijourneybackend.modules.institution.web.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.institution.application.query.getlogo.GetInstitutionLogoQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getnotices.GetNoticesOfTodayQuery;
import com.alex.unijourneybackend.modules.institution.application.query.getprofile.GetInstitutionQuery;
import com.alex.unijourneybackend.modules.institution.web.dto.InstitutionResponse;
import com.alex.unijourneybackend.modules.institution.web.dto.NoticeResponse;

/** Who the university is and what it has to say, for everybody: the frontend asks before it knows who is there. */
@RestController
@RequestMapping("/api/v1/institution")
public class InstitutionController {

    private final QueryBus queryBus;

    public InstitutionController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<InstitutionResponse> get() {
        return ResponseEntity.ok(InstitutionResponse.of(queryBus.dispatch(new GetInstitutionQuery())));
    }

    /** The address the pages use holds the version of the logo ({@code ?v=}): a browser may keep the answer. */
    @GetMapping("/logo")
    public ResponseEntity<byte[]> logo() {
        return queryBus.dispatch(new GetInstitutionLogoQuery())
            .map(logo -> ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .contentType(MediaType.parseMediaType(logo.mediaType()))
                .body(logo.content()))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/notices")
    public ResponseEntity<List<NoticeResponse>> notices() {
        return ResponseEntity.ok(queryBus.dispatch(new GetNoticesOfTodayQuery()).stream().map(NoticeResponse::of).toList());
    }
}
