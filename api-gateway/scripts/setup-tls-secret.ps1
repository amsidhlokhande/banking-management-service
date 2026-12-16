param(
    [string]$Namespace = "banking-platform",
    [string]$SecretName = "api-gateway-tls-secret",
    [string]$Domain = "api.banking.com",
    [string]$KeystorePassword = "banking-gateway-tls-pass"
)

$ErrorActionPreference = "Stop"
$p12Path = Join-Path $env:TEMP "api-gateway.p12"
$cerPath = Join-Path $env:TEMP "api-gateway.cer"
Remove-Item $p12Path, $cerPath -Force -ErrorAction SilentlyContinue

& keytool -genkeypair `
    -alias api-gateway `
    -keyalg RSA `
    -keysize 2048 `
    -storetype PKCS12 `
    -keystore $p12Path `
    -validity 3650 `
    -storepass $KeystorePassword `
    -keypass $KeystorePassword `
    -dname "CN=$Domain, OU=BankingPlatform, O=AmsidhMVC, L=Pune, ST=MH, C=IN" `
    -ext "SAN=DNS:$Domain,DNS:localhost,DNS:api-gateway,DNS:api-gateway.$Namespace.svc.cluster.local,IP:127.0.0.1"

if ($LASTEXITCODE -ne 0) {
    throw "keytool failed to generate $p12Path"
}

& keytool -exportcert `
    -alias api-gateway `
    -keystore $p12Path `
    -storepass $KeystorePassword `
    -rfc `
    -file $cerPath

$manifest = kubectl create secret generic $SecretName `
    --namespace $Namespace `
    --from-file=api-gateway.p12=$p12Path `
    --from-literal=SSL_KEYSTORE_PASSWORD=$KeystorePassword `
    --dry-run=client -o yaml

$manifest | kubectl apply -f -
Remove-Item $p12Path -Force -ErrorAction SilentlyContinue
Write-Host "Applied TLS secret '$SecretName' for '$Domain' in '$Namespace'. Public PEM cert exported to: $cerPath"
