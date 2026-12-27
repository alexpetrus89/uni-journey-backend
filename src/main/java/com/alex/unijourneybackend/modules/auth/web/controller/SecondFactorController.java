package com.alex.unijourneybackend.modules.auth.web.controller;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService;
import com.alex.unijourneybackend.modules.auth.infrastructure.security.session.AccountSessionService.SessionAccount;
import com.alex.unijourneybackend.modules.auth.web.dto.SecondFactorRequest;
import com.alex.unijourneybackend.modules.auth.web.dto.SecondFactorStatusResponse;
import com.alex.unijourneybackend.modules.auth.web.dto.TotpConfirmationRequest;
import com.alex.unijourneybackend.modules.mfa.application.api.RecoveryCodes;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorView;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.mfa.application.api.TotpSetup;
import com.alex.unijourneybackend.modules.mfa.application.command.confirmtotp.ConfirmTotpSetupCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.recoverycodes.ReplaceRecoveryCodesCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.remove.RemoveTotpCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.setuptotp.StartTotpSetupCommand;
import com.alex.unijourneybackend.modules.mfa.application.command.verify.VerifySecondFactorCommand;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;
import com.alex.unijourneybackend.modules.user.web.dto.response.LoginResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The second factor of the signed-in administrator. Here and not in the mfa module because proving
 * a factor changes the session. The URLs are open to any signed-in account: without the second
 * factor the session does not act as ADMIN yet. Whether the session has proved a factor is read
 * from the session, never from the request. Changing the factor asks for a recent proof (step-up):
 * a session left open is not enough to replace the phone.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "auth", description = "Authentication endpoints")
public class SecondFactorController {

    private final CommandBus commandBus;
    private final SecondFactors secondFactors;
    private final AccountSessionService sessions;

    public SecondFactorController(CommandBus commandBus, SecondFactors secondFactors, AccountSessionService sessions) {
        this.commandBus = commandBus;
        this.secondFactors = secondFactors;
        this.sessions = sessions;
    }

    @Operation(summary = "Prove the second factor: the session may then act as ADMIN")
    @PostMapping("/auth/second-factor")
    public ResponseEntity<LoginResponse> prove(
        @Valid @RequestBody SecondFactorRequest body, Authentication authentication, HttpServletRequest request
    ) {
        commandBus.dispatch(new VerifySecondFactorCommand(authentication.getName(), body.method(), body.code().strip()));
        SessionAccount account = sessions.secondFactorProved(authentication, body.method(), request);
        return ResponseEntity.ok(AuthController.toResponse(account, "Second factor accepted"));
    }

    @Operation(summary = "The second factor of the signed-in account")
    @GetMapping("/me/second-factor")
    public ResponseEntity<SecondFactorStatusResponse> status(Authentication authentication) {
        SecondFactorView view = secondFactors.describe(authentication.getName()).orElse(null);
        return ResponseEntity.ok(new SecondFactorStatusResponse(
            sessions.describe(authentication).secondFactor().name(),
            view == null ? null : view.totpEnabledAt(),
            view == null ? 0 : view.recoveryCodesLeft(),
            view == null ? List.of() : view.passkeys()));
    }

    @Operation(summary = "Start the enrollment of an authenticator app")
    @PostMapping("/me/second-factor/totp")
    public ResponseEntity<TotpSetup> startTotp(Authentication authentication) {
        return secret(commandBus.dispatch(new StartTotpSetupCommand(authentication.getName(), sessions.secondFactorProvedRecently(authentication))));
    }

    /** The code just confirmed is also a proof: the session acts as ADMIN without asking for another. */
    @Operation(summary = "Confirm the authenticator app with its first code; answers the recovery codes, once")
    @PostMapping("/me/second-factor/totp/confirmation")
    public ResponseEntity<RecoveryCodes> confirmTotp(
        @Valid @RequestBody TotpConfirmationRequest body, Authentication authentication, HttpServletRequest request
    ) {
        RecoveryCodes codes = commandBus.dispatch(new ConfirmTotpSetupCommand(
            authentication.getName(), body.code().strip(), sessions.secondFactorProvedRecently(authentication)));
        sessions.secondFactorProved(authentication, SecondFactorMethod.TOTP, request);
        return secret(codes);
    }

    @Operation(summary = "Replace the recovery codes; answers the new ones, once")
    @PostMapping("/me/second-factor/recovery-codes")
    public ResponseEntity<RecoveryCodes> replaceRecoveryCodes(Authentication authentication) {
        return secret(commandBus.dispatch(new ReplaceRecoveryCodesCommand(authentication.getName(), sessions.secondFactorProvedRecently(authentication))));
    }

    @Operation(summary = "Remove the authenticator app; refused if there is no passkey")
    @DeleteMapping("/me/second-factor/totp")
    public ResponseEntity<Void> removeTotp(Authentication authentication) {
        commandBus.dispatch(new RemoveTotpCommand(authentication.getName(), sessions.secondFactorProvedRecently(authentication)));
        return ResponseEntity.noContent().build();
    }

    private static <T> ResponseEntity<T> secret(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }


}
