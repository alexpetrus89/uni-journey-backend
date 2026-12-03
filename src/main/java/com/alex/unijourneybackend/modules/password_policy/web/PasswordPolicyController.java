package com.alex.unijourneybackend.modules.password_policy.web;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordPolicy;

/** Public: the registration and reset pages show the rules before the user signs in. */
@RestController
@RequestMapping("/api/v1/password")
public class PasswordPolicyController {

    private final PasswordPolicy policy;

    public PasswordPolicyController(PasswordPolicy policy) {
        this.policy = policy;
    }

    @GetMapping("/policy")
    public ResponseEntity<PasswordPolicyResponse> policy() {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
            .body(new PasswordPolicyResponse(policy.minLength(), policy.maxLength(), policy.specialCharacters()));
    }

    public record PasswordPolicyResponse(int minLength, int maxLength, String specialCharacters) {}
}
