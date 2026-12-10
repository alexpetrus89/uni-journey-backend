package com.alex.unijourneybackend.modules.document.application.readmodel;

import java.util.Objects;

/** A rendered PDF and the name to download it with. */
public record PdfFile(String fileName, byte[] content) {

    public PdfFile {
        Objects.requireNonNull(fileName, "fileName must not be null");
        Objects.requireNonNull(content, "content must not be null");
    }
}
