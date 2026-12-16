$port = 8083
$connections = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue

if (-not $connections) {
    Write-Host "No active listener found on port $port." -ForegroundColor Yellow
    exit 0
}

$connections | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object {
    Write-Host "Stopping card-service process PID $_ on port $port..." -ForegroundColor Cyan
    Stop-Process -Id $_ -Force
}
