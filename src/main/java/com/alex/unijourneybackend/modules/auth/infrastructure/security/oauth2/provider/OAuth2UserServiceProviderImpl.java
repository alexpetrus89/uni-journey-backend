package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.provider;

import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.service.FederatedUserService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user.FederatedUser;


@Service
public class OAuth2UserServiceProviderImpl implements OAuth2UserServiceProvider {

    // instance variables
    private final FederatedUserService federatedUserService;
    private final OAuth2UserService<OAuth2UserRequest, OAuth2User> githubDelegate = new DefaultOAuth2UserService();


    // constructor
    public OAuth2UserServiceProviderImpl(FederatedUserService federatedUserService) {
        this.federatedUserService = federatedUserService;
    }



    @Override
    public OidcUserService googleOidcUserService(UserDetailsService uds)
        throws OAuth2AuthenticationException {
        return new OidcUserService() {
            @Override
            public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
                OidcUser oidcUser = super.loadUser(userRequest);
                OidcUser mapped = (OidcUser) federatedUserService.mapOidcUser(oidcUser, uds);
                ensureAccountUsable(mapped);
                return mapped;
            }
        };
    }



    @Override
    public OAuth2UserService<OAuth2UserRequest, OAuth2User> gitHubOAuth2UserService(UserDetailsService uds)
        throws OAuth2AuthenticationException {
        return userRequest -> {
            OAuth2User oauth2User = githubDelegate.loadUser(userRequest);
            OAuth2User mapped = (OAuth2User) federatedUserService.mapGitHubUser(oauth2User, userRequest, uds);
            ensureAccountUsable(mapped);
            return mapped;
        };
    }


    private static void ensureAccountUsable(Object principal) {
        if (principal instanceof FederatedUser federated) {
            try {
                new AccountStatusUserDetailsChecker().check(federated.getUserDetails());
            } catch (AccountStatusException ex) {
                throw new OAuth2AuthenticationException(new OAuth2Error("account_unusable"), ex);
            }
        }
    }


}

