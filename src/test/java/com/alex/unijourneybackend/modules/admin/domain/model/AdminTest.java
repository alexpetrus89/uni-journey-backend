package com.alex.unijourneybackend.modules.admin.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.SuperAdminProtectedException;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class AdminTest {

    private static final UserId ID = new UserId(UUID.randomUUID());
    private static final AdminCode CODE = new AdminCode("ADM12345678");

    @Test
    void anAdminHasTheGrantedPanelsOnly() {
        Admin admin = new Admin(ID, CODE, Set.of(AdminPermission.STUDENTS));

        assertThat(admin.isSuperAdmin()).isFalse();
        assertThat(admin.can(AdminPermission.STUDENTS)).isTrue();
        assertThat(admin.can(AdminPermission.SERVER)).isFalse();
        assertThat(admin.getPermissions()).containsExactly(AdminPermission.STUDENTS);
    }

    @Test
    void permissionsAreReplaced() {
        Admin admin = new Admin(ID, CODE, Set.of(AdminPermission.STUDENTS));

        admin.changePermissions(Set.of(AdminPermission.AUDIT_LOG, AdminPermission.SERVER));
        assertThat(admin.getPermissions()).containsExactlyInAnyOrder(AdminPermission.AUDIT_LOG, AdminPermission.SERVER);

        admin.changePermissions(Set.of());
        assertThat(admin.getPermissions()).isEmpty();
        admin.assertRemovable();
    }

    @Test
    void theSuperAdminHasEverythingAndCannotBeChangedOrRemoved() {
        Admin superAdmin = Admin.restore(ID, CODE, true, Set.of());

        assertThat(superAdmin.getPermissions()).isEqualTo(EnumSet.allOf(AdminPermission.class));
        assertThat(superAdmin.can(AdminPermission.SERVER)).isTrue();
        assertThatThrownBy(() -> superAdmin.changePermissions(Set.of())).isInstanceOf(SuperAdminProtectedException.class);
        assertThatThrownBy(superAdmin::assertRemovable).isInstanceOf(SuperAdminProtectedException.class);
    }

    @Test
    void theReturnedPermissionsAreACopy() {
        Admin admin = new Admin(ID, CODE, Set.of(AdminPermission.STUDENTS));
        admin.getPermissions().clear();
        assertThat(admin.can(AdminPermission.STUDENTS)).isTrue();
    }
}
