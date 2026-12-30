package com.alex.unijourneybackend.modules.degree_change.web.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;

final class AttachmentResponses {

    private AttachmentResponses() {}

    /** Always saved, never opened in the page: a file from outside must not run under our address. */
    static ResponseEntity<byte[]> download(AttachmentFile file) {
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(file.mediaType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
            // personal data: never kept by the browser or a proxy
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(file.content());
    }
}
