package com.alex.unijourneybackend.modules.mfa.application.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.application.port.out.EmailMessage;
import com.alex.unijourneybackend.common.application.port.out.EmailSenderPort;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Tells the holder about every change of the second factor: how an abuse comes to light. */
@Service
public class SecondFactorNotice {

    /** E-mail template (templates/mail/{html,text}/second-factor-changed); wording in mail/messages.properties. */
    static final String TEMPLATE = "second-factor-changed";

    /** The key of the sentence in mail/messages.properties. */
    public enum Change {
        ENABLED("enabled"), CODES_REPLACED("codes-replaced"), RECOVERY_CODE_USED("recovery-code-used"), RESET("reset"),
        PASSKEY_ADDED("passkey-added"), PASSKEY_REMOVED("passkey-removed"), APP_REMOVED("app-removed");

        private final String key;

        Change(String key) { this.key = key; }
    }

    private final AccountDirectory accounts;
    private final EmailSenderPort emails;

    public SecondFactorNotice(AccountDirectory accounts, EmailSenderPort emails) {
        this.accounts = accounts;
        this.emails = emails;
    }

    public void send(String username, Change change) { accounts.findByUsername(username).ifPresent(a -> send(a, change)); }

    public void send(UserId accountId, Change change) { accounts.findById(accountId).ifPresent(a -> send(a, change)); }

    private void send(AccountSummary account, Change change) {
        emails.send(EmailMessage.of(account.username(), TEMPLATE, Map.of("firstName", account.firstName(), "change", change.key)));
    }
}
