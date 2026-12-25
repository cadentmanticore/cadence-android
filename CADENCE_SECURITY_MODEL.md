# Security model and threat model

| Asset / surface | Threat | Mitigation | Residual risk |
|---|---|---|---|
| Passwords | Database theft | scrypt (N=2^15) with per-user salt | Weak passwords; no breach-list check |
| Sessions | Token theft | 256-bit random, only SHA-256 stored; httpOnly cookie on web; Keystore on Android; 30 days (owner 1 day); revocable | A stolen live token works until revoked |
| Login | Brute force | Per-IP and per-account rate limits | Per-account limit lets an attacker lock a user out for 15 min; IP comes from `x-forwarded-for`, so deploy behind a trusted proxy |
| CSRF | Cross-site writes | Required `x-cadence` header, no CORS | — |
| Owner takeover | Claiming or impersonating | Claim needs a server-only secret, works once; unique DB index allows one owner; MFA mandatory; step-up code for sensitive actions; TOTP replay rejected | Whoever controls server env or database controls the platform |
| Lost owner phone | Account abuse | Short sessions, step-up, recovery codes, `scripts/owner.mjs` | Phone holding both a session and the authenticator, unlocked |
| Authorization | Privilege escalation | Every owner and GitHub route checks role, MFA and session on the server | — |
| Privacy | Owner reading user data | Other users' diagnostics are hidden; commands only to owner's own devices | Owner with DB access can read sync blobs |
| GitHub | Destructive or malicious writes | No force-push; typed confirmation on default branch; step-up for deletes and merges; audit | A leaked `GITHUB_TOKEN` bypasses all of this. Use a fine-grained token for this one repository |
| Device requests | Remote control | Five fixed types, device opt-in, per-request approval, no shell | — |
| Resonance rooms | Guessing codes, eavesdropping, self-promotion | 8-character random code, join rate limits, membership and role checked server-side, removed people cannot rejoin, emails never returned | Anyone given a code can join until removed; chat is not end-to-end encrypted |
| Recognition | Ambient audio leaving the phone | Only on tap, permission on first use, 9 s, sent to AudD over HTTPS, file deleted | AudD's own retention applies |
| Android app | Malicious intents, traffic | Unknown routes ignored; tiles protected by system permission; HTTPS for the Cadence server (HTTP only on private addresses) | Cleartext is permitted app-wide for LAN music servers |
| Release integrity | Tampered APK | SHA-256 recorded; production signing only from environment | Test APK is debug-signed |
| Backups | Disclosure | `scripts/backup.sh` encrypts (AES-256-CBC, PBKDF2; not authenticated) | Passphrase handling is manual |
| Audit log | Tampering | No API edits or deletes it | A database administrator can |

Authenticator secrets are AES-256-GCM encrypted. **Set `CADENCE_SECRET_KEY`** before enabling MFA, otherwise the key derives from the database URL. Changing it later invalidates enrolled authenticators (`scripts/owner.mjs reset-mfa`).

No backdoor or master password exists. The owner address (`CADENCE_OWNER_EMAIL`, required) only names which account the claim creates; it grants nothing by itself.

## Not done
External penetration test, dependency vulnerability scan for Gradle, Content-Security-Policy, breach-password check, security alert notifications.

## Data collected
Account email; devices you register (model, Android version, app version); settings you back up (recent searches removed); crash text only when you press Send diagnostics; IP and user agent on sessions and audit. Music files never leave the phone. Listening history is not uploaded; if you use Resonance, the current song title, artist and timing, your room display name and chat are stored for the life of the room. Recognition history stays on the device (and in backup files you export yourself).
