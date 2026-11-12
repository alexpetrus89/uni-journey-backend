package com.alex.unijourneybackend.auth.infrastructure.security.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.auth.web.support.TrustedProxyProperties;

@Configuration
@EnableConfigurationProperties({ LoginPolicy.class, TrustedProxyProperties.class })
public class UniJourneySecurityPropertiesConfig {}
