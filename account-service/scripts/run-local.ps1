param(
    [string]$Profile = "dev"
)

$ErrorActionPreference = "Stop"
$env:JIB_SKIP = "true"
$env:SPRING_PROFILES_ACTIVE = $Profile

Write-Host "Starting account-service on :8081 with profile '$Profile'..." -ForegroundColor Cyan
mvn spring-boot:run "-Dspring-boot.run.profiles=$Profile"
