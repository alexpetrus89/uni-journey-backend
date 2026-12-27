package com.alex.unijourneybackend.modules.mfa.application.port.out;

import java.util.Optional;

import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactor;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public interface SecondFactorRepositoryPort {

    Optional<SecondFactor> find(UserId accountId);

    /**
     * Same, holding the row until the end of the transaction: two attempts at the same time are
     * checked one after the other, so a code cannot pass twice nor a failure be lost.
     */
    Optional<SecondFactor> findForUpdate(UserId accountId);

    boolean isEnrolled(UserId accountId);

    void save(SecondFactor factor);

    /** @return false if there was nothing to delete */
    boolean delete(UserId accountId);
}
