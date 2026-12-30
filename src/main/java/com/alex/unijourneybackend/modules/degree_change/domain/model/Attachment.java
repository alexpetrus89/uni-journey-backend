package com.alex.unijourneybackend.modules.degree_change.domain.model;

import java.time.Instant;
import java.util.UUID;

import com.alex.unijourneybackend.modules.degree_change.domain.enums.AttachmentType;
import com.alex.unijourneybackend.modules.degree_change.domain.exception.AttachmentRejectedException;

/** A file of a request, without its content, which is read only to be downloaded. */
public record Attachment(UUID id, String fileName, AttachmentType type, int size, Instant uploadedAt) {

    public static final int MAX_SIZE = 5 * 1024 * 1024;
    public static final int NAME_MAX_LENGTH = 150;

    /** Checks a file that has just arrived. */
    public static Attachment received(String fileName, byte[] content, Instant now) {
        if (content.length > MAX_SIZE) throw new AttachmentRejectedException("A file may be at most 5 MB.");
        String name = clean(fileName);
        AttachmentType type = AttachmentType.of(content)
            .filter(found -> found.fits(name))
            .orElseThrow(() -> new AttachmentRejectedException("Only PDF, JPG and PNG files are accepted, with the right extension."));
        return new Attachment(UUID.randomUUID(), name, type, content.length, now);
    }

    /**
     * The last part of a path, without control and formatting characters: among these is the one that shows the rest of
     * a name backwards, with which "gpj.exe" reads "exe.jpg".
     */
    private static String clean(String fileName) {
        String name = fileName == null ? "" : fileName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
            .replaceAll("\\p{C}", "")
            .trim();
        if (name.isEmpty() || name.length() > NAME_MAX_LENGTH)
            throw new AttachmentRejectedException("The name of a file must have from 1 to " + NAME_MAX_LENGTH + " characters.");
        return name;
    }
}
