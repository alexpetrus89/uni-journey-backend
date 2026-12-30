package com.alex.unijourneybackend.modules.degree_change.application.query.getfiletoevaluate;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;

/** A file of one of them. */
public record GetFileToEvaluateQuery(String professor, UUID id, UUID attachment) implements Query<AttachmentFile> {}
