package com.alex.unijourneybackend.modules.mfa.infrastructure.webauthn;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.webauthn.api.AuthenticatorAssertionResponse;
import org.springframework.security.web.webauthn.api.AuthenticatorAttestationResponse;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.AuthenticatorTransport;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutableCredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCose;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredential;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialCreationOptionsRequest;
import org.springframework.security.web.webauthn.management.ImmutablePublicKeyCredentialRequestOptionsRequest;
import org.springframework.security.web.webauthn.management.ImmutableRelyingPartyRegistrationRequest;
import org.springframework.security.web.webauthn.management.MapPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.MapUserCredentialRepository;
import org.springframework.security.web.webauthn.management.RelyingPartyAuthenticationRequest;
import org.springframework.security.web.webauthn.management.RelyingPartyPublicKey;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.mfa.application.port.out.PasskeyCeremonyPort;
import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.webauthn4j.WebAuthnManager;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/**
 * The ceremonies done by Spring Security's {@link Webauthn4JRelyingPartyOperations}, without its
 * filters and tables: those sign in with a principal of their own, while here a passkey is the
 * second step of a session that already exists. Its repositories are filled, call by call, with the
 * passkeys of the holder alone, so another account's passkey is simply unknown.
 * <p>
 * User verification (fingerprint, face, PIN) is required, not just preferred: with it the
 * authenticator proves something the user has and something he is or knows.
 */
@Component
public class WebAuthnPasskeyCeremony implements PasskeyCeremonyPort {

    private static final Logger log = LoggerFactory.getLogger(WebAuthnPasskeyCeremony.class);

    private static final String NAME = "UniJourney";
    private static final TypeReference<PublicKeyCredential<AuthenticatorAttestationResponse>> ATTESTATION = new TypeReference<>() { };
    private static final TypeReference<PublicKeyCredential<AuthenticatorAssertionResponse>> ASSERTION = new TypeReference<>() { };
    private static final Set<String> KNOWN_TRANSPORTS = Arrays.stream(AuthenticatorTransport.values())
        .map(AuthenticatorTransport::getValue).collect(Collectors.toUnmodifiableSet());
    /** Never used: the verification reads the key from the attestation object. */
    private static final ImmutablePublicKeyCose NO_KEY = new ImmutablePublicKeyCose(new byte[0]);

    private final PublicKeyCredentialRpEntity relyingParty;
    private final Set<String> origins;
    private final WebAuthnManager webAuthn = WebAuthnManager.createNonStrictWebAuthnManager();
    private final JsonMapper json = JsonMapper.builder()
        .addModule(new WebauthnJacksonModule())
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)   // the browsers add fields of their own
        .build();

    public WebAuthnPasskeyCeremony(
        @Value("${app.mfa.passkeys.relying-party-id}") String relyingPartyId,
        @Value("${app.mfa.passkeys.allowed-origins}") List<String> allowedOrigins
    ) {
        this.relyingParty = PublicKeyCredentialRpEntity.builder().id(relyingPartyId).name(NAME).build();
        this.origins = allowedOrigins.stream().map(String::strip).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public String newChallenge() { return Bytes.random().toBase64UrlString(); }

    @Override
    public String creationOptions(Holder holder, List<Passkey> registered, String challenge) {
        return json.writeValueAsString(new Ceremony(holder, registered, challenge).creationOptions());
    }

    @Override
    public Optional<Passkey> register(Holder holder, String challenge, String answer, String label, Instant now) {
        return valid("registration", () -> {
            Ceremony ceremony = new Ceremony(holder, List.of(), challenge);
            CredentialRecord created = ceremony.operations.registerCredential(new ImmutableRelyingPartyRegistrationRequest(
                ceremony.creationOptions(), new RelyingPartyPublicKey(attestation(answer), label)));
            return new Passkey(
                created.getCredentialId().toBase64UrlString(),
                label,
                Objects.requireNonNull(created.getAttestationObject()).toBase64UrlString(),
                created.getTransports().stream().map(AuthenticatorTransport::getValue).sorted().collect(Collectors.joining(",")),
                created.getSignatureCount(),
                created.isBackupEligible(),
                now,
                null);
        });
    }

    @Override
    public String requestOptions(Holder holder, List<Passkey> registered, String challenge) {
        return json.writeValueAsString(new Ceremony(holder, registered, challenge).requestOptions());
    }

    @Override
    public Optional<Passkey> verify(Holder holder, List<Passkey> registered, String challenge, String answer, Instant now) {
        return valid("authentication", () -> {
            Ceremony ceremony = new Ceremony(holder, registered, challenge);
            PublicKeyCredential<AuthenticatorAssertionResponse> credential = json.readValue(answer, ASSERTION);
            ceremony.operations.authenticate(new RelyingPartyAuthenticationRequest(ceremony.requestOptions(), credential));
            CredentialRecord used = Objects.requireNonNull(ceremony.credentials.findByCredentialId(credential.getRawId()));
            String id = used.getCredentialId().toBase64UrlString();
            return registered.stream().filter(passkey -> passkey.id().equals(id)).findFirst().orElseThrow()
                .usedAt(now, used.getSignatureCount());
        });
    }

    // ----- private

    /**
     * Without the transports unknown to the library, which fails on them: WebAuthn lets browsers
     * add new ones, and asks to ignore them.
     */
    private PublicKeyCredential<AuthenticatorAttestationResponse> attestation(String answer) {
        JsonNode credential = json.readTree(answer);
        if (credential.at("/response/transports") instanceof ArrayNode transports)
            transports.removeIf(transport -> !KNOWN_TRANSPORTS.contains(transport.asString("")));
        return json.convertValue(credential, ATTESTATION);
    }

    /**
     * Every refusal is an exception of the library, of its parser or of a missing field, and all
     * of them mean the same to the caller: the answer comes from outside and is not valid.
     */
    private static Optional<Passkey> valid(String ceremony, Supplier<Passkey> check) {
        try {
            return Optional.of(check.get());
        } catch (RuntimeException e) {
            log.warn("Passkey {} refused: {}", ceremony, e.toString().replaceAll("\\R", " "));
            return Optional.empty();
        }
    }

    /** Spring Security's operations on the passkeys of one holder, with a challenge chosen before. */
    private final class Ceremony {

        private final Authentication authentication;
        private final MapUserCredentialRepository credentials = new MapUserCredentialRepository();
        private final Webauthn4JRelyingPartyOperations operations;

        Ceremony(Holder holder, List<Passkey> registered, String challenge) {
            this.authentication = UsernamePasswordAuthenticationToken.authenticated(holder.username(), null, List.of());
            Bytes userId = userId(holder.accountId());
            MapPublicKeyCredentialUserEntityRepository users = new MapPublicKeyCredentialUserEntityRepository();
            users.save(ImmutablePublicKeyCredentialUserEntity.builder()
                .id(userId).name(holder.username()).displayName(holder.displayName()).build());
            registered.stream().map(passkey -> record(passkey, userId)).forEach(credentials::save);

            Bytes bytes = Bytes.fromBase64(challenge);
            this.operations = new Webauthn4JRelyingPartyOperations(users, credentials, relyingParty, origins);
            operations.setWebAuthnManager(webAuthn);
            operations.setCustomizeCreationOptions(options -> options.challenge(bytes).authenticatorSelection(
                AuthenticatorSelectionCriteria.builder()
                    .userVerification(UserVerificationRequirement.REQUIRED)
                    .residentKey(ResidentKeyRequirement.PREFERRED)
                    .build()));
            operations.setCustomizeRequestOptions(options -> options.challenge(bytes).userVerification(UserVerificationRequirement.REQUIRED));
        }

        PublicKeyCredentialCreationOptions creationOptions() {
            return operations.createPublicKeyCredentialCreationOptions(new ImmutablePublicKeyCredentialCreationOptionsRequest(authentication));
        }

        PublicKeyCredentialRequestOptions requestOptions() {
            return operations.createCredentialRequestOptions(new ImmutablePublicKeyCredentialRequestOptionsRequest(authentication));
        }

        private static CredentialRecord record(Passkey passkey, Bytes userId) {
            return ImmutableCredentialRecord.builder()
                .credentialType(PublicKeyCredentialType.PUBLIC_KEY)
                .credentialId(Bytes.fromBase64(passkey.id()))
                .userEntityUserId(userId)
                .publicKey(NO_KEY)
                .attestationObject(Bytes.fromBase64(passkey.attestationObject()))
                .signatureCount(passkey.signatureCount())
                .uvInitialized(true)
                .backupEligible(passkey.synced())
                .transports(Arrays.stream(passkey.transports().split(",")).filter(value -> !value.isEmpty())
                    .map(AuthenticatorTransport::valueOf).collect(Collectors.toSet()))
                .label(passkey.label())
                .build();
        }

        /** The account id as 16 bytes: opaque, as WebAuthn asks, since the authenticator may show it. */
        private static Bytes userId(UserId accountId) {
            return new Bytes(ByteBuffer.allocate(16)
                .putLong(accountId.id().getMostSignificantBits()).putLong(accountId.id().getLeastSignificantBits()).array());
        }
    }
}
