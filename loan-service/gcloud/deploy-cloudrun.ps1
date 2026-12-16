param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$Region = "asia-south1",
    [string]$Image = "docker.io/$($env:DOCKER_USERNAME)/loan-service:latest"
)

$ErrorActionPreference = "Stop"

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID or pass -ProjectId."
    exit 1
}

gcloud config set project $ProjectId
gcloud run deploy loan-service `
  --image $Image `
  --region $Region `
  --platform managed `
  --port 8082 `
  --set-env-vars "SPRING_PROFILES_ACTIVE=gcloud,SERVER_PORT=8082" `
  --allow-unauthenticated
