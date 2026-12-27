# Second factor of the administrators

Whoever acts as administrator proves two things: something known (the password) and something held
(the phone with an authenticator app). Students and professors sign in as before.

## Rules

| Rule | Value |
|---|---|
| Method | TOTP (RFC 6238: SHA-1, 6 digits, 30 s, one step of clock drift accepted), or one of 10 recovery codes |
| A code works | once, TOTP and recovery codes alike |
| Wrong codes | 5 in a row: nothing accepted for 15 minutes; 100 in a row: TOTP off until a recovery code is used or the factor is reset |
| The proof lasts | 12 hours at most, and never longer than the session |
| Asked again (step-up) | proof older than 5 minutes: restart and stop of the server, creating, changing or removing an administrator, resetting his factor, changing one's own app or codes; older than 30 minutes: Vault UI |
| Stored | TOTP secret encrypted (AES-256-GCM) with `MFA_ENCRYPTION_KEY`, in Vault only; recovery codes as salted SHA-256 |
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
3. Sign in as administrator: the application asks to connect the authenticator app, then shows the
   recovery codes, once. Keep them away from this computer.

## An administrator lost the phone

1. **He has a recovery code**: "Use a recovery code" at sign-in, then *My account → Change phone or app*.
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
