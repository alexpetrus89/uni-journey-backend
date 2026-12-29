package com.alex.unijourneybackend.modules.auth.infrastructure.security.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;

import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.RandomSessionIds;

class SpaCsrfTokenRepositoryTest {

    /** 256 bits in Base64url: 43 characters. A UUID has 122 random bits. */
    private static final String LONG_TOKEN = "[\\w-]{43}";

    private final SpaCsrfTokenRepository repository = new SpaCsrfTokenRepository();

    @Test
    void aLongRandomTokenTravelsInACookieThatOtherSitesCannotPlant() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        CsrfToken token = repository.generateToken(request);

        repository.saveToken(token, request, response);

        assertThat(token.getToken()).matches(LONG_TOKEN).isNotEqualTo(repository.generateToken(request).getToken());
        assertThat(token.getHeaderName()).isEqualTo("X-XSRF-TOKEN");
        assertThat(response.getHeader("Set-Cookie"))
            .startsWith("__Host-XSRF-TOKEN=" + token.getToken()).contains("Path=/", "Secure").doesNotContain("Domain");
        request.setCookies(response.getCookies());
        assertThat(repository.loadToken(request).getToken()).isEqualTo(token.getToken());
    }

    @Test
    void sessionIdsAreAsLong() {
        assertThat(new RandomSessionIds().generate()).matches(LONG_TOKEN);
    }
}
