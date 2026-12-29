# Sign-in: limits, pauses and sessions

## Rules

| Rule | Value | Where |
|---|---|---|
| One address | 30 failures in 15 minutes: no sign-in from there for 30 minutes | `unijourney.security.login.*`, Redis |
| One account | 5 failures in a row: password sign-ins pause for 1 minute; each further failure doubles it, up to 1 hour | `SignInPause`, `auth.credentials.locked_until` |
| One account, 100 in a row | paused until the password is reset or an administrator lifts it | `SignInPause.CEILING` |
| A device the account already used | not affected by the pause; after 5 failures of its own it is no longer known | cookie `__Host-UJ-DEVICE` (90 days), Redis `unijourney:known-device:*` |
| Session | ends after 30 minutes without requests, and 12 hours after the sign-in in any case | `server.servlet.session.timeout`, `unijourney.security.session.max-lifetime` |

Attempts made during a pause are refused, right password or not, with the same answer as a wrong
password, and are not counted: a pause always ends when it said it would. Google and GitHub sign-ins
are never paused: no password of ours can be guessed there.

Why a pause and not a lock: a lock that only an administrator or a reset can lift lets anybody close
the account of anybody else. The pause keeps the number of guesses low (at most 5, then about 24 a
day, 100 in all) and ends by itself.

## "I can't sign in and my password is right"

1. From a device already used, the pause does not apply: check for a typing mistake, or a browser that deletes its
   cookies.
2. From a new device: "Forgot password". The link lifts the pause, and the browser in which the new
   password is chosen is recognised from then on. Or wait for the end of the pause.
3. An administrator with the Accounts panel sees who is paused, and until when, in "Locked accounts", and can lift the pause.
   It is worth asking the holder first: if the attempts are not theirs, leaving the pause costs
   them nothing.

## "Google (or GitHub) no longer opens my account"

The first sign-in links the provider's account to ours by the verified address; from then on only the
provider's own identifier counts (`auth.federated_identities`), because an address can pass to another person. Who
has a new Google account with the old address is therefore refused, and signs in with the password. Once
sure of who is asking, delete the link (as the database owner); the next sign-in makes the new one:

```sql
DELETE FROM auth.federated_identities i USING auth.users u
WHERE u.id = i.user_id AND i.provider = 'google' AND u.username = 'the address of the account';
```

## An account may be in the wrong hands

The holder, still signed in: "My account", "Change the password". It asks for the current one (5 wrong ones close it for 15
minutes) and ends every session.

"Send a reset link" on the account's page: the password stops working at once, all its sessions end
and the holder gets a link valid for 24 hours. The administrator never sees nor chooses the
password, so nobody can act in the holder's name (OWASP ASVS 5.0, 6.4.6). If the link has expired, the
holder uses "Forgot password". The audit log records `RESET_ACCOUNT_PASSWORD` and who asked for it.

## Redis is down

Sessions are in Redis too, so nobody works anyway. While it recovers, no device is recognised and
everybody follows the account's pause (fail closed); the limit per address is skipped (fail open).
