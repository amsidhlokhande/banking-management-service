param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$Region = "asia-south1",
    [string]$Image = "docker.io/$($env:DOCKER_USERNAME)/card-service:latest",
    [string]$AccountServiceUrl = $env:ACCOUNT_SERVICE_URL
)

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID or pass -ProjectId."
    exit 1
}

if (-not $env:DOCKER_USERNAME) {
    Write-Error "Set DOCKER_USERNAME before deploying."
    exit 1
}

gcloud config set project $ProjectId
gcloud run deploy card-service `
  --image $Image `
  --region $Region `
  --platform managed `
  --port 8083 `
  --set-env-vars "SPRING_PROFILES_ACTIVE=prod,SERVER_PORT=8083,ACCOUNT_SERVICE_URL=$AccountServiceUrl" `
  --allow-unauthenticated
