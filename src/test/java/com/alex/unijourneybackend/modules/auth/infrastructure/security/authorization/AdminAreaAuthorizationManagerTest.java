package com.alex.unijourneybackend.modules.auth.infrastructure.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.authentication.TestingAuthenticationToken;

import com.alex.unijourneybackend.modules.admin.application.api.AdminAccessView;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;

class AdminAreaAuthorizationManagerTest {

    private static final String SUPER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String OTHER_ID = "22222222-2222-2222-2222-222222222222";

    private static AdminAccessView admin(AdminPermission... permissions) {
        return new AdminAccessView(OTHER_ID, false,
            permissions.length == 0 ? Set.of() : EnumSet.of(permissions[0], permissions), SUPER_ID);
    }

    private static boolean granted(AdminAccessView admin, String method, String path) {
        return AdminAreaAuthorizationManager.allows(admin, method, path);
    }

    @ParameterizedTest(name = "{0} {1} needs {2}")
    @CsvSource({
        "GET,    /api/v1/students,                                    STUDENTS",
        "GET,    /api/v1/students/" + OTHER_ID + ",                    STUDENTS",
        "POST,   /api/v1/students/" + OTHER_ID + "/graduation,         STUDENTS",
        "DELETE, /api/v1/students/" + OTHER_ID + ",                    STUDENTS",
        "POST,   /api/v1/students,                                    ACCOUNT_CREATION",
        "GET,    /api/v1/professors,                                  PROFESSORS",
        "DELETE, /api/v1/professors/" + OTHER_ID + ",                  PROFESSORS",
        "POST,   /api/v1/professors,                                  ACCOUNT_CREATION",
        "POST,   /api/v1/professors/invitations,                      ACCOUNT_CREATION",
        "GET,    /api/v1/accounts/locked,                             ACCOUNTS",
        "PUT,    /api/v1/accounts/" + OTHER_ID + "/password,           ACCOUNTS",
        "POST,   /api/v1/accounts/" + OTHER_ID + "/profiles/STUDENT,   ACCOUNTS",
        "GET,    /api/v1/auth/blocked-ips,                            BLOCKED_IPS",
        "POST,   /api/v1/auth/blocked-ips/10.0.0.7/unblock,           BLOCKED_IPS",
        "GET,    /api/v1/audit-events,                                AUDIT_LOG",
        "GET,    /api/v1/system/observability/authorize,              MONITORING",
        "GET,    /api/v1/system/websocket,                            MESSAGE_BROKER",
        "POST,   /api/v1/system/restart,                              SERVER",
        "POST,   /api/v1/system/shutdown,                             SERVER",
    })
    void eachPanelNeedsItsPermissionOnly(String method, String path, AdminPermission needed) {
        assertThat(granted(admin(needed), method, path)).isTrue();
        assertThat(granted(admin(), method, path)).isFalse();
        EnumSet<AdminPermission> others = EnumSet.complementOf(EnumSet.of(needed));
        assertThat(granted(new AdminAccessView(OTHER_ID, false, others, SUPER_ID), method, path)).isFalse();
    }

    @ParameterizedTest(name = "{0} {1} is the super admin''s")
    @CsvSource({
        "GET,    /api/v1/admins",
        "POST,   /api/v1/admins",
        "GET,    /api/v1/admins/" + OTHER_ID,
        "PUT,    /api/v1/admins/" + OTHER_ID + "/permissions",
        "DELETE, /api/v1/admins/" + OTHER_ID,
        "GET,    /api/v1/system/vault/authorize",
        "POST,   /api/v1/accounts/" + OTHER_ID + "/profiles/ADMIN",
        "DELETE, /api/v1/accounts/" + OTHER_ID + "/profiles/admin",
        // nobody but him touches his account
        "GET,    /api/v1/accounts/" + SUPER_ID,
        "PUT,    /api/v1/accounts/" + SUPER_ID + "/password",
        "POST,   /api/v1/accounts/" + SUPER_ID + "/unlock",
        "DELETE, /api/v1/students/" + SUPER_ID,
    })
    void superAdminOnly(String method, String path) {
        AdminAccessView everything = new AdminAccessView(OTHER_ID, false, EnumSet.allOf(AdminPermission.class), SUPER_ID);
        assertThat(granted(everything, method, path)).isFalse();
        assertThat(granted(new AdminAccessView(SUPER_ID, true, Set.of(), SUPER_ID), method, path)).isTrue();
    }

    @Test
    void anUnknownUrlOfTheAreaIsDenied() {
        AdminAccessView everything = new AdminAccessView(OTHER_ID, false, EnumSet.allOf(AdminPermission.class), SUPER_ID);
        assertThat(granted(everything, "GET", "/api/v1/system/something-new")).isFalse();
        assertThat(granted(everything, "DELETE", "/api/v1/system/websocket")).isFalse();
    }

    @Test
    void theSessionMustActAsAdminAndHaveAnAdminProfile() {
        AdminAreaAuthorizationManager manager = new AdminAreaAuthorizationManager(username ->
            "admin@unijourney.test".equals(username)
                ? Optional.of(admin(AdminPermission.STUDENTS))
                : Optional.empty(), mock(SecondFactors.class), Clock.systemUTC());

        assertThat(manager.isGranted(token("admin@unijourney.test", "ROLE_ADMIN"), "GET", "/api/v1/students")).isTrue();
        assertThat(manager.isGranted(token("admin@unijourney.test", "ROLE_STUDENT"), "GET", "/api/v1/students")).isFalse();
        assertThat(manager.isGranted(token("someone@unijourney.test", "ROLE_ADMIN"), "GET", "/api/v1/students")).isFalse();
        assertThat(manager.isGranted(null, "GET", "/api/v1/students")).isFalse();
    }

    private static TestingAuthenticationToken token(String username, String... authorities) {
        TestingAuthenticationToken token = new TestingAuthenticationToken(username, "n/a", List.of(authorities).toArray(String[]::new));
        token.setAuthenticated(true);
        return token;
    }
}
