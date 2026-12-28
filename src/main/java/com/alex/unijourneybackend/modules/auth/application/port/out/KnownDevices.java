package com.alex.unijourneybackend.modules.auth.application.port.out;

/**
 * Devices from which an account has already signed in (OWASP "device cookies"). Such a device is
 * not affected by the failures of others: it has its own, short count. A device is
 * recognised, never authenticated: it still needs the password.
 */
public interface KnownDevices {

    /** False also when it cannot be told (no token, store not reachable). */
    boolean isKnown(String username, String deviceToken);

    /** Records a sign-in: the device is known from now on and its failures are forgotten. */
    void remember(String username, String deviceToken);

    /** Counts a wrong password from a known device; after a few in a row it is no longer known. */
    void recordFailure(String username, String deviceToken);
}
