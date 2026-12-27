package com.alex.unijourneybackend.modules.auth.web.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService.SessionAccount;
import com.alex.unijourneybackend.modules.auth.web.dto.PasskeyProofRequest;
import com.alex.unijourneybackend.modules.auth.web.dto.PasskeyRegistrationRequest;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge.Purpose;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyOptions;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.application.command.registerpasskey.RegisterPasskeyCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.remove.RemovePasskeyCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.verifypasskey.VerifyPasskeyCommand;
import com.alex.unijourneybackend.modules.mfa.application.query.passkeyoptions.PasskeyOptionsQuery;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;
import com.alex.unijourneybackend.modules.user.web.dto.response.LoginResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Passkeys as second factor, next to {@link SecondFactorController} and with its rules. A ceremony
 * takes two requests: the options, whose challenge stays in the session, and the authenticator's
 * answer, which uses the challenge up whatever the outcome.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "auth", description = "Authentication endpoints")
public class PasskeyController {

    private static final String CHALLENGE = "unijourney.passkey-challenge";

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final AccountSessionService sessions;

    public PasskeyController(CommandBus commandBus, QueryBus queryBus, AccountSessionService sessions) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.sessions = sessions;
    }

    @Operation(summary = "Options for navigator.credentials.create()")
    @PostMapping("/me/second-factor/passkeys/options")
    public ResponseEntity<String> registrationOptions(Authentication authentication, HttpServletRequest request) {
        return options(Purpose.REGISTRATION, authentication, request);
    }

    /** The authenticator has just verified the holder: the session acts as ADMIN without asking again. */
    @Operation(summary = "Register a passkey; answers the recovery codes if it is the first factor")
    @PostMapping("/me/second-factor/passkeys")
    public ResponseEntity<RecoveryCodes> register(
        @Valid @RequestBody PasskeyRegistrationRequest body, Authentication authentication, HttpServletRequest request
    ) {
        RecoveryCodes codes = commandBus.dispatch(new RegisterPasskeyCommand(authentication.getName(), body.label().strip(),
            takeChallenge(request), body.credential().toString(), sessions.secondFactorProvedRecently(authentication)));
        sessions.secondFactorProved(authentication, SecondFactorMethod.PASSKEY, request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(codes);
    }

    @Operation(summary = "Remove a passkey; refused if it is the only second factor")
    @DeleteMapping("/me/second-factor/passkeys/{id}")
    public ResponseEntity<Void> remove(@PathVariable String id, Authentication authentication) {
        commandBus.dispatch(new RemovePasskeyCommand(authentication.getName(), id, sessions.secondFactorProvedRecently(authentication)));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Options for navigator.credentials.get()")
    @PostMapping("/auth/second-factor/passkey/options")
    public ResponseEntity<String> verificationOptions(Authentication authentication, HttpServletRequest request) {
        return options(Purpose.VERIFICATION, authentication, request);
    }

    @Operation(summary = "Prove the second factor with a passkey: the session may then act as ADMIN")
    @PostMapping("/auth/second-factor/passkey")
    public ResponseEntity<LoginResponse> prove(
        @Valid @RequestBody PasskeyProofRequest body, Authentication authentication, HttpServletRequest request
    ) {
        commandBus.dispatch(new VerifyPasskeyCommand(authentication.getName(), takeChallenge(request), body.credential().toString()));
        SessionAccount account = sessions.secondFactorProved(authentication, SecondFactorMethod.PASSKEY, request);
        return ResponseEntity.ok(AuthController.toResponse(account, "Second factor accepted"));
    }

    private ResponseEntity<String> options(Purpose purpose, Authentication authentication, HttpServletRequest request) {
        PasskeyOptions options = queryBus.dispatch(new PasskeyOptionsQuery(
            authentication.getName(), purpose, sessions.secondFactorProvedRecently(authentication)));
        request.getSession().setAttribute(CHALLENGE, options.challenge());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON).body(options.json());
    }

    /** Null if no options were asked for, or if they were already answered. */
    private static PasskeyChallenge takeChallenge(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object challenge = session.getAttribute(CHALLENGE);
        session.removeAttribute(CHALLENGE);
        return challenge instanceof PasskeyChallenge value ? value : null;
    }
}
