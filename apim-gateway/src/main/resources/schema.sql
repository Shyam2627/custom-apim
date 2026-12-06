IF OBJECT_ID(N'dbo.api_definitions', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.api_definitions (
        id VARCHAR(64) NOT NULL PRIMARY KEY,
        route_path VARCHAR(256) NOT NULL UNIQUE,
        gateway_context_path VARCHAR(128),
        upstream_uri VARCHAR(2048) NOT NULL,
        upstream_context_path VARCHAR(512),
        strip_prefix INTEGER NOT NULL DEFAULT 0,
        required_scope VARCHAR(128) NOT NULL,
        remove_authorization_header BIT NOT NULL DEFAULT (0)
    )
END;

IF OBJECT_ID(N'dbo.api_allowed_hosts', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.api_allowed_hosts (
        host VARCHAR(253) NOT NULL PRIMARY KEY
    )
END;