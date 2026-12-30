package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

/** An attachment to download. */
public record AttachmentFile(String fileName, String mediaType, byte[] content) { // NOSONAR java:S6218 never compared
}
