param(
    [ValidateSet("local", "push")]
    [string]$Mode = "push",
    [switch]$SkipJib
)

$env:JIB_SKIP = if ($SkipJib) { "true" } else { "false" }

if ($Mode -eq "push") {
    if (-not $env:DOCKER_USERNAME -or -not $env:DOCKER_PASSWORD) {
        Write-Error "Set DOCKER_USERNAME and DOCKER_PASSWORD before pushing."
        exit 1
    }
    mvn clean package -Pdocker-push
} else {
    mvn clean package -Pdocker-local
}
