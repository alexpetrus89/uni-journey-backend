package com.alex.unijourneybackend.modules.degree_change.application.query.getfiletoevaluate;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;

@Service
public class GetFileToEvaluateHandler implements QueryHandler<GetFileToEvaluateQuery, AttachmentFile> {

    private final DegreeChangeDesk desk;

    public GetFileToEvaluateHandler(DegreeChangeDesk desk) {
        this.desk = desk;
    }

    @Override
    public AttachmentFile handle(GetFileToEvaluateQuery query) {
        return desk.download(query.professor(), query.id(), query.attachment());
    }
}
