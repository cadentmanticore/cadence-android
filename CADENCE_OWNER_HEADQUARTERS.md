# Owner Headquarters: operating guide (phone friendly)

## First-time setup
1. In your hosting secrets add `CADENCE_OWNER_SETUP_TOKEN` (24+ random characters) and `CADENCE_SECRET_KEY` (another long random value). Restart.
2. Open `/account` → **Owner setup**. Enter the token and a new password.
3. Sign in as `gloryofvance@gmail.com`, set up the authenticator, **save the recovery codes**.
4. Open `/hq`. To edit code and run builds, add a fine-grained `GITHUB_TOKEN` for the repository.

## Get the 3.0 source into GitHub (once)
The 3.0 Android code is in this project's `android/` folder. It has **not** been pushed to GitHub, so Headquarters currently shows 2.0. From a computer or Termux:
```
git clone https://github.com/cadentmanticore/cadence-android && cd cadence-android
git checkout -b cadence-3.0
cp -a /path/to/project/android/. .
git add -A && git commit -m "Cadence 3.0 alpha" && git push -u origin cadence-3.0
```
Then open a pull request from the Git tab.

## Sections
| Tab | Does | Does not |
|---|---|---|
| Overview | counts, health, security events, integrations | alerting, uptime history |
| Files | browse, search, create, edit, rename, move, copy, delete, upload, download, history, restore | edit more than one file per editor commit |
| Git | branches, history, diffs, compare, pull requests, merge, tags | resolve conflicts in the browser |
| Builds | start CI, history, steps, logs, artifacts | terminal, choose variants, side-by-side build comparison, production signing |
| Users | search, suspend, restore, revoke, reset link | custom roles |
| Devices | inventory, test/production label, approved requests | ADB, screenshots, install |
| Platform | maintenance, flags, announcements, release records, reports | staged rollout, targeted notifications, config versioning |
| Audit | latest 200 actions | export |

Feature flags are published at `GET status`; the current Android app does not yet read them.

## Recovery
Lost authenticator: recovery code, or on the server `node scripts/owner.mjs reset-mfa`. Lost phone: `node scripts/owner.mjs revoke-sessions`.
