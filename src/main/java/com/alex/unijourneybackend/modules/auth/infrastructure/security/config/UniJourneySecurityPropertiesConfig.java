package com.alex.unijourneybackend.modules.auth.infrastructure.security.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.modules.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.modules.auth.application.policy.SessionPolicy;
import com.alex.unijourneybackend.modules.auth.web.support.TrustedProxyProperties;

@Configuration
@EnableConfigurationProperties({ LoginPolicy.class, SessionPolicy.class, TrustedProxyProperties.class })
public class UniJourneySecurityPropertiesConfig {}
