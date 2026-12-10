package com.alex.unijourneybackend.modules.document.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.document.domain.enums.DocumentType;
import com.alex.unijourneybackend.modules.document.web.controller.CareerDocumentController;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.web.model.CareerModel;

/**
 * Adds to each career one {@code document-<type>} link per document issued for its state
 * ({@link DocumentType#isAvailableFor}): in the student's own list the student's endpoint, in
 * an administrator's view (career of a known account) the administrator's one.
 */
@Component
public class CareerDocumentLinkProcessor implements RepresentationModelProcessor<CareerModel> {

    @Override
    public CareerModel process(CareerModel model) {
        if (!model.mine() && model.account() == null) return model;
        CareerStatus status = CareerStatus.valueOf(model.status());
        for (DocumentType type : DocumentType.values()) {
            if (!type.isAvailableFor(status)) continue;
            var builder = model.mine()
                ? linkTo(methodOn(CareerDocumentController.class).getMyDocument(model.register(), type.slug(), null, false, null, null))
                : linkTo(methodOn(CareerDocumentController.class).getStudentDocument(model.account(), model.register(), type.slug(), null, false, null));
            // no query: the language and the download flag are the client's choice
            String href = builder.toUriComponentsBuilder().replaceQuery(null).toUriString();
            model.add(Link.of(href, Rels.DOCUMENT_PREFIX + type.slug()).withType(MediaType.APPLICATION_PDF_VALUE));
        }
        return model;
    }
}
