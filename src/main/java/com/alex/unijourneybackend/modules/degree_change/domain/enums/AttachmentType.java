package com.alex.unijourneybackend.modules.degree_change.domain.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The files a request accepts, recognised by their first bytes: the name and the type that the browser declares are
 * words of the sender and prove nothing.
 */
public enum AttachmentType {

    PDF("application/pdf", List.of("pdf"), '%', 'P', 'D', 'F', '-'),
    JPEG("image/jpeg", List.of("jpg", "jpeg"), 0xFF, 0xD8, 0xFF),
    PNG("image/png", List.of("png"), 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);

    private final String mediaType;
    private final List<String> extensions;
    private final byte[] signature;

    AttachmentType(String mediaType, List<String> extensions, int... signature) {
        this.mediaType = mediaType;
        this.extensions = extensions;
        this.signature = new byte[signature.length];
        for (int i = 0; i < signature.length; i++) this.signature[i] = (byte) signature[i];
    }

    public static Optional<AttachmentType> of(byte[] content) {
        return Arrays.stream(values()).filter(type -> type.opens(content)).findFirst();
    }

    private boolean opens(byte[] content) {
        return content.length > signature.length
            && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }

    /** A name that says something else would open with another program once saved. */
    public boolean fits(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 && extensions.contains(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    public String mediaType() { return mediaType; }
}
