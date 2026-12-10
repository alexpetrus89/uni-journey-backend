package com.alex.unijourneybackend.modules.document.application.port.out;

import java.util.Locale;

import com.alex.unijourneybackend.modules.document.application.readmodel.CareerDocument;

/** Turns a career document into a PDF, in the given language. */
public interface DocumentRendererPort {

    byte[] render(CareerDocument document, Locale locale);
}
