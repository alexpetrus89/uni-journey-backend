package com.alex.unijourneybackend.infrastructure.config.mapping;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;


@Validated
@ConfigurationProperties(prefix = "unijourney.security.paths")
public record PathsByRoleMappings(
    @NotEmpty List<String> publicUrls,
    /** Any logged-in account, also with no active role (e.g. choosing the role, adding a profile). */
    @NotEmpty List<String> authenticatedUrls,
    @NotEmpty List<String> adminUrls,
    @NotEmpty List<String> studentUrls,
    @NotEmpty List<String> professorUrls
) {
    public String[] publicUrlsArray() { return publicUrls.toArray(String[]::new); }
    public String[] authenticatedUrlsArray() { return authenticatedUrls.toArray(String[]::new); }
    public String[] adminUrlsArray() { return adminUrls.toArray(String[]::new); }
    public String[] studentUrlsArray() { return studentUrls.toArray(String[]::new); }
    public String[] professorUrlsArray() { return professorUrls.toArray(String[]::new); }
}
