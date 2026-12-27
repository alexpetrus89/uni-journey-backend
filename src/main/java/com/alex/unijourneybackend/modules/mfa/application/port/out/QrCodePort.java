package com.alex.unijourneybackend.modules.mfa.application.port.out;

/** Draws a QR code locally: its content is a secret and must not reach an online service. */
public interface QrCodePort {

    /** An SVG image as a {@code data:} URI. */
    String svgDataUri(String content);
}
