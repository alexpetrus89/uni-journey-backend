package com.alex.unijourneybackend.modules.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.alex.unijourneybackend.infrastructure.web.error.ErrorLogger;
import com.alex.unijourneybackend.infrastructure.web.error.GlobalExceptionHandler;
import com.alex.unijourneybackend.infrastructure.web.error.ProblemDetailFactory;
import com.alex.unijourneybackend.modules.auth.application.service.AuthenticationAudit;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.auth.application.service.LoginAttemptService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.device.DeviceCookie;
import com.alex.unijourneybackend.modules.auth.application.service.RedirectLoginService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.RedisAccountSessionRegistry;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import com.alex.unijourneybackend.modules.auth.web.controller.AuthController;
import com.alex.unijourneybackend.modules.auth.web.support.ClientIpResolver;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.infrastructure.security.SecurityUserAdapter;

/** Active role of a multi-role account: /auth/me and PUT /auth/active-role. */
class AuthControllerActiveRoleTest {

    private static final String USERNAME = "mario.rossi@example.com";

    /** The account as stored in the database (roles may change while the session is open). */
    private final AtomicReference<User> stored = new AtomicReference<>();

    private final RedisAccountSessionRegistry registry = mock(RedisAccountSessionRegistry.class);

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private final SecondFactors secondFactors = mock(SecondFactors.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        UserDetailsService uds = mock(UserDetailsService.class);
        when(uds.loadUserByUsername(anyString())).thenAnswer(inv -> {
            if (stored.get() == null) throw new UsernameNotFoundException("user not found");
            return new SecurityUserAdapter(stored.get());
        });

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        when(secondFactors.enrolled(USERNAME)).thenReturn(true);
        AuthController controller = new AuthController(
            mock(AuthenticationManager.class),
            mock(RedirectLoginService.class),
            mock(LoginAttemptService.class),
            mock(ClientIpResolver.class),
            new AccountSessionService(uds, registry, secondFactors, clock),
            mock(AuthenticationAudit.class),
            mock(CsrfTokenRepository.class), new DeviceCookie(mock(KnownDevices.class)));

        mvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory(clock), new ErrorLogger()))
            .build();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void leaveNobodySignedIn() {
        SecurityContextHolder.clearContext();
    }

    private static User account(RoleType first, RoleType... others) {
        User user = new User(USERNAME, "Mario", "Rossi", LocalDate.of(1980, 5, 15),
            new TaxCode("RSSMRA80E15H501Z"), first, new Address("Via Roma 1", "Milano", "Italy", "20121"));
        for (RoleType role : others) user.grantRole(role);
        return user;
    }

    /** What the login leaves in the session: the principal with its automatic active role. */
    private Authentication login() {
        SecurityUserAdapter principal = new SecurityUserAdapter(stored.get());
        principal.eraseCredentials();
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    /** The same session after the second factor was proved at {@code when}. */
    private static Authentication proved(Authentication login, Instant when) {
        List<GrantedAuthority> authorities = new ArrayList<>(login.getAuthorities());
        authorities.add(FactorGrantedAuthority.withAuthority("FACTOR_TOTP").issuedAt(when).build());
        return UsernamePasswordAuthenticationToken.authenticated(login.getPrincipal(), null, authorities);
    }

    private static List<String> authoritiesIn(MockHttpSession session) {
        SecurityContext context = (SecurityContext) session.getAttribute(
            HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(context).as("security context saved in the session").isNotNull();
        return context.getAuthentication().getAuthorities().stream().map(granted -> Objects.requireNonNull(granted).getAuthority()).toList();
    }

    @Test
    void aMultiRoleAccountStartsWithoutActiveRoleAndNoRoleAuthority() throws Exception {
        stored.set(account(RoleType.STUDENT, RoleType.PROFESSOR));
        Authentication auth = login();

        assertThat(auth.getAuthorities()).isEmpty();
        mvc.perform(get("/api/v1/auth/me").principal(auth))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(USERNAME))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_PROFESSOR"))
            .andExpect(jsonPath("$.roles[1]").value("ROLE_STUDENT"))
            .andExpect(jsonPath("$.activeRole").doesNotExist());
    }

    @Test
    void aClosedAccountLosesItsSession() throws Exception {
        stored.set(account(RoleType.STUDENT));
        Authentication auth = login();
        stored.set(null);   // soft deleted meanwhile: no longer found
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/api/v1/auth/me").principal(auth).session(session))
            .andExpect(status().isUnauthorized());

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void meRecordsTheSessionForRevocation() throws Exception {
        stored.set(account(RoleType.ADMIN));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/api/v1/auth/me").principal(login()).session(session)).andExpect(status().isOk());

        verify(registry).register(USERNAME, session.getId());
    }

    @Test
    void aSingleRoleAccountActsWithItsRoleRightAway() throws Exception {
        stored.set(account(RoleType.PROFESSOR));

        mvc.perform(get("/api/v1/auth/me").principal(login()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.roles[0]").value("ROLE_PROFESSOR"))
            .andExpect(jsonPath("$.activeRole").value("ROLE_PROFESSOR"))
            .andExpect(jsonPath("$.secondFactor").value("NOT_NEEDED"));
    }

    @Test
    void anAdministratorDoesNotActAsAdminWithoutTheSecondFactor() throws Exception {
        stored.set(account(RoleType.ADMIN));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/api/v1/auth/me").principal(login()).session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.roles[0]").value("ROLE_ADMIN"))
            .andExpect(jsonPath("$.activeRole").doesNotExist())
            .andExpect(jsonPath("$.secondFactor").value("REQUIRED"));

        assertThat(authoritiesIn(session)).isEmpty();
    }

    @Test
    void theProvedFactorSurvivesMeAndARoleSwitch() throws Exception {
        stored.set(account(RoleType.ADMIN, RoleType.STUDENT));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(put("/api/v1/auth/active-role").principal(proved(login(), NOW)).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_STUDENT\"}"))
            .andExpect(status().isOk());
        assertThat(authoritiesIn(session)).contains("ROLE_STUDENT", "FACTOR_TOTP");

        Authentication student = SecurityContextHolder.getContext().getAuthentication();
        mvc.perform(get("/api/v1/auth/me").principal(student).session(session)).andExpect(status().isOk());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).as("nothing changed, nothing replaced").isSameAs(student);

        mvc.perform(put("/api/v1/auth/active-role").principal(student).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_ADMIN\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activeRole").value("ROLE_ADMIN"))
            .andExpect(jsonPath("$.secondFactor").value("PROVED"));
    }

    @Test
    void theAdminRoleIsRefusedWithoutTheSecondFactor() throws Exception {
        stored.set(account(RoleType.ADMIN, RoleType.STUDENT));
        String body = "{\"role\":\"ROLE_ADMIN\"}";

        mvc.perform(put("/api/v1/auth/active-role").principal(login()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SECOND_FACTOR_REQUIRED"));

        when(secondFactors.enrolled(USERNAME)).thenReturn(false);
        mvc.perform(put("/api/v1/auth/active-role").principal(login()).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SECOND_FACTOR_SETUP_REQUIRED"));
    }

    @Test
    void anOldProofOrAResetFactorTakesTheAdminRoleAway() throws Exception {
        stored.set(account(RoleType.ADMIN));

        mvc.perform(get("/api/v1/auth/me").principal(proved(login(), NOW.minus(Duration.ofHours(12)))))
            .andExpect(jsonPath("$.activeRole").doesNotExist())
            .andExpect(jsonPath("$.secondFactor").value("REQUIRED"));

        when(secondFactors.enrolled(USERNAME)).thenReturn(false);
        mvc.perform(get("/api/v1/auth/me").principal(proved(login(), NOW)))
            .andExpect(jsonPath("$.activeRole").doesNotExist())
            .andExpect(jsonPath("$.secondFactor").value("SETUP_REQUIRED"));
    }

    @Test
    void switchingReplacesTheAuthenticationInTheSessionWithTheActiveRoleOnly() throws Exception {
        stored.set(account(RoleType.STUDENT, RoleType.PROFESSOR, RoleType.ADMIN));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(put("/api/v1/auth/active-role").principal(login()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_STUDENT\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activeRole").value("ROLE_STUDENT"))
            .andExpect(jsonPath("$.roles.length()").value(3))
            .andExpect(jsonPath("$.roles[0]").value("ROLE_ADMIN"));

        assertThat(authoritiesIn(session))
            .contains("ROLE_STUDENT", "STUDENT_ENROLL")
            .doesNotContain("ROLE_ADMIN", "ROLE_PROFESSOR");
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal())
            .isInstanceOfSatisfying(SecurityUserAdapter.class,
                p -> assertThat(p.getActiveRole()).contains(RoleType.STUDENT));
    }

    @Test
    void aRoleTheAccountDoesNotHaveIsRefused() throws Exception {
        stored.set(account(RoleType.STUDENT, RoleType.PROFESSOR));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(put("/api/v1/auth/active-role").principal(login()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_ADMIN\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ROLE_NOT_GRANTED"));

        assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();
    }

    @Test
    void aProfileAddedDuringTheSessionCanBeSelected() throws Exception {
        stored.set(account(RoleType.PROFESSOR));
        Authentication auth = login();                     // single role: PROFESSOR active
        stored.get().grantRole(RoleType.STUDENT);          // e.g. POST /me/profiles/student

        mvc.perform(get("/api/v1/auth/me").principal(auth))
            .andExpect(jsonPath("$.roles.length()").value(2))
            .andExpect(jsonPath("$.activeRole").value("ROLE_PROFESSOR"));

        mvc.perform(put("/api/v1/auth/active-role").principal(auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_STUDENT\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activeRole").value("ROLE_STUDENT"));
    }

    @Test
    void anActiveRoleRemovedByAnAdminIsDroppedFromTheSession() throws Exception {
        stored.set(account(RoleType.STUDENT, RoleType.PROFESSOR, RoleType.ADMIN));
        SecurityUserAdapter principal = new SecurityUserAdapter(stored.get()).withActiveRole(RoleType.STUDENT);
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        stored.get().revokeRole(RoleType.STUDENT);
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/api/v1/auth/me").principal(auth).session(session))
            .andExpect(jsonPath("$.roles.length()").value(2))
            .andExpect(jsonPath("$.activeRole").doesNotExist());

        assertThat(authoritiesIn(session)).isEmpty();
        assertThat(Set.copyOf(stored.get().getRoles())).containsExactlyInAnyOrder(RoleType.PROFESSOR, RoleType.ADMIN);
    }
}
