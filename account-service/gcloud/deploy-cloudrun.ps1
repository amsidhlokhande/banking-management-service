param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$Region = "asia-south1",
    [string]$Image = "docker.io/$($env:DOCKER_USERNAME)/account-service:latest"
)

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID environment variable or pass -ProjectId."
    exit 1
}
if (-not $env:DOCKER_USERNAME) {
    Write-Error "Set DOCKER_USERNAME environment variable before deploying."
    exit 1
}

gcloud config set project $ProjectId
gcloud run deploy account-service `
  --image $Image `
  --region $Region `
  --platform managed `
  --port 8081 `
  --set-env-vars "SPRING_PROFILES_ACTIVE=gcloud,prod" `
  --allow-unauthenticated
