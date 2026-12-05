# Security

## Microsoft Entra authentication

The gateway validates Entra JWTs using:

- JWK signature verification
- Issuer validation
- Audience validation
- Expiry and not-before validation
- `scp` and `roles` conversion to `SCOPE_*` authorities

Environment variables:

```text
AZURE_ENTRA_ISSUER_URI
AZURE_ENTRA_JWK_SET_URI
API_AUDIENCES
APP_UI_TENANT_ID
APP_UI_CLIENT_ID
APP_UI_API_APP_ID
```

Production must activate neither `local` nor `test`; the production JWT decoder is active for every other profile.

## API authorization

Protected API routes use the required scope stored in the API registry. Admin routes require `SCOPE_apim.admin`.

Status behavior:

- `401` — missing, invalid, expired, or undecodable JWT
- `403` — authenticated caller lacks the API or admin scope
- `400` — invalid API, host, or user input
- `503` — Entra/Graph user management is not configured

## Runtime user management

Administrators can list users and app roles and add/remove app-role assignments from `/admin.html`.

The gateway uses Microsoft Graph with one of these server-side identities:

- Azure managed identity in Azure Container Apps
- Client ID and client secret in local development

Required Graph permissions for the gateway identity:

- `User.Read.All` — find users and read invitation state
- `AppRoleAssignment.ReadWrite.All` — list and manage app-role assignments
- `Invitation.ReadWrite.All` — invite guest users

Grant these permissions as application permissions and grant administrator consent.

## Browser API tester

`/tryit.html` provides Microsoft sign-in through MSAL and manual bearer-token testing. It is public, but API calls and registry access remain token-protected.

The browser stores no token in local storage or cookies. The token remains in page memory and is removed when the tab/page is refreshed or the user signs out.

## Local development

The `local` profile accepts `LOCAL_ADMIN_TOKEN` and assigns all application scopes for demo use. It must never be enabled in Azure or a shared environment.

The `test` profile creates synthetic JWT authorities for unit tests only.

## Forwarding security

External API definitions can remove the caller `Authorization` header before forwarding. Provider credentials must be stored separately in environment variables or a secret store and must not be written into H2 records.
