package com.alex.unijourneybackend.modules.mfa.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.Decoder;

import com.alex.unijourneybackend.modules.mfa.infrastructure.qr.ZxingQrCode;

class ZxingQrCodeTest {

    private static final int QUIET_ZONE = 4;

    @Test
    void theDrawnModulesDecodeToTheContent() throws Exception {
        String content = "otpauth://totp/UniJourney:ops.admin%40unijourney.test?secret=JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP&issuer=UniJourney";
        String uri = new ZxingQrCode().svgDataUri(content);
        assertThat(uri).startsWith("data:image/svg+xml;base64,");
        String svg = new String(Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1)), StandardCharsets.UTF_8);

        Matcher size = Pattern.compile("viewBox=\"0 0 (\\d+) ").matcher(svg);
        assertThat(size.find()).isTrue();
        BitMatrix bits = new BitMatrix(Integer.parseInt(size.group(1)) - 2 * QUIET_ZONE);
        Matcher module = Pattern.compile("M(\\d+) (\\d+)h1").matcher(svg);
        while (module.find()) bits.set(Integer.parseInt(module.group(1)) - QUIET_ZONE, Integer.parseInt(module.group(2)) - QUIET_ZONE);

        assertThat(new Decoder().decode(bits).getText()).isEqualTo(content);
    }
}
