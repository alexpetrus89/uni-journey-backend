package com.alex.unijourneybackend.modules.user.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.modules.user.application.port.in.UserAvailabilityService;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;

@Service
public class UserAvailabilityServiceImpl implements UserAvailabilityService {

    private final UserRepositoryPort port;

    public UserAvailabilityServiceImpl(UserRepositoryPort port) {
        this.port = port;
    }

    @Override
    public boolean isUsernameTaken(String username) {
        Objects.requireNonNull(username, "Username cannot be null");
        return port.existsByUsername(username);
    }

    @Override
    public boolean isTaxCodeTaken(String taxCode) {
        Objects.requireNonNull(taxCode, "Tax code cannot be null");
        return PersonalId.tryParse(taxCode).filter(port::existsByPersonalId).isPresent();
    }


}