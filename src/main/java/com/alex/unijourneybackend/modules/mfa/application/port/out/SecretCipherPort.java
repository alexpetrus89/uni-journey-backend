package com.alex.unijourneybackend.modules.mfa.application.port.out;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Encrypts the TOTP secrets at rest. A secret encrypted for one account cannot be decrypted for another. */
public interface SecretCipherPort {

    String encrypt(UserId accountId, byte[] secret);

    byte[] decrypt(UserId accountId, String encrypted);
}
