# Security

## Entra ID configuration
1. Create an application registration in Microsoft Entra ID.
2. Expose an API and define scopes such as `api.read` and `order.read`.
3. Configure your front-end or API client to request the relevant scopes.
4. Set the gateway JWT issuer and JWK URI through environment variables.

## Gateway behavior
- Validates JWT signature.
- Checks issuer and audience claims.
- Applies scope-based authorization.
- Rejects requests without valid JWT with HTTP 401.
- Rejects malformed scope matches with HTTP 403.
- Keeps Azure SQL credentials out of source control.
- Uses TLS for Azure SQL connections.

## Database credentials
Azure SQL authentication uses a dedicated SQL user with only the permissions
required by the gateway. Store the SQL password in Azure Container Apps secrets and
GitHub Actions secrets; do not pass it as a plain Container Apps environment
variable. Local Docker Compose reads credentials from `AZURE_SQL_USERNAME` and
`AZURE_SQL_PASSWORD`.

The `local` Spring profile and fixed local admin token are for development only.
Do not enable it in Azure or shared environments.
