package com.alex.unijourneybackend.modules.professor.application.api;

/** Professor invitations, as seen by the modules that receive a code from a visitor. */
public interface ProfessorInvitations {

    /**
     * Checks that the code can be used now by this e-mail, without consuming it: whoever creates the
     * profile later checks again, under a lock, because the invitation may expire or be used meanwhile.
     *
     * @throws com.alex.unijourneybackend.common.domain.exception.InvalidInvitationException unknown,
     *     expired or used code, or a code issued for another e-mail (one message for every reason)
     */
    void requireRedeemable(String code, String email);
}
