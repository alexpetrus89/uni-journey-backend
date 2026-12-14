package com.alex.unijourneybackend.modules.user.domain.port;


public interface PasswordEncoderPort {

    /**
     * Encodes the raw password
     * @param rawPassword
     * @return
     */
    String encode(String rawPassword);

    /**
     * Checks if the raw password matches the encoded password
     * @param rawPassword
     * @param encodedPassword
     * @return
     */
    boolean matches(String rawPassword, String encodedPassword);


}
