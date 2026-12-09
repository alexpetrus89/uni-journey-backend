package com.alex.unijourneybackend.common.application.port.out;

/**
 * Ends the sign-in sessions of an account. Called when what a session was granted no longer holds:
 * a profile (role) removed, the account closed, the password changed by an administrator or by a
 * reset link. The holder signs in again with what is left.
 * <p>
 * Inside a transaction the sessions end only after it commits, so a rolled back change signs
 * nobody out.
 */
public interface AccountSessionsPort {

    void endAllSessions(String username);
}
