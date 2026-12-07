package com.alex.unijourneybackend.modules.privacy.web.controller;

import java.time.LocalDate;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.privacy.application.query.export.ExportMyDataQuery;
import com.alex.unijourneybackend.modules.privacy.application.readmodel.PersonalDataExport;

/** The signed-in user's personal data, as a JSON file to download. */
@RestController
@RequestMapping("/api/v1/me/data-export")
public class PersonalDataController {

    private final QueryBus queryBus;

    public PersonalDataController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PersonalDataExport> export(Authentication authentication) {
        PersonalDataExport export = queryBus.dispatch(new ExportMyDataQuery(authentication.getName()));
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename("unijourney-my-data-" + LocalDate.now() + ".json").build().toString())
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(export);
    }
}
