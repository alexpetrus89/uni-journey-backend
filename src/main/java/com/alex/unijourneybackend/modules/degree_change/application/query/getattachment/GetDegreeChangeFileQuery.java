package com.alex.unijourneybackend.modules.degree_change.application.query.getattachment;

import java.util.UUID;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.AttachmentFile;

/** A file of a request of the student. */
public record GetDegreeChangeFileQuery(String username, UUID id, UUID attachment) implements Query<AttachmentFile> {}
