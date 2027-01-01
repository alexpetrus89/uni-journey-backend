package com.alex.unijourneybackend.modules.institution.domain.model;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/**
 * Who the university is. What is optional is null when missing, never blank.
 *
 * @param name        in full, as on the certificates
 * @param englishName the same for who reads in English; null: {@code name}
 * @param shortName   where there is little room: the head of the pages, the sender of the e-mails
 * @param website     https only: it becomes a link of every page
 * @param language    of the e-mails and of the notifications, which are written before knowing who reads them
 */
public record Institution(
    String name,
    String englishName,
    String shortName,
    BrandColor color,
    String address,
    String phone,
    String email,
    String website,
    Language language
) {

    public static final int NAME_MAX_LENGTH = 120;
    public static final int SHORT_NAME_MAX_LENGTH = 30;
    public static final int ADDRESS_MAX_LENGTH = 200;
    public static final int PHONE_MAX_LENGTH = 30;
    public static final int EMAIL_MAX_LENGTH = 120;
    public static final int WEBSITE_MAX_LENGTH = 200;

    private static final Pattern PHONE = Pattern.compile("\\+?[0-9][0-9 ()./-]{3,}[0-9]");
    /** The parts of the domain cannot hold the dot that separates them: one way only to read an address, so no slow input. */
    private static final Pattern EMAIL = Pattern.compile("[^\\s@<>\"]+@[^\\s@<>\".]+(\\.[^\\s@<>\".]+)+");

    public Institution {
        name = text(name, "name", NAME_MAX_LENGTH);
        englishName = text(englishName, "English name", NAME_MAX_LENGTH);
        shortName = text(shortName, "short name", SHORT_NAME_MAX_LENGTH);
        address = text(address, "address", ADDRESS_MAX_LENGTH);
        phone = text(phone, "telephone number", PHONE_MAX_LENGTH);
        email = text(email, "e-mail address", EMAIL_MAX_LENGTH);
        website = text(website, "website", WEBSITE_MAX_LENGTH);
        Guard.notNull(name, "The name is mandatory.");
        Guard.notNull(shortName, "The short name is mandatory.");
        Guard.notNull(color, "The colour is mandatory.");
        Guard.notNull(language, "The language is mandatory.");
        Guard.isTrue(phone == null || PHONE.matcher(phone).matches(), "The telephone number is not valid.");
        Guard.isTrue(email == null || EMAIL.matcher(email).matches(), "The e-mail address is not valid.");
        Guard.isTrue(website == null || isHttps(website), "The website must be an address that starts with https://.");
    }

    /** Trimmed, null when blank. Control characters would break the head of an e-mail. */
    private static String text(String value, String what, int maxLength) {
        if (value == null || value.isBlank()) return null;
        String trimmed = value.trim();
        Guard.isTrue(trimmed.length() <= maxLength, "The %s must be at most %d characters.".formatted(what, maxLength));
        Guard.isTrue(trimmed.chars().noneMatch(Character::isISOControl), "The %s must be on one line.".formatted(what));
        return trimmed;
    }

    private static boolean isHttps(String website) {
        try {
            URI uri = new URI(website);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (URISyntaxException _) {
            return false;
        }
    }
}
