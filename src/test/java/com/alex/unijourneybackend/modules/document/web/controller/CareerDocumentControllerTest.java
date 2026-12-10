package com.alex.unijourneybackend.modules.document.web.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Clock;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.document.application.query.getcareerdocument.GetCareerDocumentQuery;
import com.alex.unijourneybackend.modules.document.application.readmodel.PdfFile;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;

class CareerDocumentControllerTest {

    private static final Principal ME = () -> "giulia@unijourney.test";

    private final QueryBus queryBus = mock(QueryBus.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CareerDocumentController(queryBus))
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(Clock.systemUTC()), new ErrorLogger()))
            .build();
        when(queryBus.dispatch(any(GetCareerDocumentQuery.class))).thenReturn(new PdfFile("booklet-100011.pdf", "%PDF-1.7".getBytes()));
    }

    @Test
    void servesThePdfInlineInTheRequestLanguage() throws Exception {
        mvc.perform(get("/api/v1/student/careers/100011/documents/booklet").principal(ME).header("Accept-Language", "it-IT"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf"))
            .andExpect(header().string("Content-Disposition", "inline; filename=\"booklet-100011.pdf\""))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().bytes("%PDF-1.7".getBytes()));

        verify(queryBus).dispatch(GetCareerDocumentQuery.mine("giulia@unijourney.test", "100011", DocumentType.BOOKLET, Locale.ITALIAN));
    }

    @Test
    void downloadsAsAttachmentInTheRequestedLanguage() throws Exception {
        mvc.perform(get("/api/v1/student/careers/100011/documents/transcript?lang=en&download=true").principal(ME).header("Accept-Language", "it"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", "attachment; filename=\"booklet-100011.pdf\""));

        verify(queryBus).dispatch(GetCareerDocumentQuery.mine("giulia@unijourney.test", "100011", DocumentType.TRANSCRIPT, Locale.ENGLISH));
    }

    @Test
    void anUnknownDocumentTypeIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/student/careers/100011/documents/diploma").principal(ME))
            .andExpect(status().isNotFound());
    }
}
