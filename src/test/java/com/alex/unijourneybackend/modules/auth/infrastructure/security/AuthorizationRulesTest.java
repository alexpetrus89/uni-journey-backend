package com.alex.unijourneybackend.modules.auth.infrastructure.security;

import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.auth.application.policy.SessionPolicy;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.authorization.AdminAreaAuthorizationManager;
import com.alex.unijourneybackend.infrastructure.config.paths.UniJourneyPathsConfig;
import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailResponseWriter;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.config.UniJourneyWebSecurityConfig;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyAccessDeniedHandler;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyAuthenticationEntryPoint;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyOAuth2AuthenticationSuccessHandler;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.provider.OAuth2UserServiceProvider;

import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;

import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the real security filter chain (UniJourneyWebSecurityConfig + paths-by-role-mappings.json)
 * against every REST endpoint of the application and checks who gets through.
 * <p>
 * The table below is the access policy. When you add an endpoint, add it here too: a path missing
 * from the JSON falls through to {@code anyRequest().authenticated()} and any logged-in user can
 * call it, which this test reports as a failure for the roles that must get 403.
 */
@SpringJUnitWebConfig(AuthorizationRulesTest.SecurityTestConfig.class)
class AuthorizationRulesTest {

    private static final String ANONYMOUS = "ANONYMOUS";
    /** Logged in, but no active role chosen yet (multi-role account right after login). */
    private static final String NO_ACTIVE_ROLE = "NO_ACTIVE_ROLE";
    /** A session acting as ADMIN that never proved the second factor (e.g. older than the MFA). */
    private static final String ADMIN_WITHOUT_FACTOR = "ADMIN_WITHOUT_FACTOR";
    private static final List<String> ROLES = List.of(ANONYMOUS, NO_ACTIVE_ROLE, "STUDENT", "PROFESSOR", "ADMIN", ADMIN_WITHOUT_FACTOR);

    /**
     * Who may call an endpoint. The authorities hold only the ACTIVE role: each area accepts only
     * its own role (separation of duties, an admin does not get into the student area).
     */
    private enum Access {
        PUBLIC(Map.of(ANONYMOUS, 200, NO_ACTIVE_ROLE, 200, "STUDENT", 200, "PROFESSOR", 200, "ADMIN", 200, ADMIN_WITHOUT_FACTOR, 200)),
        AUTHENTICATED(Map.of(ANONYMOUS, 401, NO_ACTIVE_ROLE, 200, "STUDENT", 200, "PROFESSOR", 200, "ADMIN", 200, ADMIN_WITHOUT_FACTOR, 200)),
        STUDENT(Map.of(ANONYMOUS, 401, NO_ACTIVE_ROLE, 403, "STUDENT", 200, "PROFESSOR", 403, "ADMIN", 403, ADMIN_WITHOUT_FACTOR, 403)),
        PROFESSOR(Map.of(ANONYMOUS, 401, NO_ACTIVE_ROLE, 403, "STUDENT", 403, "PROFESSOR", 200, "ADMIN", 403, ADMIN_WITHOUT_FACTOR, 403)),
        ADMIN(Map.of(ANONYMOUS, 401, NO_ACTIVE_ROLE, 403, "STUDENT", 403, "PROFESSOR", 403, "ADMIN", 200, ADMIN_WITHOUT_FACTOR, 403)),
        /** Not listed in paths-by-role-mappings.json: denied by default, whoever asks. */
        DENIED(Map.of(ANONYMOUS, 401, NO_ACTIVE_ROLE, 403, "STUDENT", 403, "PROFESSOR", 403, "ADMIN", 403, ADMIN_WITHOUT_FACTOR, 403));

        final Map<String, Integer> expected;

        Access(Map<String, Integer> expected) { this.expected = expected; }
    }

    private record Endpoint(HttpMethod method, String path, Access access) {}

    private static final List<Endpoint> ENDPOINTS = List.of(
        // auth & public
        new Endpoint(HttpMethod.GET, "/api/v1/csrf", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/auth/login", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/auth/me", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/auth/profile", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/registration", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/registration/activation", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/client-errors", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/password/forgot", Access.PUBLIC),
        new Endpoint(HttpMethod.POST, "/api/v1/password/reset", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/password/policy", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/degree-course/catalog", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/curricula", Access.PUBLIC),
        new Endpoint(HttpMethod.GET, "/api/v1/course/read/public/INGEGNERIA", Access.PUBLIC),

        // any logged-in account, also with no active role
        new Endpoint(HttpMethod.PUT, "/api/v1/auth/active-role", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/auth/second-factor", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.PUT, "/api/v1/me/password", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/me/second-factor", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/me/second-factor/totp", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/me/second-factor/totp/confirmation", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/me/second-factor/recovery-codes", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.DELETE, "/api/v1/admins/1/second-factor", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/me/profiles/student", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/me/profiles/professor", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/me/account", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/me/data-export", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/accounts/locked", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/audit-events", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/auth/blocked-ips", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/auth/blocked-ips/10.0.0.7/unblock", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/accounts/00000000-0000-0000-0000-000000000001/unlock", Access.ADMIN),
        new Endpoint(HttpMethod.PUT, "/api/v1/accounts/00000000-0000-0000-0000-000000000001/password", Access.ADMIN),
        new Endpoint(HttpMethod.PUT, "/api/v1/me/account/contact", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/notification/read/all", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.POST, "/api/v1/notification/1/read", Access.AUTHENTICATED),

        // student
        new Endpoint(HttpMethod.GET, "/api/v1/examination-appeal/available", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/examination-appeal/booked", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/examination-appeal/1/booking", Access.STUDENT),
        new Endpoint(HttpMethod.DELETE, "/api/v1/examination-appeal/1/booking", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/examination-outcome", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/examination-outcome/1", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/examination-outcome/1/resolve", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/examination/booklet", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/examination/from-outcome/1", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/study-plan", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/study-plan/courses", Access.STUDENT),
        new Endpoint(HttpMethod.PUT, "/api/v1/study-plan/swap", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/student/degree-changes", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/student/degree-changes", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/student/degree-changes/1/submission", Access.STUDENT),
        new Endpoint(HttpMethod.POST, "/api/v1/student/degree-changes/1/attachments", Access.STUDENT),
        new Endpoint(HttpMethod.GET, "/api/v1/student/degree-changes/1/attachments/2", Access.STUDENT),

        // professor
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/courses", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/duties", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/curricula", Access.PROFESSOR),
        new Endpoint(HttpMethod.POST, "/api/v1/teaching/curricula/drafts", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/curricula/1/draft", Access.PROFESSOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/teaching/curricula/1/draft", Access.PROFESSOR),
        new Endpoint(HttpMethod.POST, "/api/v1/teaching/curricula/1/draft/publication", Access.PROFESSOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/teaching/curricula/1/withdrawal", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/degree-changes", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/degree-changes/1/attachments/1", Access.PROFESSOR),
        new Endpoint(HttpMethod.POST, "/api/v1/teaching/degree-changes/1/acceptance", Access.PROFESSOR),
        new Endpoint(HttpMethod.POST, "/api/v1/teaching/degree-changes/1/rejection", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/appeals", Access.PROFESSOR),
        new Endpoint(HttpMethod.POST, "/api/v1/teaching/appeals", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/appeals/1", Access.PROFESSOR),
        new Endpoint(HttpMethod.DELETE, "/api/v1/teaching/appeals/1", Access.PROFESSOR),
        new Endpoint(HttpMethod.GET, "/api/v1/teaching/appeals/1/outcomes", Access.PROFESSOR),
        new Endpoint(HttpMethod.PUT, "/api/v1/teaching/appeals/1/outcomes/100001", Access.PROFESSOR),

        // admin
        new Endpoint(HttpMethod.GET, "/api/v1/accounts/1", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/accounts/1/profiles/STUDENT", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/accounts/1/profiles/ADMIN", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/accounts/1/profiles/PROFESSOR", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/admins", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/admins", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/admins/1", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/admins/1", Access.ADMIN),
        new Endpoint(HttpMethod.PUT, "/api/v1/admins/1/permissions", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/me/admin-access", Access.AUTHENTICATED),
        new Endpoint(HttpMethod.GET, "/api/v1/system/vault/authorize", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/students", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/students", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/students/1", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/students/1", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/professors", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/professors", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/professors/1", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/professors/1", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/professors/invitations", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/professor-duties", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/professor-duties/1/CURRICULA/professors", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/professor-duties/1/CURRICULA/professors/2", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/courses", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/courses/assignable-professors", Access.ADMIN),
        new Endpoint(HttpMethod.PUT, "/api/v1/courses/1/professor", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/courses/1/professor", Access.ADMIN),
        new Endpoint(HttpMethod.PUT, "/api/v1/courses/1/modules/2/professor", Access.ADMIN),
        new Endpoint(HttpMethod.DELETE, "/api/v1/courses/1/modules/2/professor", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/system/observability/authorize", Access.ADMIN),
        new Endpoint(HttpMethod.GET, "/api/v1/system/websocket", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/system/restart", Access.ADMIN),
        new Endpoint(HttpMethod.POST, "/api/v1/system/shutdown", Access.ADMIN),

        // deny by default: a path nobody mapped is refused, whoever asks
        new Endpoint(HttpMethod.GET, "/api/v1/not-mapped-anywhere", Access.DENIED),
        new Endpoint(HttpMethod.GET, "/actuator/env", Access.DENIED)
    );

    static Stream<Arguments> cases() {
        List<Arguments> cases = new ArrayList<>();
        for (Endpoint endpoint : ENDPOINTS)
            for (String role : ROLES)
                cases.add(Arguments.of(endpoint.method(), endpoint.path(), role, endpoint.access().expected.get(role)));
        return cases.stream();
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        // Another test class may have left its sign-in on this thread: springSecurity() would add it to every request
        TestSecurityContextHolder.clearContext();
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @ParameterizedTest(name = "{2} {0} {1} -> {3}")
    @MethodSource("cases")
    void accessPolicyIsEnforced(HttpMethod method, String path, String role, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder request = request(method, path).with(csrf());
        if (NO_ACTIVE_ROLE.equals(role))
            request = request.with(user("someone").authorities(List.of()));
        else if (ADMIN_WITHOUT_FACTOR.equals(role))
            request = request.with(user("someone").roles("ADMIN"));
        else if ("ADMIN".equals(role))
            request = request.with(user("someone").authorities(
                new SimpleGrantedAuthority("ROLE_ADMIN"), FactorGrantedAuthority.fromAuthority("FACTOR_TOTP")));
        else if (!ANONYMOUS.equals(role))
            request = request.with(user("someone").roles(role));


        mvc.perform(request).andExpect(status().is(expectedStatus));
    }


    /** What another site could make the browser send: the cookies are there, the token is not. */
    @Test
    void everyChangeWithoutTheCsrfTokenIsRefused() throws Exception {
        for (Endpoint endpoint : ENDPOINTS)
            if (!HttpMethod.GET.equals(endpoint.method()))
                mvc.perform(request(endpoint.method(), endpoint.path()).with(user("someone").roles("STUDENT", "PROFESSOR", "ADMIN")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.properties.code").value("CSRF_TOKEN_INVALID"));
    }

    /** "__Host-" is a promise the browser checks: without Secure and Path=/ it drops the cookie, or its deletion. */
    @Test
    void theSignOutDeletesTheCookiesAsTheBrowserWants() throws Exception {
        List<String> cookies = mvc.perform(request(HttpMethod.POST, "/api/v1/auth/logout").with(user("someone")).with(csrf()))
            .andExpect(status().isOk()).andReturn().getResponse().getHeaders("Set-Cookie");

        assertThat(cookies).anyMatch(cookie -> cookie.startsWith("__Host-SESSION=;"))
            .allMatch(cookie -> cookie.startsWith("__Host-"))
            .allMatch(cookie -> cookie.contains("Path=/;") && cookie.contains("Secure") && !cookie.contains("Domain"));
    }

    @Test
    void theAnswerSaysThatTheSecondFactorIsMissing() throws Exception {
        mvc.perform(request(HttpMethod.GET, "/api/v1/students").with(user("someone").roles("ADMIN")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.properties.code").value("SECOND_FACTOR_REQUIRED"));
    }

    @Test
    void aSessionPastItsLifetimeIsNoLongerSignedIn() throws Exception {
        SecurityContext context = new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated("someone", null, AuthorityUtils.createAuthorityList("ROLE_STUDENT")));
        for (int hours : List.of(11, 13)) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
            session.setAttribute("unijourney.signed-in-at", Instant.now().minus(Duration.ofHours(hours)).toEpochMilli());

            mvc.perform(request(HttpMethod.GET, "/api/v1/me/account").session(session))
                .andExpect(status().is(hours < 12 ? 200 : 401));
        }
    }

    // =========================
    // Test context: the real security configuration, a stub controller answering 200 everywhere
    // =========================
    @RestController
    static class AnyEndpoint {
        @RequestMapping("/**")
        String ok() { return "ok"; }
    }

    @Configuration
    @EnableWebMvc
    @Import({ UniJourneyWebSecurityConfig.class, UniJourneyPathsConfig.class, AnyEndpoint.class })
    static class SecurityTestConfig {

        /** The admin here is the super admin: the panels of the others are AdminAreaAuthorizationManagerTest's. */
        @Bean
        AdminAreaAuthorizationManager adminAreaAuthorizationManager() {
            SecondFactors enrolled = mock(SecondFactors.class);
            when(enrolled.enrolled("someone")).thenReturn(true);
            return new AdminAreaAuthorizationManager(username ->
                Optional.of(new AdminAccessView("1", true, Set.of(), "1")), enrolled, Clock.systemUTC());
        }

        @Bean
        Clock clock() { return Clock.systemUTC(); }

        @Bean
        SessionPolicy sessionPolicy() { return new SessionPolicy(Duration.ofHours(12)); }

        @Bean
        ProblemDetailFactory problemDetailFactory() { return new ProblemDetailFactory(Clock.systemUTC()); }

        @Bean
        ProblemDetailResponseWriter problemDetailResponseWriter() { return new ProblemDetailResponseWriter(JsonMapper.builder().build()); }

        @Bean
        ErrorLogger errorLogger() { return new ErrorLogger(); }

        @Bean
        UniJourneyAuthenticationEntryPoint entryPoint(ProblemDetailFactory f, ProblemDetailResponseWriter w, ErrorLogger l) {
            return new UniJourneyAuthenticationEntryPoint(f, w, l);
        }

        @Bean
        UniJourneyAccessDeniedHandler accessDeniedHandler(ProblemDetailFactory f, ProblemDetailResponseWriter w, ErrorLogger l) {
            return new UniJourneyAccessDeniedHandler(f, w, l);
        }

        @Bean
        UniJourneyOAuth2AuthenticationSuccessHandler oauth2SuccessHandler() {
            return mock(UniJourneyOAuth2AuthenticationSuccessHandler.class);
        }

        @Bean
        @SuppressWarnings("unchecked")
        OAuth2UserServiceProvider oauth2UserServiceProvider() {
            OAuth2UserServiceProvider provider = mock(OAuth2UserServiceProvider.class);
            when(provider.googleOidcUserService(any())).thenReturn(new OidcUserService());
            when(provider.gitHubOAuth2UserService(any()))
                .thenReturn((OAuth2UserService<OAuth2UserRequest, OAuth2User>) mock(OAuth2UserService.class));
            return provider;
        }

        @Bean
        UserDetailsService userDetailsService() { return mock(UserDetailsService.class); }

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("google")
                .clientId("test").clientSecret("test")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .authorizationUri("https://example.com/auth").tokenUri("https://example.com/token")
                .build());
        }
    }
}
