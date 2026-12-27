# Second factor of the administrators

Whoever acts as administrator proves two things: something known (the password) and something held
(a passkey, or the phone with an authenticator app). Students and professors sign in as before.

## Rules

| Rule | Value |
|---|---|
| Passkey (first choice) | WebAuthn with user verification required (fingerprint, face or PIN), up to 10 per administrator; tied to the domain, so a fake site gets nothing |
| Other methods | TOTP (RFC 6238: SHA-1, 6 digits, 30 s, one step of clock drift accepted), or one of 10 recovery codes |
| A code works | once, TOTP and recovery codes alike |
| Wrong codes | 5 in a row: nothing accepted for 15 minutes; 100 in a row: TOTP off until a recovery code is used or the factor is reset |
| The proof lasts | 12 hours at most, and never longer than the session |
| Asked again (step-up) | proof older than 5 minutes: restart and stop of the server, creating, changing or removing an administrator, resetting his factor, changing one's own passkeys, app or codes; older than 30 minutes: Vault UI |
| Stored | TOTP secret encrypted (AES-256-GCM) with `MFA_ENCRYPTION_KEY`, in Vault only; recovery codes as salted SHA-256; of a passkey only the public key |
| Removing a factor | from *My account*, never the last one: only a reset leaves an administrator without |
| Every change | is in the audit log and is notified to the administrator by e-mail |

Resetting the password does not touch the second factor: a stolen mailbox alone does not open the
administrator area.

## First installation

1. Create the key (never replaces an existing one):

   ```powershell
   .\docker\vault\setup-mfa.ps1
   ```

2. Restart the backend. Without the key administrators get `SECOND_FACTOR_NOT_CONFIGURED` and cannot
   enter; everybody else is not affected.
3. Sign in as administrator: the application asks to create a passkey or to connect an authenticator app, then shows the
   recovery codes, once. Keep them away from this computer.

## Passkeys

- **On this computer**: Windows Hello must be set up (Settings → Accounts → Sign-in options). A passkey kept
  by Windows Hello stays on that computer: add a second one, or the authenticator app, before changing it.
- **Domain**: a passkey works only on the domain where it was created (`app.mfa.passkeys.relying-party-id`,
  `localhost` by default). In production set `PASSKEY_RELYING_PARTY_ID` to the site's host before the first
  passkey: changing it later makes all of them useless, and the administrators go back to the app or the
  recovery codes. The pages allowed to use them are `APP_FRONTEND_BASE_URL` and `APP_FRONTEND_ALLOWED_ORIGINS`.
- **Refused passkeys**: the backend logs `Passkey authentication refused` with the reason. `BadOriginException`:
  the page's address is not among the allowed ones. `MaliciousCounterValueException`: the key may have been
  copied; remove that passkey and look at the audit log.

## An administrator lost the phone or the computer with the passkey

1. **He has a recovery code**: "Use a recovery code" at sign-in, then in *My account* add the new passkey or
   app and remove the lost one.
2. **He has no codes**: the super admin checks who is asking (in person or by phone, never by the same
   e-mail), then *Administrators → Reset verification*. His sessions end and he enrolls again.
3. **He is the super admin**: only from the server's host:

   ```powershell
   .\docker\postgres\reset-second-factor.ps1 -Username admin@unijourney.test
   ```

   The administrator area closes at once, also in open sessions. Sign in and enroll immediately: until
   then the password alone is enough to enroll. The audit log records `RESET_SECOND_FACTOR` with
   `source: host`; this way sends no e-mail.

## The key is lost

`MFA_ENCRYPTION_KEY` is part of the Vault snapshots: restore it from there
([backup-and-restore.md](backup-and-restore.md)). If it is really gone the TOTP secrets are unreadable:
create a new key with `setup-mfa.ps1`, restart the backend and reset every administrator with the
script above.
A database restored from a backup needs the key of its time: the key is never rotated on its own.

## Codes always refused

Almost always the phone's clock: more than 30 seconds off and no code matches. Set it to automatic. If
the server's clock is wrong, every administrator is refused: check it with `Get-Date`, and in the
container with `docker exec unijourney-postgres date`.
