package com.alex.unijourneybackend.modules.mfa.application.api;

/**
 * What the authenticator app needs, shown once: the secret to type, or the QR code (SVG data URI)
 * holding the same {@code otpauth://} address.
 */
public record TotpSetup(String secret, String qrCode) {

    @Override
    public String toString() { return "TotpSetup[secret=******]"; }
}
