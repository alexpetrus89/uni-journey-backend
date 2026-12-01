package com.alex.unijourneybackend.modules.professor.domain.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Generazione e hashing dei codici d'invito.
 *
 * <p>Formato: {@code XXXX-XXXX-XXXX}, 12 caratteri da un alfabeto di 31 simboli senza quelli
 * ambigui (0/O, 1/I/L), circa 59 bit di entropia: abbastanza da rendere inutile un attacco a
 * tentativi, quindi basta SHA-256 (non serve un hash lento come BCrypt).
 * L'input dell'utente viene normalizzato: maiuscole, trattini e spazi ignorati.
 */
public final class ProfessorInvitationCodes {

    private static final char[] ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int GROUPS = 3;
    private static final int GROUP_LENGTH = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ProfessorInvitationCodes() {}

    public static String generate() {
        StringBuilder code = new StringBuilder(GROUPS * (GROUP_LENGTH + 1));
        for (int group = 0; group < GROUPS; group++) {
            if (group > 0) code.append('-');
            for (int i = 0; i < GROUP_LENGTH; i++)
                code.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return code.toString();
    }

    public static String normalize(String code) {
        return code == null ? "" : code.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    /** SHA-256 esadecimale del codice normalizzato. */
    public static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(normalize(code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
