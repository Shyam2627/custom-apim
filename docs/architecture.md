# Architecture

The solution contains an APIM gateway, user service, order service, and an Azure SQL Database API registry.

- APIM gateway is the only public entry point.
- User and order services are internal and not directly exposed.
- Microsoft Entra ID validates JWTs before requests are forwarded.
- The gateway enforces route, scope, rate limit, and resilience policies.
- API definitions and required scopes are mapped as JPA entities and stored in Azure SQL Database through Spring Data JPA.
- Admin changes publish a route refresh event; gateway restarts are not required.
- Docker Compose runs the application containers but does not create a SQL Server container.

## Request flow
1. Client sends a request to the public API gateway.
2. Correlation ID and rate limit filters run.
3. Security validates the JWT and resolves the API's required scope from Azure SQL Database.
4. The gateway routes the request using the current database-backed route definitions.
5. Retry and circuit breaker protect backend calls.
6. The response is returned with a correlation ID in headers.

## Runtime onboarding
Administrators create, update, list, and delete API definitions through `/admin/apis`.
The gateway stores each definition and required scope in Azure SQL Database, then refreshes its routes.
Requests to `/api/v1/**` use the matching database definition for scope authorization.
Definitions survive gateway restarts and Container Apps replica scaling as long as the SQL database remains available.

## Database connectivity
The gateway receives the database connection from these environment variables:

- `SPRING_DATASOURCE_URL`

Azure deployments use the Container App's system-assigned managed identity.
Connections use TLS with certificate validation enabled. Local development can
override the URL to use `ActiveDirectoryDefault`; credentials must be available
to the gateway process.
