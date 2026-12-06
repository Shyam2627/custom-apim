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

## Database identity
Azure Container Apps uses the gateway's system-assigned managed identity to connect
to Azure SQL. Grant that identity only the database permissions required by the
gateway; no database password secret is required. Local development can use
`ActiveDirectoryDefault` with a credential available to the gateway process.

The `local` Spring profile and fixed local admin token are for development only.
Do not enable it in Azure or shared environments.
