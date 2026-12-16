param(
    [ValidateSet("local", "push")]
    [string]$Mode = "local",
    [switch]$SkipJib
)

$ErrorActionPreference = "Stop"
$env:JIB_SKIP = if ($SkipJib) { "true" } else { "false" }

$serviceRoot = Split-Path -Parent $PSScriptRoot
Push-Location $serviceRoot
try {
    if ($Mode -eq "push") {
        if (-not $env:DOCKER_USERNAME -or -not $env:DOCKER_PASSWORD) {
            Write-Error "Set DOCKER_USERNAME and DOCKER_PASSWORD environment variables before pushing."
            exit 1
        }
        mvn clean package -Pdocker-push
    } else {
        if (-not $env:DOCKER_USERNAME) {
            $env:DOCKER_USERNAME = "local"
        }
        mvn clean package -Pdocker-local
    }
} finally {
    Pop-Location
}
