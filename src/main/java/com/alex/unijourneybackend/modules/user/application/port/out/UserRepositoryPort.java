package com.alex.unijourneybackend.modules.user.application.port.out;

import java.util.Optional;

import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
public interface UserRepositoryPort {

    /**
     * Retrieves a page of users.
     * @param query The pagination information.
     * @return A page of users.
     */
    @NonNull
    PageResult<User> findAll(PageQuery query);

    /**
     * Retrieves a page of users with a role.
     * @param role the users role
     * @param query The pagination information.
     * @return A page of users.
     */
    @NonNull
    PageResult<User> findAllByRole(@Nullable RoleType role, @NonNull PageQuery query);

    /**
     * find user by his id
     * @param id
     * @return
     */
    @NonNull
    Optional<User> findById(@NonNull UserId id);

    /**
     * find user by his username
     * @param username
     * @return
     */
    @NonNull
    Optional<User> findByUsername(@NonNull String username);

    /**
     * create new user
     * @param user
     * @return user
     */
    @NonNull
    User create(@NonNull User user);

    /**
     * update user
     * @param user
     */
    /** Persiste lo stato di un utente già esistente (o nuovo). Gli eventi restano sull'istanza passata. */
    void save(@NonNull User user);

    /**
     * Check if a user with the given username exists
     * @param username
     * @return
     */
    boolean existsByUsername(@NonNull String username);

    /**
     * Check if a user with the given tax code exists
     * @param taxCode
     * @return
     */
    boolean existsByTaxCode(@NonNull TaxCode taxCode);


}
