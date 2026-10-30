package com.alex.unijourneybackend.modules.password.application.port.out;

public interface PasswordBlacklist {

    /**
     * Check if the password is in the blacklist
     * @param password
     * @return true if the password is in the blacklist, false otherwise
     */
    boolean contains(String password);

}
