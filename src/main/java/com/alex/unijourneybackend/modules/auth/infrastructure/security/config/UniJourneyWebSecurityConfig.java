package com.alex.unijourneybackend.modules.auth.infrastructure.security.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

import jakarta.servlet.http.Cookie;

import com.alex.unijourneybackend.modules.auth.application.policy.SessionPolicy;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.SessionLifetimeFilter;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.authorization.AdminAreaAuthorizationManager;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyAccessDeniedHandler;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyAuthenticationEntryPoint;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.handler.UniJourneyOAuth2AuthenticationSuccessHandler;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.provider.OAuth2UserServiceProvider;
import com.alex.unijourneybackend.infrastructure.config.mapping.PathsByRoleMappings;
import com.alex.unijourneybackend.infrastructure.websocket.UniJourneyWebSocketConfig;


@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class UniJourneyWebSecurityConfig {

	// constants
	private static final String STUDENT = "STUDENT";
	private static final String PROFESSOR = "PROFESSOR";
	private static final String LOGIN_PAGE = "/api/v1/auth/login";
	private static final String LOGOUT_PAGE = "/api/v1/auth/logout";
	/** {@code server.servlet.session.cookie.name}. */
	static final String SESSION_COOKIE = "__Host-SESSION";

	// instance variables
	private final PathsByRoleMappings paths;
	private final OAuth2UserServiceProvider provider;
	private final UniJourneyOAuth2AuthenticationSuccessHandler handler;
	private final UniJourneyAuthenticationEntryPoint authenticationEntryPoint;
	private final UniJourneyAccessDeniedHandler accessDeniedHandler;


	public UniJourneyWebSecurityConfig(
		PathsByRoleMappings paths,
		OAuth2UserServiceProvider provider,
		UniJourneyOAuth2AuthenticationSuccessHandler handler,
		UniJourneyAuthenticationEntryPoint authenticationEntryPoint,
		UniJourneyAccessDeniedHandler accessDeniedHandler
	) {
		this.paths = paths;
		this.provider = provider;
		this.handler = handler;
		this.authenticationEntryPoint = authenticationEntryPoint;
		this.accessDeniedHandler = accessDeniedHandler;
	}


	/**
	 * Provides an AuthenticationManager bean for managing authentication.
	 * @param authConfig the AuthenticationConfiguration bean
	 * @return AuthenticationManager that uses the provided UserDetailsService
	 */
    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) {
        return authConfig.getAuthenticationManager();
    }


	/** A bean, because the login controller rotates the token after signing in. */
	@Bean
	CsrfTokenRepository csrfTokenRepository() {
		return new SpaCsrfTokenRepository();
	}


	/**
	 * Spring Security's request firewall, which by default checks parameter names but not values.
	 * U+0000 has no meaning in any parameter and PostgreSQL refuses it in text: stopped here it is a
	 * bad request, further on a database error. JSON bodies: {@code NullCharacterRejectingDeserializer}.
	 */
	@Bean
	HttpFirewall httpFirewall() {
		StrictHttpFirewall firewall = new StrictHttpFirewall();
		firewall.setAllowedParameterValues(value -> value.indexOf('\0') < 0);
		return firewall;
	}


	/**
	 * Configures the security filter chain for the application.
	 * @param http the HttpSecurity object
	 * @return SecurityFilterChain for the application
	 */
    @Bean
	@SuppressWarnings({"java:S4502", "java:S3372", "java:S2092"})   // "null": Customizer (Spring Security) carries no null annotations
	SecurityFilterChain securityFilterChain(
		HttpSecurity http,
		UserDetailsService uds,
		CsrfTokenRepository csrfTokenRepository,
		AdminAreaAuthorizationManager adminArea,
		SessionPolicy sessionPolicy,
		Clock clock
	){
		return http
			.authorizeHttpRequests(requests -> requests
				.requestMatchers(paths.publicUrlsArray()).permitAll()
				// any account, also before it picks the role to act with
				.requestMatchers(paths.authenticatedUrlsArray()).authenticated()
				// separation of duties: the authorities hold only the ACTIVE role, and each area
				// accepts only its own role (an admin who is also a student acts as a student
				// only after switching role). In the admin area the admin's permissions, read
				// on every request, must cover the panel too (the super admin has them all).
				.requestMatchers(paths.adminUrlsArray()).access(adminArea::decide)
				.requestMatchers(paths.studentUrlsArray()).hasRole(STUDENT)
				.requestMatchers(paths.professorUrlsArray()).hasRole(PROFESSOR)

				// deny by default: an endpoint missing from paths-by-role-mappings.json is refused
				// (EndpointAccessMappingTest fails the build before that happens)
				.anyRequest()
				.denyAll()
			)

			// ⏱ a session ends some hours after its sign-in, in use or not
			.addFilterBefore(new SessionLifetimeFilter(sessionPolicy.maxLifetime(), clock), SecurityContextHolderFilter.class)

			// 🔐 FORM LOGIN (SPA)
			.formLogin(form -> form.disable())

			// 🔐 OAUTH2 (redirect obbligatorio)
			.oauth2Login(oauth2 -> oauth2
				.loginPage(LOGIN_PAGE)
				.userInfoEndpoint(userInfo -> userInfo
					.oidcUserService(provider.googleOidcUserService(uds))
					.userService(provider.gitHubOAuth2UserService(uds))
				)
				.successHandler(handler)
			)

			// 🚪 LOGOUT
			.logout(logout -> logout
				.logoutUrl(LOGOUT_PAGE)
				.invalidateHttpSession(true)
				.clearAuthentication(true)
				.addLogoutHandler(new CookieClearingLogoutHandler(expired(SESSION_COOKIE)))
				.logoutSuccessHandler((req, res, auth) -> res.setStatus(200))
			)

			// 🛡️ CSRF (cookie-based SPA)
			.csrf(csrf -> csrf
				// HttpOnly=false is intentional: Angular SPA needs to read __Host-XSRF-TOKEN
    			// via JavaScript to inject it as X-XSRF-TOKEN request header (RFC standard).
				.csrfTokenRepository(csrfTokenRepository)
				.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
				// Keep CSRF protection enabled for all normal HTTP requests.
				// Only disable it for the WebSocket handshake endpoint because the standard
				// CSRF token exchange is not compatible with WebSocket upgrades.
				.ignoringRequestMatchers(UniJourneyWebSocketConfig.ENDPOINT + "/**")
			)

			// 🔒 HEADERS: HSTS belongs to the TLS edge (nginx), so it is not sent twice
			.headers(headers -> headers.httpStrictTransportSecurity(HeadersConfigurer.HstsConfig::disable))

			// 🚫 NO REDIRECT HTML
			.exceptionHandling(ex -> ex
				.authenticationEntryPoint(authenticationEntryPoint)
				.accessDeniedHandler(accessDeniedHandler)
			)

			.build();
	}

	/** A browser ignores a "__Host-" cookie that is not Secure and for the whole site, also to delete it. */
	private static Cookie expired(String name) {
		Cookie cookie = new Cookie(name, null);
		cookie.setPath("/");
		cookie.setSecure(true);
		cookie.setHttpOnly(true);
		cookie.setMaxAge(0);
		return cookie;
	}
}
