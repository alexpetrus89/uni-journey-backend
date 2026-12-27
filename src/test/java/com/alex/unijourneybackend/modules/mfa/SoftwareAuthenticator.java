package com.alex.unijourneybackend.modules.mfa;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import com.webauthn4j.converter.util.JsonConverter;
import com.webauthn4j.converter.util.ObjectConverter;
import com.webauthn4j.data.AuthenticatorAssertionResponse;
import com.webauthn4j.data.AuthenticatorAttestationResponse;
import com.webauthn4j.data.PublicKeyCredentialCreationOptions;
import com.webauthn4j.data.PublicKeyCredentialRequestOptions;
import com.webauthn4j.data.client.Origin;
import com.webauthn4j.test.authenticator.webauthn.NoneAttestationAuthenticator;
import com.webauthn4j.test.authenticator.webauthn.WebAuthnAuthenticatorAdaptor;
import com.webauthn4j.test.client.ClientPlatform;

import tools.jackson.databind.json.JsonMapper;

/**
 * A browser with a passkey authenticator, in software: it reads the options as the page gets them
 * and answers with the JSON of {@code credential.toJSON()}. The keys and the signatures are real.
 */
public class SoftwareAuthenticator {

    private static final JsonMapper JSON = new JsonMapper();

    private final JsonConverter options = new ObjectConverter().getJsonConverter();
    private final ClientPlatform browser;

    public SoftwareAuthenticator(String origin) {
        browser = new ClientPlatform(new Origin(origin), new WebAuthnAuthenticatorAdaptor(new NoneAttestationAuthenticator()));
    }

    /** The page moves elsewhere, the authenticator is the same. */
    public void visit(String origin) { browser.setOrigin(new Origin(origin)); }

    public String create(String creationOptions) {
        var credential = browser.create(options.readValue(creationOptions, PublicKeyCredentialCreationOptions.class));
        AuthenticatorAttestationResponse response = credential.getResponse();
        return json(credential.getRawId(), Map.of(
            "clientDataJSON", base64(response.getClientDataJSON()),
            "attestationObject", base64(response.getAttestationObject()),
            "transports", List.of("internal", "something-new"),
            "publicKeyAlgorithm", -7));
    }

    public String get(String requestOptions) {
        var credential = browser.get(options.readValue(requestOptions, PublicKeyCredentialRequestOptions.class));
        AuthenticatorAssertionResponse response = credential.getResponse();
        return json(credential.getRawId(), Map.of(
            "clientDataJSON", base64(response.getClientDataJSON()),
            "authenticatorData", base64(response.getAuthenticatorData()),
            "signature", base64(response.getSignature())));
    }

    private static String json(byte[] id, Map<String, Object> response) {
        return JSON.writeValueAsString(Map.of("id", base64(id), "rawId", base64(id), "type", "public-key",
            "authenticatorAttachment", "platform", "clientExtensionResults", Map.of(), "response", response));
    }

    private static String base64(byte[] bytes) { return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
}
