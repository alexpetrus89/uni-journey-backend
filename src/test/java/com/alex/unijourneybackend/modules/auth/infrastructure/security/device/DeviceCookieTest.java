package com.alex.unijourneybackend.modules.auth.infrastructure.security.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;

import jakarta.servlet.http.Cookie;

class DeviceCookieTest {

    private final KnownDevices devices = mock(KnownDevices.class);
    private final DeviceCookie cookie = new DeviceCookie(devices);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void aNewDeviceGetsARandomTokenThatScriptsCannotRead() {
        cookie.remember("mario", request, response);

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(devices).remember(eq("mario"), token.capture());
        assertThat(token.getValue()).hasSize(43);
        assertThat(response.getHeader("Set-Cookie"))
            .startsWith(DeviceCookie.NAME + "=" + token.getValue() + ";")
            .contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api/v1/auth", "Max-Age=7776000");
    }

    @Test
    void aDeviceKeepsItsToken() {
        String token = OneTimeTokens.newToken();
        request.setCookies(new Cookie(DeviceCookie.NAME, token));

        cookie.remember("mario", request, response);

        verify(devices).remember("mario", token);
    }

    @Test
    void aMalformedTokenIsIgnored() {
        request.setCookies(new Cookie(DeviceCookie.NAME, "not-a-token"));

        assertThat(cookie.read(request)).isNull();
    }
}
