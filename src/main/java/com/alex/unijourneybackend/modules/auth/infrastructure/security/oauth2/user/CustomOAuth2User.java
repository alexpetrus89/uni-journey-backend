package com.alex.unijourneybackend.modules.auth.infrastructure.security.oauth2.user;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;



/**
* CustomOAuth2User
* Stores the UserDetails from the database (the actual user).
* Delegates to the provider (OAuth2User) for attributes
* and authorities. Also stores the authorities from the provider.
* Allows access to both the provider's data and the
* local user's data.
*/
public class CustomOAuth2User
    implements OAuth2User, FederatedUser, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;


    // instance variables
    private final UserDetails userDetails; // utente reale dal DB (SecurityUserAdapter, Serializable)
    // declared as the Serializable implementation: the session lives in Redis (Spring Session)
    private final DefaultOAuth2User oauth2User; // dati del provider

    // constructor
    public CustomOAuth2User(UserDetails userDetails, OAuth2User oauth2User) {
        this.userDetails = userDetails;
        this.oauth2User = toSerializable(oauth2User);
    }

    /**
     * DefaultOAuth2UserService already returns a DefaultOAuth2User; any other
     * implementation is copied into one, keyed by the attribute holding its name.
     */
    @SuppressWarnings("null")
    private static DefaultOAuth2User toSerializable(OAuth2User user) {
        if (user instanceof DefaultOAuth2User defaultUser)
            return defaultUser;

        String nameAttributeKey = user
            .getAttributes()
            .entrySet()
            .stream()
            .filter(e -> e.getValue() != null && e.getValue().toString().equals(user.getName()))
            .map(Map.Entry::getKey)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("No provider attribute holds the user name"));

        return new DefaultOAuth2User(user.getAuthorities(), user.getAttributes(), nameAttributeKey);
    }

    // getters
    @Override
    public UserDetails getUserDetails() {
        return userDetails;
    }

    public List<GrantedAuthority> getProviderAuthorities() {
        return List.copyOf(oauth2User.getAuthorities());
    }

    public String getRole() {
        return userDetails
            .getAuthorities()
            .stream()
            .map(granted -> Objects.requireNonNull(granted).getAuthority())
            .filter(r -> r.startsWith("ROLE_"))
            .findFirst()
            .orElse("ROLE_GUEST");
    }


    // --- OAuth2User delegate ---
    @Override
    public Map<String, Object> getAttributes() {
        return oauth2User.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return userDetails.getAuthorities();
    }

    @Override
    public String getName() {
        return userDetails.getUsername(); // actual email from the DB
    }


}

