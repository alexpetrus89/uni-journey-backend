package com.alex.unijourneybackend.modules.document.web.controller;

import java.security.Principal;
import java.util.Locale;
import java.util.NoSuchElementException;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.document.application.query.getcareerdocument.GetCareerDocumentQuery;
import com.alex.unijourneybackend.modules.document.application.readmodel.PdfFile;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * PDF documents of a career ({@link DocumentType}): the logged-in student's own, or any student's
 * for an administrator. The language is {@code ?lang=it|en}, else the Accept-Language, else English.
 * {@code ?download=true} asks the browser to save the file instead of opening it.
 */
@RestController
@RequestMapping("/api/v1")
public class CareerDocumentController {

    static final String MINE = "/api/v1/student/careers/{register}/documents/{type}";
    static final String OF_STUDENT = "/api/v1/students/{id}/careers/{register}/documents/{type}";

    private final QueryBus queryBus;

    public CareerDocumentController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping(path = "/student/careers/{register}/documents/{type}", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getMyDocument(
        @PathVariable String register,
        @PathVariable String type,
        @RequestParam(required = false) String lang,
        @RequestParam(defaultValue = "false") boolean download,
        Principal principal,
        Locale requestLocale
    ) {
        PdfFile pdf = queryBus.dispatch(GetCareerDocumentQuery.mine(
            principal.getName(), register, type(type), DocumentLanguage.resolve(lang, requestLocale)));
        return toResponse(pdf, download);
    }

    @GetMapping(path = "/students/{id}/careers/{register}/documents/{type}", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> getStudentDocument(
        @PathVariable UserId id,
        @PathVariable String register,
        @PathVariable String type,
        @RequestParam(required = false) String lang,
        @RequestParam(defaultValue = "false") boolean download,
        Locale requestLocale
    ) {
        PdfFile pdf = queryBus.dispatch(GetCareerDocumentQuery.of(
            id, register, type(type), DocumentLanguage.resolve(lang, requestLocale)));
        return toResponse(pdf, download);
    }

    private static DocumentType type(String slug) {
        return DocumentType.fromSlug(slug)
            .orElseThrow(() -> new NoSuchElementException("Document type '%s' not found.".formatted(slug)));
    }

    private static ResponseEntity<byte[]> toResponse(PdfFile pdf, boolean download) {
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
            .filename(pdf.fileName())
            .build();
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            // personal data: never kept by the browser or a proxy
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(pdf.content());
    }
}
