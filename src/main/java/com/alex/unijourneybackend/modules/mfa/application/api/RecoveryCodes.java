package com.alex.unijourneybackend.modules.mfa.application.api;

import java.util.List;

/** The recovery codes in clear: this answer is the only place they ever appear. */
public record RecoveryCodes(List<String> recoveryCodes) {

    public RecoveryCodes { recoveryCodes = List.copyOf(recoveryCodes); }

    @Override
    public String toString() { return "RecoveryCodes[******]"; }
}
