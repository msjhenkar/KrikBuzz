param(
    [string]$PgBin = "$env:ProgramFiles\PostgreSQL\19\bin"
)

$ErrorActionPreference = 'Stop'
$workspace = (Resolve-Path $PSScriptRoot).Path
$root = Join-Path $workspace ('target\auth-pg-' + [guid]::NewGuid().ToString('N'))
$data = Join-Path $root 'data'
$pwfile = Join-Path $root 'password'
$ctl = Join-Path $PgBin 'pg_ctl.exe'
$init = Join-Path $PgBin 'initdb.exe'
if (!(Test-Path $init) -or !(Test-Path $ctl)) { throw 'Pass -PgBin pointing to the PostgreSQL bin folder.' }

function New-TestSecret {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes)
}

$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
$listener.Start()
try { $port = $listener.LocalEndpoint.Port } finally { $listener.Stop() }
$settings = @{
    SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$port/postgres"
    SPRING_DATASOURCE_USERNAME = 'auth_test'
    SPRING_DATASOURCE_PASSWORD = New-TestSecret
    JWT_SECRET = New-TestSecret
    SPRING_CONFIG_LOCATION = 'classpath:/application.properties'
    # Never use developer credentials or spend provider quota in database tests.
    SPRING_APPLICATION_JSON = '{"krikbuzz.moderation.url":"","krikbuzz.moderation.model":"","krikbuzz.moderation.api-key":""}'
    KRIKBUZZ_SIMULATOR_ENABLED = 'false'
    KRIKBUZZ_AUTH_TEST_PORT = "$port"
}
$previous = @{}
$starting = $false
Push-Location $workspace
try {
    New-Item -ItemType Directory -Path $root | Out-Null
    [IO.File]::WriteAllText($pwfile, $settings.SPRING_DATASOURCE_PASSWORD)
    & $init -D $data -U auth_test -A scram-sha-256 "--pwfile=$pwfile" -E UTF8 --locale=C
    if ($LASTEXITCODE) { throw 'initdb failed' }
    Remove-Item -LiteralPath $pwfile
    $starting = $true
    & $ctl -D $data -l (Join-Path $root 'server.log') -o "-h 127.0.0.1 -p $port" -w start
    if ($LASTEXITCODE) { throw 'PostgreSQL startup failed' }

    foreach ($name in $settings.Keys) {
        $previous[$name] = [Environment]::GetEnvironmentVariable($name)
        [Environment]::SetEnvironmentVariable($name, $settings[$name])
    }
    & .\mvnw.cmd -B -ntp test
    if ($LASTEXITCODE) { throw 'Backend tests failed' }
} finally {
    foreach ($name in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name])
    }
    Pop-Location
    if ($starting -and (Test-Path (Join-Path $data 'postmaster.pid'))) {
        & $ctl -D $data -m fast -w stop
        if ($LASTEXITCODE) { throw "Could not stop test server. Data retained at $root" }
    }
    if (Test-Path -LiteralPath $root) {
        $resolved = (Resolve-Path -LiteralPath $root).Path
        if ($resolved -eq $root -and (Split-Path $resolved) -eq (Join-Path $workspace 'target') -and
                (Split-Path $resolved -Leaf) -match '^auth-pg-[0-9a-f]{32}$') {
            Remove-Item -LiteralPath $resolved -Recurse -Force
        }
    }
}
