package com.alex.unijourneybackend.modules.institution.domain.model;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * The logo of the university. PNG or JPEG, decided by the content and not by what the sender says. SVG is left out: it
 * is a document that may hold scripts, not only a drawing.
 */
public record Logo(String mediaType, byte[] content) {

    public static final int MAX_SIZE = 256 * 1024;
    /** A few kilobytes can unfold into gigabytes of pixels: the sides are read before the picture. */
    public static final int MAX_SIDE = 1024;

    private static final Map<String, String> MEDIA_TYPES = Map.of("png", "image/png", "jpeg", "image/jpeg");
    private static final String NOT_AN_IMAGE = "The logo must be a PNG or JPG image.";

    /** Checks a file that has just arrived: it is opened, because the certificates would fail with one that does not. */
    public static Logo received(byte[] content) {
        Guard.isTrue(content != null && content.length > 0, NOT_AN_IMAGE);
        Guard.isTrue(content.length <= MAX_SIZE, "The logo must be at most 256 KB.");
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new DomainValidationException(NOT_AN_IMAGE);
            ImageReader reader = readers.next();
            try {
                return new Logo(open(reader, input), content);
            } finally {
                reader.dispose();
            }
        } catch (DomainValidationException ex) {
            throw ex;
        } catch (IOException | RuntimeException _) {   // the readers throw both on a file that is broken
            throw new DomainValidationException(NOT_AN_IMAGE);
        }
    }

    /** @return the media type of the picture, once it is known to open */
    private static String open(ImageReader reader, ImageInputStream input) throws IOException {
        String mediaType = MEDIA_TYPES.get(reader.getFormatName().toLowerCase(Locale.ROOT));
        Guard.isTrue(mediaType != null, NOT_AN_IMAGE);
        reader.setInput(input, true, true);
        Guard.isTrue(reader.getWidth(0) <= MAX_SIDE && reader.getHeight(0) <= MAX_SIDE,
            "The logo must be at most 1024 pixels wide and high.");
        reader.read(0);
        return mediaType;
    }
}
