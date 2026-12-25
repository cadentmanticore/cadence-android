# Backend

Base `/api/v1`. JSON. Writes need header `x-cadence: 1`. Auth by cookie (web) or `Authorization: Bearer` (app). Errors: `{ "error": string }`; `428` means confirm with `auth/elevate`.

## Public
`GET status`, `GET auth/me`, `POST auth/register|login|forgot|reset|verify`, `POST owner/claim`, `GET /api/health`

## Signed in
`POST auth/logout|elevate`, `POST account/password|mfa/setup|mfa/enable|delete|report`, `GET account/sessions|export`, `POST account/sessions/revoke`, `GET devices`, `POST devices/heartbeat|remove`, `GET devices/commands`, `POST devices/commands/result`, `GET|PUT sync/settings`

## Owner only (MFA)
`GET owner/overview|users|devices|platform|audit`, `POST owner/users|devices|platform`
`GET gh/status|tree|file|branches|commits|compare|diff|pulls|tags|runs|run/:id|log/:id|artifact/:id`, `POST gh/commit|branches|pulls|merge|tags|dispatch`

## Environment
| Name | Needed for |
|---|---|
| `DATABASE_URL` | required |
| `CADENCE_OWNER_SETUP_TOKEN` | claiming ownership (24+ random characters) |
| `CADENCE_SECRET_KEY` | encrypting authenticator secrets |
| `CADENCE_OWNER_EMAIL` | owner address; required before ownership can be claimed (no default) |
| `GITHUB_TOKEN` | writes, logs, artifacts, builds (fine-grained: Contents, Pull requests, Actions, Workflows) |
| `CADENCE_GITHUB_REPO` | defaults to `cadentmanticore/cadence-android` |
| `RESEND_API_KEY`, `EMAIL_FROM`, `CADENCE_PUBLIC_URL` | verification and reset email |

Schema changes: `npx drizzle-kit push`. Sync is last-write-wins for one settings document. No scheduled jobs; expired sessions and rate-limit rows are not pruned.
