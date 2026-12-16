param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$Zone = "asia-south1-a",
    [string]$ClusterName = "banking-core-gke"
)

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID or pass -ProjectId."
    exit 1
}

gcloud config set project $ProjectId
gcloud container clusters get-credentials $ClusterName --zone $Zone --project $ProjectId
kubectl apply -f "$PSScriptRoot\..\k8s\"
kubectl rollout status deployment/card-service -n banking-core
