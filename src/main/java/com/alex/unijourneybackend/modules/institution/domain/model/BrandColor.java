package com.alex.unijourneybackend.modules.institution.domain.model;

import java.util.Locale;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * The colour of the university, "#rrggbb" in lower case. White text is written on it, and it is written on white: the
 * contrast between the two must reach 4.5 to 1, what WCAG 2 asks for normal text (success criterion 1.4.3, level AA).
 */
public record BrandColor(String value) {

    public static final double MIN_CONTRAST = 4.5;

    public BrandColor {
        Guard.notNull(value, "The colour is mandatory.");
        Guard.isTrue(value.matches("#[0-9a-fA-F]{6}"), "The colour must be written as #rrggbb.");
        value = value.toLowerCase(Locale.ROOT);
        Guard.isTrue(contrastWithWhite(value) >= MIN_CONTRAST,
            "The colour is too light: white text on it could not be read (contrast below 4.5 to 1).");
    }

    /** (L1 + 0.05) / (L2 + 0.05), with the relative luminance of white, 1. */
    static double contrastWithWhite(String color) {
        double luminance = 0.2126 * linear(color, 1) + 0.7152 * linear(color, 3) + 0.0722 * linear(color, 5);
        return 1.05 / (luminance + 0.05);
    }

    /** One channel of sRGB without its gamma, 0 to 1. */
    private static double linear(String color, int start) {
        double channel = Integer.parseInt(color.substring(start, start + 2), 16) / 255.0;
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
