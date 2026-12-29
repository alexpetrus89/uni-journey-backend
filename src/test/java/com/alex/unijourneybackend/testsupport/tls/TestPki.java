package com.alex.unijourneybackend.testsupport.tls;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import javax.net.ssl.TrustManagerFactory;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * A throwaway certificate authority for the TLS integration tests, the same shape as the dev CA of
 * docker/tls/new-dev-certs.ps1 (EC P-256, ECDSA-SHA256, CA limited to path length 0, leaf
 * certificates with serverAuth only). It lives for one test run, in memory: no file, no password.
 * Shared by the TLS integration tests of Redis and Kafka.
 */
public final class TestPki {

    private static final Duration VALIDITY = Duration.ofHours(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final KeyPair caKeys;
    private final X509Certificate caCertificate;

    /** A leaf certificate and its private key (unencrypted PKCS#8), both PEM. */
    public record Issued(String certificatePem, String privateKeyPem) {}

    public TestPki() {
        try {
            caKeys = newKeyPair();
            X500Name ca = new X500Name("CN=UniJourney test CA");
            X509v3CertificateBuilder builder = builder(ca, ca, caKeys)
                .addExtension(Extension.basicConstraints, true, new BasicConstraints(0))
                .addExtension(Extension.keyUsage, true, new KeyUsage(KeyUsage.keyCertSign | KeyUsage.cRLSign));
            caCertificate = sign(builder);
        } catch (GeneralSecurityException | IOException | OperatorCreationException e) {
            throw new IllegalStateException("Cannot create the test CA", e);
        }
    }

    /** A server certificate for these names: {@code DNS:...} or {@code IP:...}. */
    public Issued issue(String commonName, List<String> subjectAltNames) {
        return issue(commonName, subjectAltNames, KeyPurposeId.id_kp_serverAuth);
    }

    /** A leaf for the given uses: a client's identity (clientAuth), or a server that is also a client. */
    public Issued issue(String commonName, List<String> subjectAltNames, KeyPurposeId... usages) {
        try {
            KeyPair keys = newKeyPair();
            GeneralName[] names = subjectAltNames.stream().map(TestPki::generalName).toArray(GeneralName[]::new);
            X509v3CertificateBuilder builder = builder(
                    new X500Name("CN=UniJourney test CA"), new X500Name("CN=" + commonName), keys)
                .addExtension(Extension.basicConstraints, true, new BasicConstraints(false))
                .addExtension(Extension.keyUsage, true, new KeyUsage(KeyUsage.digitalSignature))
                .addExtension(Extension.extendedKeyUsage, false, new ExtendedKeyUsage(usages))
                .addExtension(Extension.subjectAlternativeName, false, new GeneralNames(names));
            return new Issued(pem(sign(builder)), pkcs8Pem(keys.getPrivate()));
        } catch (GeneralSecurityException | IOException | OperatorCreationException e) {
            throw new IllegalStateException("Cannot issue a test certificate for " + commonName, e);
        }
    }

    public String caCertificatePem() {
        return pem(caCertificate);
    }

    /** Trusts this CA only: what a client verifying the servers needs. */
    public TrustManagerFactory trustManagerFactory() {
        try {
            KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
            trustStore.load(null, null);
            trustStore.setCertificateEntry("test-ca", caCertificate);
            TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init(trustStore);
            return factory;
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Cannot build the test trust store", e);
        }
    }

    private X509v3CertificateBuilder builder(X500Name issuer, X500Name subject, KeyPair subjectKeys) {
        Instant now = Instant.now();
        return new JcaX509v3CertificateBuilder(issuer, new BigInteger(127, RANDOM),
            Date.from(now.minus(Duration.ofMinutes(5))), Date.from(now.plus(VALIDITY)), subject, subjectKeys.getPublic());
    }

    private X509Certificate sign(X509v3CertificateBuilder builder) throws GeneralSecurityException, OperatorCreationException {
        return new JcaX509CertificateConverter()
            .getCertificate(builder.build(new JcaContentSignerBuilder("SHA256withECDSA").build(caKeys.getPrivate())));
    }

    private static KeyPair newKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"), RANDOM);
        return generator.generateKeyPair();
    }

    private static GeneralName generalName(String san) {
        if (san.startsWith("DNS:"))
            return new GeneralName(GeneralName.dNSName, san.substring(4));
        if (san.startsWith("IP:"))
            return new GeneralName(GeneralName.iPAddress, san.substring(3));
        throw new IllegalArgumentException("Not DNS:... or IP:...: " + san);
    }

    /** The key as unencrypted PKCS#8 ("BEGIN PRIVATE KEY"), the form OpenSSL 3 reads for any algorithm. */
    private static String pkcs8Pem(PrivateKey key) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(key.getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + base64 + "\n-----END PRIVATE KEY-----\n";
    }

    private static String pem(Object object) {
        StringWriter out = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(out)) {
            writer.writeObject(object);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }
}
