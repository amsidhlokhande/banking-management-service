$ErrorActionPreference = "Stop"

$env:JIB_SKIP = "true"
if (-not $env:SPRING_PROFILES_ACTIVE) {
    $env:SPRING_PROFILES_ACTIVE = "dev"
}

$serviceRoot = Split-Path -Parent $PSScriptRoot
Push-Location $serviceRoot
try {
    Write-Host "Starting card-service on port 8083 with profile '$($env:SPRING_PROFILES_ACTIVE)'..." -ForegroundColor Cyan
    mvn spring-boot:run "-Dspring-boot.run.profiles=$($env:SPRING_PROFILES_ACTIVE)"
} finally {
    Pop-Location
}
