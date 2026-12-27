package com.alex.unijourneybackend.modules.mfa.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.mfa.SoftwareAuthenticator;
import com.alex.unijourneybackend.modules.mfa.application.port.out.PasskeyCeremonyPort.Holder;
import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;
import com.alex.unijourneybackend.modules.mfa.infrastructure.webauthn.WebAuthnPasskeyCeremony;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Real keys and signatures, through the same JSON the browser exchanges. */
class WebAuthnPasskeyCeremonyTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final String ORIGIN = "http://localhost:4200";

    private final WebAuthnPasskeyCeremony ceremony = new WebAuthnPasskeyCeremony("localhost", List.of("https://localhost", ORIGIN));
    private final SoftwareAuthenticator authenticator = new SoftwareAuthenticator(ORIGIN);
    private final Holder holder = new Holder(UserId.newId(), "a@uni.it", "Ada Neri");
    private Passkey passkey;

    @BeforeEach
    void register() {
        passkey = registerWith(authenticator);
    }

    private Passkey registerWith(SoftwareAuthenticator device) {
        String challenge = ceremony.newChallenge();
        String answer = device.create(ceremony.creationOptions(holder, List.of(), challenge));
        return ceremony.register(holder, challenge, answer, "Laptop", NOW).orElseThrow();
    }

    @Test
    void theOptionsAskForUserVerificationAndExcludeTheRegisteredOnes() {
        JsonNode options = new JsonMapper().readTree(ceremony.creationOptions(holder, List.of(passkey), "Y2hhbGxlbmdl"));
        assertThat(options.at("/challenge").asString()).isEqualTo("Y2hhbGxlbmdl");
        assertThat(options.at("/rp/id").asString()).isEqualTo("localhost");
        assertThat(options.at("/user/name").asString()).isEqualTo("a@uni.it");
        assertThat(options.at("/authenticatorSelection/userVerification").asString()).isEqualTo("required");
        assertThat(options.at("/excludeCredentials/0/id").asString()).isEqualTo(passkey.id());

        JsonNode request = new JsonMapper().readTree(ceremony.requestOptions(holder, List.of(passkey), "Y2hhbGxlbmdl"));
        assertThat(request.at("/userVerification").asString()).isEqualTo("required");
        assertThat(request.at("/allowCredentials/0/id").asString()).isEqualTo(passkey.id());
    }

    @Test
    void aRegisteredPasskeySigns() {
        assertThat(passkey.label()).isEqualTo("Laptop");
        assertThat(passkey.transports()).as("unknown transports are dropped").isEqualTo("internal");
        assertThat(passkey.lastUsedAt()).isNull();

        String challenge = ceremony.newChallenge();
        String answer = authenticator.get(ceremony.requestOptions(holder, List.of(passkey), challenge));
        assertThat(ceremony.verify(holder, List.of(passkey), challenge, answer, NOW)).hasValueSatisfying(used -> {
            assertThat(used.id()).isEqualTo(passkey.id());
            assertThat(used.lastUsedAt()).isEqualTo(NOW);
            assertThat(used.signatureCount()).isGreaterThan(passkey.signatureCount());
        });
    }

    @Test
    void anAnswerForAnotherChallengeIsRefused() {
        String answer = authenticator.get(ceremony.requestOptions(holder, List.of(passkey), ceremony.newChallenge()));
        assertThat(ceremony.verify(holder, List.of(passkey), ceremony.newChallenge(), answer, NOW)).isEmpty();
    }

    /** What makes a passkey resist phishing: the browser writes the page's address in what is signed. */
    @Test
    void anAnswerGivenToAnotherSiteIsRefused() {
        String challenge = ceremony.newChallenge();
        authenticator.visit("http://localhost:9999");
        String answer = authenticator.get(ceremony.requestOptions(holder, List.of(passkey), challenge));
        assertThat(ceremony.verify(holder, List.of(passkey), challenge, answer, NOW)).isEmpty();
    }

    @Test
    void aPasskeyOfSomeoneElseIsUnknown() {
        SoftwareAuthenticator other = new SoftwareAuthenticator(ORIGIN);
        Passkey othersPasskey = registerWith(other);
        String challenge = ceremony.newChallenge();
        String answer = other.get(ceremony.requestOptions(holder, List.of(othersPasskey), challenge));
        assertThat(ceremony.verify(holder, List.of(passkey), challenge, answer, NOW)).isEmpty();
        assertThat(ceremony.verify(holder, List.of(), challenge, answer, NOW)).isEmpty();
    }

    /** The authenticator counts its signatures: a copy of the key made earlier stays behind. */
    @Test
    void aCounterThatGoesBackIsRefused() {
        String challenge = ceremony.newChallenge();
        String answer = authenticator.get(ceremony.requestOptions(holder, List.of(passkey), challenge));
        assertThat(ceremony.verify(holder, List.of(passkey.usedAt(NOW, 1_000)), challenge, answer, NOW)).isEmpty();
    }

    @Test
    void aMalformedAnswerIsRefused() {
        for (String answer : List.of("{}", "[]", "nonsense", "{\"id\":\"AA\",\"rawId\":\"AA\",\"type\":\"public-key\",\"response\":{}}")) {
            assertThat(ceremony.verify(holder, List.of(passkey), "Y2hhbGxlbmdl", answer, NOW)).isEmpty();
            assertThat(ceremony.register(holder, "Y2hhbGxlbmdl", answer, "x", NOW)).isEmpty();
        }
    }
}
