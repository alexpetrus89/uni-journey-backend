package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user.CustomOAuth2User;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user.CustomOidcUser;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user.FederatedUser;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.exception.GitHubEmailFetchException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;


@Service
public class FederatedUserServiceImpl implements FederatedUserService {

    // logger
    private final Logger logger = LoggerFactory.getLogger(FederatedUserServiceImpl.class);
    private static final URI GITHUB_EMAILS_URI = URI.create("https://api.github.com/user/emails");
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    // instance variable
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final FederatedIdentities identities;

    public FederatedUserServiceImpl(HttpClient httpClient, ObjectMapper objectMapper, FederatedIdentities identities) {
        this.identities = identities;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public FederatedUser mapOidcUser(OidcUser oidcUser, UserDetailsService uds) {
        // no local account can be linked without an email verified by the provider
        if (!Boolean.TRUE.equals(oidcUser.getEmailVerified()) || !StringUtils.hasText(oidcUser.getEmail()))
            throw new OAuth2AuthenticationException(new OAuth2Error("email_not_verified"));

        UserDetails userDetails = account("google", oidcUser.getSubject(), oidcUser.getEmail(), uds);
        return new CustomOidcUser(userDetails, oidcUser.getIdToken(), oidcUser.getUserInfo());
    }


    @Override
    public FederatedUser mapGitHubUser(OAuth2User oauth2User, OAuth2UserRequest userRequest, UserDetailsService uds) {
        String email = fetchVerifiedPrimaryEmail(userRequest.getAccessToken().getTokenValue());
        UserDetails userDetails = account("github", oauth2User.getName(), email, uds);
        return new CustomOAuth2User(userDetails, oauth2User);
    }


    private UserDetails account(String provider, String subject, String email, UserDetailsService uds) {
        String username = identities.usernameOf(provider, subject, email)
            .orElseThrow(() -> new OAuth2AuthenticationException(new OAuth2Error("no_account_for_identity")));
        return uds.loadUserByUsername(username);
    }


    /**
     * Fetches the primary AND verified email of the authenticated GitHub user.
     * @throws GitHubEmailFetchException if the call fails or no such email exists
     */
    private String fetchVerifiedPrimaryEmail(String token) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(GITHUB_EMAILS_URI)
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/vnd.github+json")
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                logger.error("GitHub API returned status: {}", response.statusCode());
                throw new GitHubEmailFetchException("GitHub API returned unexpected status: " + response.statusCode());
            }

            for (JsonNode node : objectMapper.readTree(response.body())) {
                if (node.path("primary").asBoolean(false) && node.path("verified").asBoolean(false)) {
                    String email = node.path("email").asString(null);
                    if (StringUtils.hasText(email)) return email;
                }
            }

            throw new GitHubEmailFetchException("No verified primary email found in GitHub account");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GitHubEmailFetchException("Thread interrupted while fetching email from GitHub", e);
        } catch (IOException | JacksonException e) {
            throw new GitHubEmailFetchException("Failed to fetch email from GitHub", e);
        }
    }


}

