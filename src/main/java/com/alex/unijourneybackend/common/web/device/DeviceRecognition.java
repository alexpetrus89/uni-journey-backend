package com.alex.unijourneybackend.common.web.device;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Remembers the devices of an account. Whoever has just proved to be the holder (a sign-in, a
 * password chosen from an e-mail link) can from then on type the password from the same device
 * whatever others do with that account's sign-in. Implemented by the auth module.
 */
public interface DeviceRecognition {

    void remember(String username, HttpServletRequest request, HttpServletResponse response);
}
