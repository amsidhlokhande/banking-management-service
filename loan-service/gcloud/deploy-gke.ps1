param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$ClusterName = "banking-gke-cluster",
    [string]$Region = "asia-south1"
)

$ErrorActionPreference = "Stop"

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID or pass -ProjectId."
    exit 1
}

gcloud config set project $ProjectId
gcloud container clusters get-credentials $ClusterName --region $Region
kubectl apply -f ..\k8s\namespace.yaml
kubectl apply -f ..\k8s\configmap.yaml
kubectl apply -f ..\k8s\secret.yaml
kubectl apply -f ..\k8s\deployment.yaml
kubectl apply -f ..\k8s\service.yaml
kubectl apply -f ..\k8s\hpa.yaml
kubectl rollout status deployment/loan-service -n banking-platform
