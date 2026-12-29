package com.alex.unijourneybackend.modules.auth.infrastructure.security.device;

import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import com.alex.unijourneybackend.common.application.token.OneTimeTokens;
import com.alex.unijourneybackend.common.web.device.DeviceRecognition;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.auth.infrastructure.ratelimit.RedisKnownDevices;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The cookie by which a device is recognised at the next sign-in ({@link KnownDevices}): a random
 * token, with no data of the account, read by the sign-in endpoints only.
 */
@Component
public class DeviceCookie implements DeviceRecognition {

    public static final String NAME = "__Host-UJ-DEVICE";

    /** The whole site: the {@code __Host-} prefix, which keeps other hosts from planting one, asks for it. */
    static final String PATH = "/";

    /** The shape of {@link OneTimeTokens#newToken()}. */
    private static final Pattern TOKEN = Pattern.compile("[\\w-]{43}");

    private final KnownDevices devices;

    public DeviceCookie(KnownDevices devices) {
        this.devices = devices;
    }

    /** The token of this device, null without a well-formed one. */
    public String read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, NAME);
        return cookie != null && cookie.getValue() != null && TOKEN.matcher(cookie.getValue()).matches()
            ? cookie.getValue()
            : null;
    }

    /**
     * The device keeps its token, with a new expiry: it may be known for other accounts too.
     */
    @Override
    public void remember(String username, HttpServletRequest request, HttpServletResponse response) {
        String current = read(request);
        String token = current != null ? current : OneTimeTokens.newToken();
        devices.remember(username, token);
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(NAME, token)
            .path(PATH)
            .maxAge(RedisKnownDevices.MEMORY)
            .httpOnly(true)
            .secure(true)
            .sameSite("Lax")
            .build()
            .toString());
    }
}
