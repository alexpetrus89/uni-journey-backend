package com.alex.unijourneybackend.modules.password_policy.infrastructure.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordBlacklist;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.BlacklistPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.LengthPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.RegexPasswordRule;

@Configuration
public class UniJourneyPasswordRulesConfig {

    /** The domain stays free of Spring annotations: rules and engine are wired here. */
    @Bean
    @SuppressWarnings("unused")
    PasswordRuleEngine passwordRuleEngine(List<PasswordRule> rules) {
        return new PasswordRuleEngine(rules);
    }

    @Bean
    @SuppressWarnings("unused")
    PasswordRule lengthRule(PasswordProperties p) {
        return new LengthPasswordRule(p.getMinLength());
    }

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

