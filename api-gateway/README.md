# Banking API Gateway (`api-gateway` · `https://api.banking.com` / Local `:8080`)

Declarative **Spring Cloud Gateway** (Reactive WebFlux / Netty) providing a single unified entry point (`https://api.banking.com/banking/...` in Kubernetes over TLS `443 -> 8443`, or `http://localhost:8080/banking/...` in local `dev`) for `account-service`, `loan-service`, and `card-service`.

## Declarative Route Table (`src/main/resources/application.yaml`)

| Context Path Prefix | Rewritten Downstream Path | Target Service | Downstream Port |
| :--- | :--- | :--- | :---: |
| `/banking/api/v1/accounts/**` | `/api/v1/accounts/**` (`StripPrefix=1`) | `account-service` | `8081` |
| `/banking/api/v1/loans/**` | `/api/v1/loans/**` (`StripPrefix=1`) | `loan-service` | `8082` |
| `/banking/api/v1/cards/**` | `/api/v1/cards/**` (`StripPrefix=1`) | `card-service` | `8083` |
| `/banking/docs/<service>/**` | `/**` (`RewritePath`) | OpenAPI `/v3/api-docs` | `8081`–`8083` |

## Adding New Endpoints or Microservices
1. **New endpoint on an existing service**: Append to `predicates: Path=...` under that route in `src/main/resources/application.yaml` (no Java changes needed).
2. **New microservice**: Add a `- id:` block in `spring.cloud.gateway.routes[]` pointing `uri` to `${NEW_SERVICE_URL:http://localhost:8084}` and add `NEW_SERVICE_URL` to `k8s/configmap.yaml`.

## Build, Push & Deploy (HTTPS on Port 443)
```powershell
cd api-gateway
mvn clean package -Pdocker-push
.\scripts\setup-tls-secret.ps1
kubectl apply -f k8s/
kubectl rollout status deployment/api-gateway -n banking-platform
curl.exe -k https://api.banking.com/banking/api/v1/accounts?page=0&size=2
# Or verified with exported cert:
# curl.exe --cacert "$env:TEMP\api-gateway.cer" https://api.banking.com/banking/api/v1/accounts?page=0&size=2
```
