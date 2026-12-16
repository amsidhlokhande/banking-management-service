param(
    [int]$Port = 8082
)

$ErrorActionPreference = "SilentlyContinue"
$connections = Get-NetTCPConnection -LocalPort $Port -State Listen
if (-not $connections) {
    Write-Host "No active process listening on port $Port."
    exit 0
}

foreach ($conn in $connections) {
    $proc = Get-Process -Id $conn.OwningProcess
    if ($proc) {
        Write-Host "Stopping $($proc.ProcessName) (PID=$($proc.Id)) listening on port $Port..."
        Stop-Process -Id $proc.Id -Force
    }
}
