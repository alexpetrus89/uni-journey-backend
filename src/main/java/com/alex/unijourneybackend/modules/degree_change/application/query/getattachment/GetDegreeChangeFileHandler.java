package com.alex.unijourneybackend.modules.degree_change.application.query.getattachment;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;

@Service
public class GetDegreeChangeFileHandler implements QueryHandler<GetDegreeChangeFileQuery, AttachmentFile> {

    private final DegreeChangeService service;

    public GetDegreeChangeFileHandler(DegreeChangeService service) {
        this.service = service;
    }

    @Override
    public AttachmentFile handle(GetDegreeChangeFileQuery query) {
        return service.download(query.username(), query.id(), query.attachment());
    }
}
