# Read local KrikBuzz reservations. These include failed provider requests.
$ErrorActionPreference = 'Stop'
$config = @{}
$local = Join-Path $PSScriptRoot 'application-local.properties'
if (Test-Path -LiteralPath $local) {
    foreach ($line in Get-Content -LiteralPath $local) {
        if ($line -match '^\s*(DB_USERNAME|DB_PASSWORD|DB_URL)\s*=\s*(.*)$') {
            $config[$Matches[1]] = $Matches[2]
        }
    }
}
function Get-DatabaseSetting([string]$Name) {
    $value = [Environment]::GetEnvironmentVariable($Name)
    if (!$value) { $value = $config[$Name] }
    if (!$value -or $value -match '^\$\{') {
        throw "Set $Name in the environment or application-local.properties before checking usage."
    }
    return $value
}
$url = Get-DatabaseSetting DB_URL
if ($url -notmatch '^jdbc:postgresql://(localhost|127\.0\.0\.1):(\d+)/krikbuzz$') {
    throw 'Expected a local KrikBuzz PostgreSQL URL.'
}
$server = $Matches[1]
$port = $Matches[2]
$userNameValue = Get-DatabaseSetting DB_USERNAME
$password = Get-DatabaseSetting DB_PASSWORD
$psql = (Get-Command psql.exe -ErrorAction SilentlyContinue).Source
if (!$psql) {
    $psql = Get-ChildItem 'C:\Program Files\PostgreSQL\*\bin\psql.exe' | Select-Object -Last 1 -ExpandProperty FullName
}
if (!$psql) { throw 'Install PostgreSQL client tools or add psql to PATH.' }
$sql = "BEGIN READ ONLY;
SELECT COALESCE(usage_day::text, 'All days') AS utc_day,
       COALESCE(sum(moderation),0) AS moderation,
       COALESCE(sum(generation),0) AS generation,
       COALESCE(sum(questions),0) AS questions,
       COALESCE(sum(moderation+generation+questions),0) AS reservations
FROM ai_daily_usage GROUP BY ROLLUP(usage_day) ORDER BY usage_day DESC NULLS FIRST;
COMMIT;"
$previous = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $password
    & $psql -X -w -v ON_ERROR_STOP=1 -h $server -p $port -U $userNameValue -d krikbuzz -c $sql
    if ($LASTEXITCODE) { throw 'PostgreSQL usage query failed.' }
} finally {
    $env:PGPASSWORD = $previous
}