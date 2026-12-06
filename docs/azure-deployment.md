# Azure deployment with GitHub Actions and GHCR

## Prerequisites

- GitHub account and repository
- Azure for Students subscription
- Azure CLI with the `containerapp` extension
- Docker Engine or Docker Desktop
- GitHub Container Registry access
- Microsoft Entra app registration for JWT validation
- GitHub Actions OIDC app registration for deployment

This setup uses GHCR and Azure SQL Database. It does not require Azure Container Registry or Azure Files.

## 1. Create Azure resources

In PowerShell:

```powershell
$env:RESOURCE_GROUP="rg-custom-apim"
$env:LOCATION="eastus"
$env:CONTAINERAPPS_ENV="cae-custom-apim"
$env:ALLOW_AZURE_CHARGES="YES"

bash infrastructure/azure/create-resources.sh
```

This creates only:

- One resource group
- One Azure Container Apps environment

## 2. Create an Azure SQL Database free-tier database

Use the Azure SQL free-tier creation path rather than the regular SQL database
creation flow; selecting the Development workload alone does not enable the free tier:

1. Open the [Azure SQL hub](https://aka.ms/azuresqlhub) in the Azure portal.
2. In **Create a database**, select **Start free**.
3. Select the subscription and resource group, name the database `custom-apim`, and select
   or create a logical SQL server. For a new server, configure a SQL admin login and
   a strong password.
4. Confirm the cost summary shows the free-tier offer. Keep the free-limit behavior
   set to pause at the monthly limit; do not enable paid overages.
5. Select **Review + create**, then create the database.
6. Configure networking to allow the gateway to reach the server. For local testing,
   add your current client IP to the server firewall. For Container Apps, use private
   networking or restrict access to the app's outbound IPs.

The current free tier includes monthly allowances of 100,000 vCore seconds, 32 GB
data, and 32 GB backup storage per database, subject to eligibility and service
limits. Check the Azure portal cost summary before deployment; networking and other
Azure resources can still incur charges.

## 3. Configure Microsoft Entra database access

The screenshot shows the Container App's system-assigned identity is **Off**.
Enable it in Azure Portal:

1. Open Container Apps > `custom-apim` > **Security > Identity**.
2. On the **System assigned** tab, change **Status** to **On** and select **Save**.
3. Confirm Azure shows a principal/object ID after the save completes.

The GitHub workflow and `deploy.sh` also enable this identity during deployment.
You do not need a separate service principal, app registration, client ID, or
client secret for database authentication. The Container App's managed identity
is itself an Entra principal; the `CREATE USER` statement below maps it into SQL
so Azure SQL can authorize it.
Set a Microsoft Entra administrator on the logical SQL server. In the `custom-apim`
database, create a contained database user for the Container App identity and grant
the permissions needed for startup schema creation and runtime CRUD:

```sql
CREATE USER [custom-apim] FROM EXTERNAL PROVIDER;
GRANT CREATE TABLE TO [custom-apim];
GRANT ALTER ON SCHEMA::dbo TO [custom-apim];
GRANT SELECT, INSERT, UPDATE, DELETE ON SCHEMA::dbo TO [custom-apim];
```

The application uses Spring Data JPA with the SQL Server driver's
`ActiveDirectoryManagedIdentity` authentication. No SQL username or password is
required. Ensure SQL firewall/network rules also allow the Container App to reach
the server. Restart or redeploy the gateway after granting database access.

## 4. Configure Microsoft Entra API authentication

Create an app registration that represents the gateway API. This is for validating
client JWTs and is separate from the Container App identity used for database access.
Configure these values:

```text
Issuer URI:
https://login.microsoftonline.com/<tenant-id>/v2.0

JWK set URI:
https://login.microsoftonline.com/<tenant-id>/discovery/v2.0/keys

Scopes:
api.read
order.read
external.read
apim.admin
```

Set the values locally:

```powershell
$env:AZURE_ENTRA_ISSUER_URI="https://login.microsoftonline.com/<tenant-id>/v2.0"
$env:AZURE_ENTRA_JWK_SET_URI="https://login.microsoftonline.com/<tenant-id>/discovery/v2.0/keys"
```

Never enable `SPRING_PROFILES_ACTIVE=local` in Azure.

## 5. Push source to GitHub

```powershell
git init
git add .
git commit -m "Initial custom APIM setup"
git branch -M main
git remote add origin https://github.com/<github-owner>/<github-repository>.git
git push -u origin main
```

## 6. Configure GitHub repository variables

Open **Settings → Secrets and variables → Actions → Variables** and add:

- `AZURE_CLIENT_ID` (GitHub Actions OIDC deployment app; not used for SQL authentication)
- `AZURE_TENANT_ID`
- `AZURE_SUBSCRIPTION_ID`
- `RESOURCE_GROUP=rg-custom-apim`
- `CONTAINERAPPS_ENVIRONMENT=cae-custom-apim`
- `AZURE_ENTRA_ISSUER_URI`
- `AZURE_ENTRA_JWK_SET_URI`
- `AZURE_SQL_SERVER=<logical-server-name>.database.windows.net`
- `AZURE_SQL_DATABASE=custom-apim`

No Docker Hub or Azure Container Registry secret is required.

## 7. Configure GHCR packages

The workflow builds three packages:

```text
ghcr.io/<github-owner>/<github-repository>-user:<git-sha>
ghcr.io/<github-owner>/<github-repository>-order:<git-sha>
ghcr.io/<github-owner>/<github-repository>-gateway:<git-sha>
```

Push the images by running the workflow. For Azure to pull them without credentials, open each package in GitHub and set **Package settings → Visibility → Public**.

A private GHCR package requires Azure Container Apps registry credentials; public packages are simpler for a student project.

## 8. Deploy through GitHub Actions

Open **Actions → Deploy to Azure Container Apps → Run workflow**. The workflow:

1. Builds the Java project.
2. Logs into GHCR using `${{ secrets.GITHUB_TOKEN }}`.
3. Builds and pushes all three container images.
4. Creates or updates internal user and order apps.
5. Creates or updates the external gateway app.

The workflow runs automatically after pushes to `main` or `master`. A manual workflow run does not deploy unless `allow_azure_charges=true`.

## 9. Verify the deployment

Get the gateway URL:

```powershell
az containerapp show --name custom-apim --resource-group rg-custom-apim --query properties.configuration.ingress.fqdn -o tsv
```

Test health:

```powershell
curl https://<gateway-fqdn>/actuator/health
```

API requests require Entra JWT access:

```text
Authorization: Bearer <entra-access-token>
```

Expected status behavior:

- Missing or invalid JWT: `401`
- Valid JWT but insufficient scope: `403`
- Valid JWT with required scope: request forwarded

## 10. Cost control

- Use Azure Container Apps Consumption mode.
- Keep `minReplicas=0` and `maxReplicas=1`.
- Do not create Azure Container Registry or Azure Files.
- Azure SQL API definitions persist across gateway restarts and replica scaling.
- Keep Azure SQL within its free-tier limits and verify Cost Management; Container Apps and networking can incur separate charges.
- GHCR package storage and pulls are separate from Azure credit; public packages avoid Azure pull credentials.
- Create a Cost Management budget for notifications, but remember it does not stop resources.

## 11. Registry summary

GHCR supplies the gateway, user, and order images. GitHub Actions authenticates with `${{ secrets.GITHUB_TOKEN }}`; no separate container registry account or token is required for public packages.
