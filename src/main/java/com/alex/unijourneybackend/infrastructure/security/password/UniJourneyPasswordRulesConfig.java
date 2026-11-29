package com.alex.unijourneybackend.infrastructure.security.password;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.modules.password.application.port.out.PasswordBlacklist;
import com.alex.unijourneybackend.modules.password.domain.config.PasswordProperties;
import com.alex.unijourneybackend.modules.password.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password.domain.rule.BlacklistPasswordRule;
import com.alex.unijourneybackend.modules.password.domain.rule.RegexPasswordRule;

@Configuration
public class UniJourneyPasswordRulesConfig {

    @Bean
    @SuppressWarnings("unused")
    PasswordRule uppercaseRule(PasswordProperties p) {
        return new RegexPasswordRule(p.getPattern().get("uppercase"), "Password must contain at least one uppercase letter", 10);
    }

    @Bean
    @SuppressWarnings("unused")
    PasswordRule lowercaseRule(PasswordProperties p) {
        return new RegexPasswordRule(p.getPattern().get("lowercase"), "Password must contain at least one lowercase letter", 11);
    }

    @Bean
    @SuppressWarnings("unused")
    PasswordRule digitRule(PasswordProperties p) {
        return new RegexPasswordRule(p.getPattern().get("digit"), "Password must contain at least one digit", 12);
    }

    @Bean
    @SuppressWarnings("unused")
    PasswordRule specialRule(PasswordProperties p) {
        return new RegexPasswordRule(p.getPattern().get("special"),
            "Password must contain at least one special character " + p.getSpecialDescription(), 13);
    }

    @Bean
    @SuppressWarnings("unused")
    PasswordRule blacklistRule(PasswordBlacklist blacklist) {
        return new BlacklistPasswordRule(blacklist);
    }


}

