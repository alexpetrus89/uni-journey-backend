package com.alex.unijourneybackend.auth.infrastructure.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import com.alex.unijourneybackend.auth.application.policy.LoginPolicy;

@Configuration
@EnableConfigurationProperties({ LoginPolicy.class, TrustedProxyProperties.class })
public class SecurityPropertiesConfig { }
