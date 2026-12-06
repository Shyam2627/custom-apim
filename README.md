# Custom API Management Platform

## Overview
This project implements a custom API Management layer using Spring Cloud Gateway, Microsoft Entra ID, Azure SQL Database, and internal backend services for users and orders. API definitions can be registered at runtime through a protected admin API.

## Features
- API routing for users and orders
- Runtime API registration backed by Azure SQL Database
- JWT validation with Microsoft Entra ID
- Scope-based authorization
- Correlation ID propagation
- Request/response logging
- In-memory rate limiting for single-replica gateway deployments
- Timeout, retry, and circuit breaker behavior
- Containerized local deployment with Docker Compose
- Azure Container Apps deployment using GitHub Actions and OIDC

## Architecture

```text
GitHub -> GitHub Actions -> GHCR -> Azure Container Apps
             |
             +--> APIM Gateway -> User Service / Order Service
                          |
                          +--> Microsoft Entra ID
```

## Technology Stack
- Java 21
- Spring Boot 3.4.1
- Spring Cloud 2024.0.0
- Spring Cloud Gateway
- Spring Security
- Spring OAuth2 Resource Server
- Spring Data JPA and Microsoft SQL Server
- Microsoft Entra ID
- Maven
- Docker
- Docker Compose
- Azure Container Apps Consumption
- GitHub Actions

## Local Setup
1. Ensure Java 21 and Maven are installed.
2. Build the project:
   ```bash
   mvn clean verify
   ```
3. For local development, set the Azure SQL URL to use `ActiveDirectoryDefault`.
   When running the gateway directly on your host, this can use your Azure CLI
   login. Docker Compose needs an Azure Identity credential available inside the
   container; a host `az login` is not automatically shared.
   ```powershell
   az login
   $env:SPRING_DATASOURCE_URL="jdbc:sqlserver://<server>.database.windows.net:1433;database=custom-apim;encrypt=true;trustServerCertificate=false;hostNameInCertificate=*.database.windows.net;loginTimeout=30;authentication=ActiveDirectoryDefault"
   ```
4. Start services:
   ```bash
   docker compose up --build
   ```
5. Access the gateway at http://localhost:8080.
6. Open http://localhost:8080/admin.html and connect with `local-admin-token`.
7. Open http://localhost:8080/gateway-check.html to test HTTP methods and inspect route, scope, host, correlation, and upstream results.

## API Examples
- GET http://localhost:8080/actuator/health
- GET http://localhost:8080/api/v1/user-service/
- GET http://localhost:8080/api/v1/order-service/

## Azure Deployment
The deployment scripts in the infrastructure folder target Azure Container Apps with GitHub Actions, OIDC, and GHCR. The design keeps the gateway public while user and order services remain internal.

## Cost Control
- Use Azure for Students free allowances when available.
- Azure SQL Database stores gateway route registrations and approved upstream hosts. Docker Compose does not create a SQL Server container or volume; Azure deployments can use the Azure SQL Database free tier within its monthly limits.
- Monitor Container Apps and GHCR usage.
- Avoid Azure API Management, Redis, and NAT Gateway.

## Security
- JWT validation is enabled by the gateway.
- Request scopes such as `SCOPE_api.read` and `SCOPE_order.read` are enforced.
- Health endpoints remain public.
- No secrets are committed to Git.

## Future Enhancements
- Redis distributed rate limiting
- Centralized API consumer management
- Developer portal
- OpenAPI aggregation
- Distributed tracing and metrics

## GitHub and GHCR deployment

Configure repository variables:

- `AZURE_CLIENT_ID`
- `AZURE_TENANT_ID`
- `AZURE_SUBSCRIPTION_ID`
- `RESOURCE_GROUP`
- `CONTAINERAPPS_ENVIRONMENT`
- `AZURE_ENTRA_ISSUER_URI`
- `AZURE_ENTRA_JWK_SET_URI`
- `AZURE_SQL_SERVER`
- `AZURE_SQL_DATABASE`

The workflow uses `${{ secrets.GITHUB_TOKEN }}` and `packages: write`; no custom GHCR secret is required.
The workflow enables a system-assigned managed identity on the gateway Container
App for Azure SQL access. No SQL username or password secret is needed.

After the first workflow run, set the three GHCR packages to public if Azure should pull them without registry credentials.
