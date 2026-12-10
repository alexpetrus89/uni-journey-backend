/**
 * Official documents of a student career as PDF: booklet printout, transcript of records,
 * degree certificate, enrollment certificate.
 * <p>
 * Spring Modulith application module. It reads the careers (student), the passed exams
 * (booklet) and the personal data (user); none of them knows about it: the links to the
 * documents are added to the careers by {@code web.model.CareerDocumentLinkProcessor}.
 */
@ApplicationModule(displayName = "Documents")
package com.alex.unijourneybackend.modules.document;

import org.springframework.modulith.ApplicationModule;
