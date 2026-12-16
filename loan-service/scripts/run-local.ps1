$ErrorActionPreference = "Stop"

$env:JIB_SKIP = "true"
if (-not $env:SPRING_PROFILES_ACTIVE) {
    $env:SPRING_PROFILES_ACTIVE = "dev"
}
if (-not $env:SERVER_PORT) {
    $env:SERVER_PORT = "8082"
}

Write-Host "Starting loan-service on port $env:SERVER_PORT with profile '$env:SPRING_PROFILES_ACTIVE' (JIB_SKIP=$env:JIB_SKIP)..."
mvn spring-boot:run
