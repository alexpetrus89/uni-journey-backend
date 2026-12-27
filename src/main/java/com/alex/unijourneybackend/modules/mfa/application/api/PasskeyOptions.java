package com.alex.unijourneybackend.modules.mfa.application.api;

/** @param json the options for {@code navigator.credentials.create()} or {@code get()}, as WebAuthn Level 3 defines them */
public record PasskeyOptions(PasskeyChallenge challenge, String json) {}
