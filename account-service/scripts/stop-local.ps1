param(
    [int]$Port = 8081
)

$connections = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
if (-not $connections) {
    Write-Host "No active process listening on port $Port." -ForegroundColor Yellow
    exit 0
}

foreach ($conn in $connections) {
    $procId = $conn.OwningProcess
    Write-Host "Stopping process PID $procId on port $Port..." -ForegroundColor Cyan
    Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
}
Write-Host "account-service on port $Port stopped." -ForegroundColor Green
