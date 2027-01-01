package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;





/**
| Caso                                              | Azione consigliata                               |
| ------------------------------------------------- | ------------------------------------------------ |
| Form di ricerca                                   | Ritorna `Optional` o `null`, mostra un messaggio |
| Operazione su entità esistente (modifica/elimina) | Lancia un'eccezione se non trovata               |
| API REST                                          | Usa `404 Not Found` se l’oggetto non esiste      |
| Interfaccia utente (MVC)                          | Mostra pagina “nessun risultato”                 |
*/

public interface UserJpaRepository
    extends JpaRepository<UserJpaEntity, UserIdEmbeddable> {


    /**
     * Find user by username
     * @param username
     * @return an optional user
     */
    Optional<UserJpaEntity> findByUsername(String username);

    /** Active accounts whose username equals {@code username} ignoring case (older mixed-case usernames). */
    List<UserJpaEntity> findAllByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);


    /**
     * Find user by tax code
     * @param value
     * @return an optional user
     */
    Optional<UserJpaEntity> findByPersonalId_TaxCode(String value);


    /**
     * Find user by dob
     * @param dob
     * @return List<User>
     */
    List<UserJpaEntity> findByDob(LocalDate dob);


    /**
     * Find user by role
     * @param role
     * @param pageable
     * @return Page<User>
     */
    @Query("select u.id.id from UserJpaEntity u join u.credentials c where c.accountState.lockedUntil > :now order by c.lastFailedLogin desc nulls last")
    List<UUID> findLockedIds(@Param("now") Instant now);

    @Query("select u from UserJpaEntity u join u.roles r where r = :role")
    Page<UserJpaEntity> findByRole(@Param("role") RoleType role, Pageable pageable);



    /**
     * Find user by id
     * @param id
     * @return User
     */
    @EntityGraph(attributePaths = {"credentials", "credentials.passwordHistory"})
    Optional<UserJpaEntity> findWithPasswordHistoryById(UserIdEmbeddable id);

    /**
     * Check if a user with the given username exists
     * @param username the username to check
     * @return true if the user exists, false otherwise
     */
    boolean existsByUsername(String username);


    /**
     * Check if a user with the given tax code exists
     * @param taxCode the tax code to check
     * @return true if the user exists, false otherwise
     */
    boolean existsByPersonalId_TaxCode(String taxCode);


    /**
     * Check if a user with the given username exists
     * @param username the username to check
     * @param id the id to exclude
     * @return true if the user exists, false otherwise
     */
    boolean existsByUsernameAndIdNot(String username, UserIdEmbeddable id);


    /**
     * Check if a user with the given tax code exists
     * @param value the tax code to check
     * @param id the id to exclude
     * @return true if the user exists, false otherwise
     */
    boolean existsByPersonalId_TaxCodeAndIdNot(String value, UserIdEmbeddable id);


}
