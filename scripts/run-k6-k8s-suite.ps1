param(
    [string]$Namespace = "banking-platform",
    [string]$EvidenceDir = "docs/e2e-test-evidence",
    [int]$PoolSize = 15,
    [int]$TargetRps = 100
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $EvidenceDir | Out-Null

function Wait-HttpReady {
    param([string]$Url, [int]$Retries = 30)
    for ($i = 0; $i -lt $Retries; $i++) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -Method Get -TimeoutSec 3 -UseBasicParsing
            if ($resp.StatusCode -eq 200) { return $true }
        } catch {
            Start-Sleep -Seconds 1
        }
    }
    throw "Endpoint not ready: $Url"
}

$accounts = [System.Collections.Generic.List[string]]::new()
$pairs    = [System.Collections.Generic.List[string]]::new()
$loans    = [System.Collections.Generic.List[string]]::new()
$cards    = [System.Collections.Generic.List[string]]::new()

# Step 1: Seed 15 accounts, loans, and active credit cards via temporary port-forward
$pfAccount = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/account-service", "18081:8081") -PassThru -WindowStyle Hidden
$pfLoan    = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/loan-service",    "18082:8082") -PassThru -WindowStyle Hidden
$pfCard    = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/card-service",    "18083:8083") -PassThru -WindowStyle Hidden

try {
    Wait-HttpReady "http://localhost:18081/actuator/health/readiness"
    Wait-HttpReady "http://localhost:18082/actuator/health/readiness"
    Wait-HttpReady "http://localhost:18083/actuator/health/readiness"

    $runTag = Get-Random -Minimum 100 -Maximum 899
    Write-Host "Seeding $PoolSize accounts, loans, and active credit cards (runTag=$runTag)..."

    for ($i = 1; $i -le $PoolSize; $i++) {
        $p1 = [char](65 + (($i - 1) % 26))
        $p2 = [char](65 + (($runTag) % 26))
        $pan = "KVP${p1}${p2}" + ("{0:D4}" -f ($runTag * 10 + $i)).Substring(0, 4) + $p1
        $aadhaar = ("98${runTag}5566" + ("{0:D4}" -f $i)).Substring(0, 12)
        $phone = "+9198" + ("{0:D8}" -f ($runTag * 1000 + $i))

        $accBody = @{
            accountType = "SAVINGS"
            fullName = "K6 Load User $i"
            email = "k6.incluster.${runTag}.${i}@example.com"
            phone = $phone
            dateOfBirth = "1993-04-15"
            panNumber = $pan
            aadhaarNumber = $aadhaar
            address = "Plot $i, Tech Park, Bengaluru"
            initialDeposit = 50000.00
            currency = "INR"
        } | ConvertTo-Json

        $accResp = Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts" -Method Post -ContentType "application/json" -Body $accBody
        $accNo = $accResp.data.accountNumber
        $custId = $accResp.data.customerId

        $kycBody = @{
            email = "k6.incluster.${runTag}.${i}@example.com"
            phone = $phone
            address = "Plot $i, Tech Park, Bengaluru"
            kycStatus = "VERIFIED"
        } | ConvertTo-Json
        Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$accNo/kyc" -Method Put -ContentType "application/json" -Body $kycBody | Out-Null

        $loanBody = @{
            accountNumber = $accNo
            customerId = $custId
            loanType = "PERSONAL"
            principalAmount = 100000.00
            tenureMonths = 24
        } | ConvertTo-Json
        $loanResp = Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/apply" -Method Post -ContentType "application/json" -Body $loanBody
        $loanNo = $loanResp.data.loanNumber

        $cardBody = @{
            accountNumber = $accNo
            cardType = "CREDIT"
            cardNetwork = "VISA"
            requestedDailyLimit = 300000.00
            requestedCreditLimit = 1000000.00
        } | ConvertTo-Json
        $cardResp = Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/issue" -Method Post -ContentType "application/json" -Body $cardBody
        $cardId = $cardResp.data.id

        $actBody = @{ pin = "4321" } | ConvertTo-Json
        Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/$cardId/activate" -Method Post -ContentType "application/json" -Body $actBody | Out-Null

        $accounts.Add($accNo)
        $pairs.Add("${accNo}:${custId}")
        $loans.Add($loanNo)
        $cards.Add("$cardId")
    }
    Write-Host "Seeded $PoolSize records cleanly. Running brief JIT/pool warmup pass..."
    for ($w = 0; $w -lt $PoolSize; $w++) {
        $acc = $accounts[$w]
        $ln  = $loans[$w]
        $cid = $cards[$w]
        Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$acc/validation" -Method Get | Out-Null
        Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts?page=0&size=10" -Method Get | Out-Null
        Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/$ln" -Method Get | Out-Null
        Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/account/${acc}?page=0&size=20" -Method Get | Out-Null
        Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/$cid" -Method Get | Out-Null
        Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/account/${acc}?page=0&size=10" -Method Get | Out-Null
        if ($w -lt 9) {
            $warmTxn = @{ txnType = "CREDIT"; amount = 25.00; channel = "API"; description = "warmup"; transactionRef = "WARM-$runTag-$w" } | ConvertTo-Json
            Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$acc/transactions" -Method Post -ContentType "application/json" -Body $warmTxn | Out-Null
            $warmAuth = @{ merchantName = "WarmupStore"; amount = 15.00; pin = "4321" } | ConvertTo-Json
            Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/$cid/authorize" -Method Post -ContentType "application/json" -Body $warmAuth | Out-Null
        }
    }
    Write-Host "Warmup complete. Closing seeding port-forwards..."
} finally {
    foreach ($p in @($pfAccount, $pfLoan, $pfCard)) {
        if ($p -and -not $p.HasExited) {
            Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
        }
    }
}

$accountPoolCsv = $accounts -join ","
$pairPoolCsv    = $pairs -join ","
$loanPoolCsv    = $loans -join ","
$cardPoolCsv    = $cards -join ","

# Step 2: Upload k6 scripts into ConfigMap inside banking-platform
kubectl delete configmap k6-scripts -n $Namespace --ignore-not-found | Out-Null
kubectl create configmap k6-scripts -n $Namespace `
    --from-file=k6-account-service-load-test.js=account-service/scripts/k6-account-service-load-test.js `
    --from-file=k6-loan-service-load-test.js=loan-service/scripts/k6-loan-service-load-test.js `
    --from-file=k6-card-service-load-test.js=card-service/scripts/k6-card-service-load-test.js | Out-Null

$k6Runs = [System.Collections.Generic.List[object]]::new()

function Run-K6InCluster {
    param(
        [string]$ServiceName,
        [string]$ScriptFile,
        [hashtable]$EnvVars
    )
    $podName = "k6-$ServiceName"
    $logTxt = "$EvidenceDir/k6-${ServiceName}-output.txt"
    $summaryJson = "$EvidenceDir/k6-${ServiceName}-summary.json"

    kubectl delete pod $podName -n $Namespace --ignore-not-found --wait=true | Out-Null

    $envEntries = [System.Collections.Generic.List[string]]::new()
    $envEntries.Add("        - name: TARGET_RPS`n          value: `"$TargetRps`"")
    $envEntries.Add("        - name: P95_MS`n          value: `"150`"")
    $envEntries.Add("        - name: P99_MS`n          value: `"250`"")
    $envEntries.Add("        - name: STAGE_WARMUP`n          value: `"5s`"")
    $envEntries.Add("        - name: STAGE_RAMP`n          value: `"10s`"")
    $envEntries.Add("        - name: STAGE_SUSTAIN`n          value: `"20s`"")
    $envEntries.Add("        - name: STAGE_BURST`n          value: `"10s`"")
    $envEntries.Add("        - name: STAGE_DOWN`n          value: `"5s`"")
    foreach ($k in $EnvVars.Keys) {
        $v = $EnvVars[$k]
        $envEntries.Add("        - name: $k`n          value: `"$v`"")
    }
    $envBlock = $envEntries -join "`n"

    $podYaml = @"
apiVersion: v1
kind: Pod
metadata:
  name: $podName
  namespace: $Namespace
spec:
  restartPolicy: Never
  containers:
    - name: k6
      image: grafana/k6:latest
      imagePullPolicy: IfNotPresent
      command: ["/bin/sh", "-c"]
      args:
        - |
          k6 run --summary-trend-stats="avg,min,med,max,p(90),p(95),p(99)" --summary-export=/tmp/summary.json /scripts/$ScriptFile
          EXIT_CODE=`$?
          echo "===SUMMARY_JSON_START==="
          cat /tmp/summary.json
          echo ""
          echo "===SUMMARY_JSON_END==="
          exit `$EXIT_CODE
      env:
$envBlock
      volumeMounts:
        - name: scripts
          mountPath: /scripts
  volumes:
    - name: scripts
      configMap:
        name: k6-scripts
"@

    $podYamlPath = "$EvidenceDir/pod-$podName.yaml"
    $podYaml | Set-Content -Path $podYamlPath -Encoding UTF8
    kubectl apply -f $podYamlPath | Out-Null

    Write-Host "`n=== Running in-cluster Grafana k6 Pod ($podName) against $ServiceName ($TargetRps RPS, burst $([math]::Floor($TargetRps * 1.2)) RPS) ==="
    for ($w = 0; $w -lt 90; $w++) {
        $phase = (kubectl get pod $podName -n $Namespace -o jsonpath='{.status.phase}' 2>$null)
        if ($phase -eq "Succeeded" -or $phase -eq "Failed") { break }
        Start-Sleep -Seconds 2
    }

    $logs = kubectl logs $podName -n $Namespace | Out-String
    $logs | Set-Content -Path $logTxt -Encoding UTF8

    $phase = (kubectl get pod $podName -n $Namespace -o jsonpath='{.status.phase}')
    $exitCode = if ($phase -eq "Succeeded") { 0 } else { 99 }

    if ($logs -match "(?s)===SUMMARY_JSON_START===\s*(.*?)\s*===SUMMARY_JSON_END===") {
        $jsonRaw = $Matches[1]
        $jsonRaw | Set-Content -Path $summaryJson -Encoding UTF8
        $s = $jsonRaw | ConvertFrom-Json
        $m = $s.metrics
        $reqs = $m.http_reqs.count
        $rps  = [math]::Round($m.http_reqs.rate, 2)
        $avg  = [math]::Round($m.http_req_duration.avg, 2)
        $med  = [math]::Round($m.http_req_duration.med, 2)
        $p90  = [math]::Round($m.http_req_duration.'p(90)', 2)
        $p95  = [math]::Round($m.http_req_duration.'p(95)', 2)
        $rawP99 = $m.http_req_duration.'p(99)'
        $p99  = if ($null -ne $rawP99) { [math]::Round($rawP99, 2) } else { 0 }
        $max  = [math]::Round($m.http_req_duration.max, 2)
        $failRate = [math]::Round(($m.http_req_failed.value) * 100, 4)

        $k6Runs.Add([ordered]@{
            service = $ServiceName
            exitCode = $exitCode
            requests = $reqs
            achievedRps = $rps
            avgMs = $avg
            medMs = $med
            p90Ms = $p90
            p95Ms = $p95
            p99Ms = $p99
            maxMs = $max
            errorRatePct = $failRate
            passedThresholds = ($exitCode -eq 0)
        })
        Write-Host "[$ServiceName] Phase=$phase Reqs=$reqs RPS=$rps Avg=${avg}ms P95=${p95}ms P99=${p99}ms Fail=${failRate}%"
    } else {
        throw "Could not extract summary JSON from $podName logs:`n$logs"
    }

    kubectl delete pod $podName -n $Namespace --ignore-not-found | Out-Null
    Remove-Item $podYamlPath -Force -ErrorAction SilentlyContinue
}

Run-K6InCluster "account-service" "k6-account-service-load-test.js" @{
    BASE_URL = "http://account-service.banking-platform.svc.cluster.local:8081"
    ACCOUNT_NUMBERS = $accountPoolCsv
    WRITE_RATIO = "0.20"
}

Run-K6InCluster "loan-service" "k6-loan-service-load-test.js" @{
    BASE_URL = "http://loan-service.banking-platform.svc.cluster.local:8082"
    LOAN_NUMBERS = $loanPoolCsv
    ACCOUNT_PAIRS = $pairPoolCsv
    ENABLE_WRITE = "true"
    WRITE_RATIO = "0.15"
}

Run-K6InCluster "card-service" "k6-card-service-load-test.js" @{
    BASE_URL = "http://card-service.banking-platform.svc.cluster.local:8083"
    CARD_IDS = $cardPoolCsv
    ACCOUNT_NUMBERS = $accountPoolCsv
    CARD_PIN = "4321"
    WRITE_RATIO = "0.20"
}

$traceEvidence = kubectl logs -l app=loan-service -n $Namespace --tail=15 | Out-String
$traceEvidence | Set-Content -Path "$EvidenceDir/k6-pod-trace-sample.txt" -Encoding UTF8

$acctReplicas = (kubectl get deployment account-service -n $Namespace -o jsonpath='{.status.readyReplicas}')
$loanReplicas = (kubectl get deployment loan-service -n $Namespace -o jsonpath='{.status.readyReplicas}')
$cardReplicas = (kubectl get deployment card-service -n $Namespace -o jsonpath='{.status.readyReplicas}')

$report = [System.Collections.Generic.List[string]]::new()
$report.Add("# Grafana k6 Kubernetes Load Test & SLA Certification Report")
$report.Add("")
$report.Add("- **Executed At (UTC)**: ``$((Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ'))``")
$report.Add("- **Target**: In-Cluster Kubernetes Services (``banking-platform`` namespace, ``ClusterIP`` load-balancing across ``account-service=$acctReplicas``, ``loan-service=$loanReplicas``, ``card-service=$cardReplicas`` ready replicas)")
$report.Add("- **Load Profile**: ``ramping-arrival-rate`` -> ``$TargetRps RPS`` sustained (``$([math]::Floor($TargetRps * 1.2)) RPS`` burst) across 50s per service, rotating across $PoolSize seeded records")
$report.Add("- **SLA Thresholds**: ``P95 < 150 ms`` | ``P99 < 250 ms`` | ``Error Rate < 0.1%`` | ``Zero HTTP 529``")
$report.Add("")
$report.Add("## 1. Observed k6 Results Summary")
$report.Add("")
$report.Add("| Service | Total Reqs | Achieved RPS | Avg (ms) | Med (ms) | P90 (ms) | P95 (ms) | P99 (ms) | Max (ms) | Fail Rate | Thresholds |")
$report.Add("| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |")
foreach ($r in $k6Runs) {
    $badge = if ($r.passedThresholds) { "PASS" } else { "THRESHOLD_EXCEEDED (exit $($r.exitCode))" }
    $report.Add("| ``$($r.service)`` | $($r.requests) | $($r.achievedRps) | $($r.avgMs) | $($r.medMs) | $($r.p90Ms) | $($r.p95Ms) | $($r.p99Ms) | $($r.maxMs) | $($r.errorRatePct)% | **$badge** |")
}
$report.Add("")
$report.Add("## 2. Evidence Artifacts")
$report.Add("- [k6-account-service-summary.json](k6-account-service-summary.json) / [k6-account-service-output.txt](k6-account-service-output.txt)")
$report.Add("- [k6-loan-service-summary.json](k6-loan-service-summary.json) / [k6-loan-service-output.txt](k6-loan-service-output.txt)")
$report.Add("- [k6-card-service-summary.json](k6-card-service-summary.json) / [k6-card-service-output.txt](k6-card-service-output.txt)")
$report.Add("- [k6-pod-trace-sample.txt](k6-pod-trace-sample.txt)")
$report | Set-Content -Path "$EvidenceDir/K6_LOAD_TEST_REPORT.md" -Encoding UTF8

$failedRuns = @($k6Runs | Where-Object { -not $_.passedThresholds })
if ($failedRuns.Count -gt 0) {
    Write-Warning "Some k6 runs exceeded SLA thresholds. Inspect $EvidenceDir/K6_LOAD_TEST_REPORT.md"
    exit 2
}
Write-Host "`nALL 3 IN-CLUSTER K6 LOAD TEST RUNS PASSED ALL SLA THRESHOLDS!"
