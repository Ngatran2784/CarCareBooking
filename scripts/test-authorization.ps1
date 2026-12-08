param(
    [Parameter(Mandatory = $true)][string]$DatabaseName,
    [Parameter(Mandatory = $true)][string]$JdbcAuthDirectory,
    [string]$SqlHost = '127.0.0.1',
    [int]$SqlPort = 1433,
    [string]$HttpBase = ''
)
$ErrorActionPreference = 'Stop'
if ($DatabaseName -notmatch '^[a-zA-Z0-9_]*(test|audit)[a-zA-Z0-9_]*$') {
    throw 'Use a separately seeded test/audit database. Tests write and remove fixture data.'
}
if ($HttpBase -and $HttpBase -notmatch '^http://(localhost|127\.0\.0\.1):[0-9]+/carcare$') {
    throw 'HttpBase must point to the separate local test Tomcat, without a trailing slash.'
}
$taskAuth = (Resolve-Path -LiteralPath $JdbcAuthDirectory).Path
if (!(Test-Path -LiteralPath (Join-Path $taskAuth 'mssql-jdbc_auth-12.10.2.x64.dll'))) {
    throw 'JdbcAuthDirectory must contain mssql-jdbc_auth-12.10.2.x64.dll.'
}
$taskEnvironment = @{}
foreach ($key in @('DB_URL','CARCARE_DB_TESTS','CARCARE_HTTP_BASE','PATH')) {
    $taskEnvironment[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
}
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    $env:DB_URL = "jdbc:sqlserver://${SqlHost}:${SqlPort};databaseName=${DatabaseName};encrypt=true;trustServerCertificate=true;integratedSecurity=true"
    $env:CARCARE_DB_TESTS = 'true'
    $env:CARCARE_HTTP_BASE = $HttpBase
    $env:PATH = "$taskAuth;$env:PATH"
    & mvn -B verify
    if ($LASTEXITCODE -ne 0) { throw "Maven verification failed (exit $LASTEXITCODE). See target/surefire-reports." }
} finally {
    Pop-Location
    foreach ($key in $taskEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($key, $taskEnvironment[$key], 'Process')
    }
}
