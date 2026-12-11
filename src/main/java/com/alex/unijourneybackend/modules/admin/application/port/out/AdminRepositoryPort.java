package com.alex.unijourneybackend.modules.admin.application.port.out;

import java.util.Optional;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;



public interface AdminRepositoryPort {

    /**
     * Retrieves a page of admins.
     * @param query The pagination information.
     * @return A page of admins.
     */
    PageResult<Admin> findAll(PageQuery query);

    /**
     * Retrieves an admin by their ID.
     * @param id The admin ID.
     * @return The admin.
     */
    Optional<Admin> findById(UserId id);

    /**
     * Creates a new admin.
     * @param admin The admin to create.
     * @return The created admin.
     */
    Admin create(Admin admin);

    /** Saves the permissions of an existing admin profile. */
    Admin updatePermissions(Admin admin);

    /** The account id of the super admin, if there is one. */
    Optional<UserId> findSuperAdminId();

    /**
     * Removes an admin profile (soft delete).
     * @param admin The profile to remove.
     */
    void delete(Admin admin);

    /**
     * Checks if an admin with the given admin code exists.
     * @param code The admin code to check.
     * @return true if an admin with the given admin code exists, false otherwise.
    */
    boolean existsByAdminCode(AdminCode code);

    /**
     * Revives the removed admin profile of an account, if there is one (soft-deleted row).
     * @return true if a removed profile was restored: {@link #findById} returns it from now on
     */
    boolean restoreRemoved(UserId id);


}
