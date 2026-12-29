package com.alex.unijourneybackend.modules.password_policy.infrastructure.config;

import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordBlacklist;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.BlacklistPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordPolicy;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.LengthPasswordRule;
import com.alex.unijourneybackend.modules.password_policy.domain.rule.ContextWordsPasswordRule;

@Configuration
@EnableConfigurationProperties(PasswordProperties.class)
public class UniJourneyPasswordRulesConfig {

    /** The domain stays free of Spring annotations: rules and engine are wired here. */
    @Bean
    PasswordRuleEngine passwordRuleEngine(List<PasswordRule> rules) {
        return new PasswordRuleEngine(rules);
    }

    @Bean
    PasswordPolicy passwordPolicy(PasswordProperties p) {
        return new PasswordPolicy(p.minLength(), p.maxLength());
    }

    @Bean
    PasswordRule lengthRule(PasswordPolicy policy) {
        return new LengthPasswordRule(policy.minLength(), policy.maxLength());
    }

    @Bean
    PasswordRule blacklistRule(PasswordBlacklist blacklist) {
        return new BlacklistPasswordRule(blacklist);
    }

    @Bean
    PasswordRule contextWordsRule(PasswordProperties p) {
        return new ContextWordsPasswordRule(p.contextWords());
    }


}

