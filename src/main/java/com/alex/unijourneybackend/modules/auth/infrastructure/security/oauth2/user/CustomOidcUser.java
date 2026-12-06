package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;




/**
* CustomOidcUser
* Stores the UserDetails from the database (the actual user).
* Delegates to the provider (OidcUser or OAuth2User) for attributes
* and authorities. It also retains the authorities from the provider.
* Allows access to both the provider's data and the local
* user's data.
*/
public class CustomOidcUser
    implements OidcUser, FederatedUser, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;


    // instance variables
    private final UserDetails userDetails;
    // DefaultOidcUser at runtime, which is Serializable; the declared interface is not
    @SuppressWarnings("serial")
    private final OidcUser oidcUser; // provider data

    // constructor
    public CustomOidcUser(UserDetails userDetails, OidcIdToken idToken, OidcUserInfo userInfo) {
        this.userDetails = userDetails;
        this.oidcUser = new DefaultOidcUser(userDetails.getAuthorities(), idToken, userInfo, "email");
    }

    // getters
    @Override
    public UserDetails getUserDetails() {
        return userDetails;
    }

    public List<GrantedAuthority> getProviderAuthorities() {
        return List.copyOf(oidcUser.getAuthorities());
    }

    @SuppressWarnings("null")
    public String getRole() {
        return userDetails
            .getAuthorities()
            .stream()
            .map(granted -> Objects.requireNonNull(granted).getAuthority())
            .filter(r -> r.startsWith("ROLE_"))
            .findFirst()
            .orElse("ROLE_GUEST");
    }


    // --- OidcUser delegate ---
    @Override
    public Map<String, Object> getAttributes() {
        return oidcUser.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return oidcUser.getAuthorities();
    }

    @Override
    public Map<String, Object> getClaims() {
        return oidcUser.getClaims();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return oidcUser.getUserInfo();
    }

    @Override
    public OidcIdToken getIdToken() {
        return oidcUser.getIdToken();
    }

    @Override
    public String getName() {
        return userDetails.getUsername();
    }


}

