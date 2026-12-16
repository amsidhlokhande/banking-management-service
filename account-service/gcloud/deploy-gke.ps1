param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$ClusterName = "banking-gke-cluster",
    [string]$Zone = "asia-south1-a"
)

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID environment variable or pass -ProjectId."
    exit 1
}

gcloud config set project $ProjectId
gcloud container clusters get-credentials $ClusterName --zone $Zone --project $ProjectId

kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/deployment.yaml
kubectl apply -f k8s/service.yaml
kubectl apply -f k8s/hpa.yaml

kubectl rollout status deployment/account-service -n banking-platform
