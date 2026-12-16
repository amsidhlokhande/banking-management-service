param(
    [string]$Namespace = "banking-platform",
    [string]$EvidenceDir = "docs/e2e-test-evidence"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $EvidenceDir | Out-Null

$suffix = Get-Random -Minimum 1000 -Maximum 9999
$ts = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
$results = [System.Collections.Generic.List[object]]::new()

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
    throw "Endpoint did not become ready in time: $Url"
}

function Invoke-ApiTest {
    param(
        [string]$Id,
        [string]$Service,
        [string]$Description,
        [string]$Method,
        [string]$Url,
        [object]$Body = $null,
        [int]$ExpectedStatus = 200,
        [string]$CorrelationId = "e2e-$Id-$suffix"
    )
    $headers = @{
        "Accept" = "application/json"
        "X-Correlation-Id" = $CorrelationId
    }
    $jsonBody = $null
    if ($null -ne $Body) {
        $jsonBody = ($Body | ConvertTo-Json -Depth 10)
        $headers["Content-Type"] = "application/json"
    }

    $statusCode = 0
    $respHeaders = @{}
    $rawContent = ""
    $parsedJson = $null

    try {
        if ($null -ne $jsonBody) {
            $resp = Invoke-WebRequest -Uri $Url -Method $Method -Headers $headers -Body $jsonBody -UseBasicParsing -TimeoutSec 15
        } else {
            $resp = Invoke-WebRequest -Uri $Url -Method $Method -Headers $headers -UseBasicParsing -TimeoutSec 15
        }
        $statusCode = [int]$resp.StatusCode
        $rawContent = $resp.Content
        foreach ($k in $resp.Headers.Keys) { $respHeaders[$k] = ($resp.Headers[$k] -join ",") }
    } catch {
        $exResp = $_.Exception.Response
        if ($null -ne $exResp) {
            $statusCode = [int]$exResp.StatusCode
            $reader = New-Object System.IO.StreamReader($exResp.GetResponseStream())
            $rawContent = $reader.ReadToEnd()
            foreach ($k in $exResp.Headers.AllKeys) { $respHeaders[$k] = $exResp.Headers[$k] }
        } else {
            throw
        }
    }

    try { $parsedJson = $rawContent | ConvertFrom-Json } catch { $parsedJson = $rawContent }

    $passed = ($statusCode -eq $ExpectedStatus)
    $corrEcho = $respHeaders["X-Correlation-Id"]
    $traceEcho = $respHeaders["X-Trace-Id"]

    $entry = [ordered]@{
        id = $Id
        service = $Service
        description = $Description
        method = $Method
        url = $Url
        expectedStatus = $ExpectedStatus
        actualStatus = $statusCode
        passed = $passed
        requestCorrelationId = $CorrelationId
        responseCorrelationId = $corrEcho
        responseTraceId = $traceEcho
        requestPayload = $Body
        responsePayload = $parsedJson
    }
    $results.Add($entry)

    if (-not $passed) {
        throw "Test $Id FAILED: expected $ExpectedStatus, got $statusCode. Body: $rawContent"
    }
    Write-Host "[PASS] $Id ($Service) -> $Method $Url [$statusCode] corrId=$corrEcho traceId=$traceEcho"
    return $parsedJson
}

function Wait-Condition {
    param([scriptblock]$Check, [int]$MaxAttempts = 20, [int]$DelaySec = 1)
    for ($i = 0; $i -lt $MaxAttempts; $i++) {
        $val = & $Check
        if ($val) { return $true }
        Start-Sleep -Seconds $DelaySec
    }
    return $false
}

$pfAccount = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/account-service", "18081:8081") -PassThru -WindowStyle Hidden
$pfLoan    = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/loan-service",    "18082:8082") -PassThru -WindowStyle Hidden
$pfCard    = Start-Process -FilePath "kubectl" -ArgumentList @("port-forward", "-n", $Namespace, "svc/card-service",    "18083:8083") -PassThru -WindowStyle Hidden

try {
    Wait-HttpReady "http://localhost:18081/actuator/health/readiness"
    Wait-HttpReady "http://localhost:18082/actuator/health/readiness"
    Wait-HttpReady "http://localhost:18083/actuator/health/readiness"

    # 1. Probes & OpenAPI/Scalar
    Invoke-ApiTest "T01" "account-service" "Readiness probe" "GET" "http://localhost:18081/actuator/health/readiness" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T02" "loan-service"    "Readiness probe" "GET" "http://localhost:18082/actuator/health/readiness" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T03" "card-service"    "Readiness probe" "GET" "http://localhost:18083/actuator/health/readiness" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T04" "account-service" "OpenAPI spec available" "GET" "http://localhost:18081/v3/api-docs" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T05" "loan-service"    "Scalar UI available"    "GET" "http://localhost:18082/scalar"      -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T06" "card-service"    "Scalar UI available"    "GET" "http://localhost:18083/scalar"      -ExpectedStatus 200 | Out-Null

    # 2. Account Service: Savings & Current Creation + KYC Update + Txns
    $panSav = "ABCPV${suffix}F"
    $panCur = "XYZCV${suffix}M"
    $aadSav = "91234567$suffix"
    $aadCur = "92234567$suffix"

    $savResp = Invoke-ApiTest "T07" "account-service" "Create SAVINGS account with full KYC" "POST" "http://localhost:18081/api/v1/accounts" @{
        accountType = "SAVINGS"
        customerId = "CUST-SAV-$suffix"
        fullName = "Aarav Sharma"
        email = "aarav.sharma.$suffix@example.com"
        phone = "+91987654$suffix"
        dateOfBirth = "1994-05-12"
        panNumber = $panSav
        aadhaarNumber = $aadSav
        address = "101 MG Road, Bengaluru"
        initialDeposit = 25000.00
        currency = "INR"
        autoVerifyKyc = $true
    } -ExpectedStatus 201
    $savingsAcc = $savResp.data.accountNumber
    $savCustomerId = $savResp.data.customerId

    $curResp = Invoke-ApiTest "T08" "account-service" "Create CURRENT account with full KYC" "POST" "http://localhost:18081/api/v1/accounts" @{
        accountType = "CURRENT"
        customerId = "CUST-CUR-$suffix"
        fullName = "Meera Tech Solutions"
        email = "meera.tech.$suffix@example.com"
        phone = "+91981122$suffix"
        dateOfBirth = "1990-08-20"
        panNumber = $panCur
        aadhaarNumber = $aadCur
        address = "42 Cyber Park, Pune"
        initialDeposit = 75000.00
        currency = "INR"
        autoVerifyKyc = $true
    } -ExpectedStatus 201
    $currentAcc = $curResp.data.accountNumber
    $curCustomerId = $curResp.data.customerId

    Invoke-ApiTest "T09" "account-service" "Update KYC details on Savings account" "PUT" "http://localhost:18081/api/v1/accounts/$savingsAcc/kyc" @{
        email = "aarav.updated.$suffix@example.com"
        phone = "+91987655$suffix"
        address = "202 Indiranagar, Bengaluru"
        kycStatus = "VERIFIED"
    } -ExpectedStatus 200 | Out-Null

    Invoke-ApiTest "T09B" "account-service" "Verify KYC on Current account" "PUT" "http://localhost:18081/api/v1/accounts/$currentAcc/kyc" @{
        email = "meera.tech.$suffix@example.com"
        phone = "+91981122$suffix"
        address = "42 Cyber Park, Pune"
        kycStatus = "VERIFIED"
    } -ExpectedStatus 200 | Out-Null

    $depResp = Invoke-ApiTest "T10" "account-service" "Deposit 15000 into Savings account" "POST" "http://localhost:18081/api/v1/accounts/$savingsAcc/transactions" @{
        txnType = "CREDIT"
        amount = 15000.00
        channel = "API"
        description = "Salary credit"
        transactionRef = "SAL-$suffix"
    } -ExpectedStatus 201
    if ([decimal]$depResp.data.balanceAfter -ne 40000.00) { throw "Expected balanceAfter 40000.00 after deposit, got $($depResp.data.balanceAfter)" }

    $wdResp = Invoke-ApiTest "T11" "account-service" "Withdraw 5000 from Savings account" "POST" "http://localhost:18081/api/v1/accounts/$savingsAcc/transactions" @{
        txnType = "DEBIT"
        amount = 5000.00
        channel = "API"
        description = "ATM cash withdrawal"
        transactionRef = "ATM-$suffix"
    } -ExpectedStatus 201
    if ([decimal]$wdResp.data.balanceAfter -ne 35000.00) { throw "Expected balanceAfter 35000.00 after withdrawal, got $($wdResp.data.balanceAfter)" }

    Invoke-ApiTest "T12" "account-service" "Get Savings account details with parallel txn enrichment" "GET" "http://localhost:18081/api/v1/accounts/$savingsAcc" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T13" "account-service" "List paginated accounts" "GET" "http://localhost:18081/api/v1/accounts?page=0&size=10" -ExpectedStatus 200 | Out-Null
    $valResp = Invoke-ApiTest "T14" "account-service" "Inter-service validation contract" "GET" "http://localhost:18081/api/v1/accounts/$savingsAcc/validation" -ExpectedStatus 200
    if (-not $valResp.data.eligibleForLoan -or -not $valResp.data.eligibleForCard) { throw "Expected eligibleForLoan & eligibleForCard true" }

    # Negative 8-key error response test
    $err404 = Invoke-ApiTest "T15" "account-service" "Verify 8-key CommonErrorResponse on 404" "GET" "http://localhost:18081/api/v1/accounts/ACC-NONEXISTENT-$suffix" -ExpectedStatus 404
    foreach ($key in @("timestamp","status","error","errorCode","message","service","path","correlationId")) {
        if (-not $err404.PSObject.Properties[$key]) { throw "Missing CommonErrorResponse key: $key" }
    }

    # 3. Loan Service: Personal, Home, Car + Sync RestClient + Async Kafka loan.events.v1 -> account-service
    $pLoanResp = Invoke-ApiTest "T16" "loan-service" "Apply PERSONAL loan (calls account-service RestClient)" "POST" "http://localhost:18082/api/v1/loans/apply" @{
        accountNumber = $savingsAcc
        customerId = $savCustomerId
        loanType = "PERSONAL"
        principalAmount = 100000.00
        tenureMonths = 24
    } -ExpectedStatus 201
    $personalLoan = $pLoanResp.data.loanNumber

    $hLoanResp = Invoke-ApiTest "T17" "loan-service" "Apply HOME loan with property collateral" "POST" "http://localhost:18082/api/v1/loans/apply" @{
        accountNumber = $currentAcc
        customerId = $curCustomerId
        loanType = "HOME"
        principalAmount = 2500000.00
        tenureMonths = 120
        collateralReference = "PROP-PUNE-$suffix"
    } -ExpectedStatus 201

    $cLoanResp = Invoke-ApiTest "T18" "loan-service" "Apply CAR loan with vehicle collateral" "POST" "http://localhost:18082/api/v1/loans/apply" @{
        accountNumber = $savingsAcc
        customerId = $savCustomerId
        loanType = "CAR"
        principalAmount = 600000.00
        tenureMonths = 48
        collateralReference = "KA01AB$suffix"
    } -ExpectedStatus 201
    $carLoan = $cLoanResp.data.loanNumber

    Invoke-ApiTest "T19" "loan-service" "Disburse PERSONAL loan (emits LOAN_DISBURSED to Kafka)" "POST" "http://localhost:18082/api/v1/loans/$personalLoan/disburse" -ExpectedStatus 200 | Out-Null

    # Verify async Kafka credit in account-service (35000 + 100000 = 135000)
    $credited = Wait-Condition {
        $acc = Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$savingsAcc" -Method Get
        return ([decimal]$acc.data.balance -eq 135000.00)
    }
    if (-not $credited) { throw "Kafka LOAN_DISBURSED did not credit savings account balance to 135000.00 within timeout" }
    Invoke-ApiTest "T20" "account-service" "Verify Savings account credited via Kafka LOAN_DISBURSED (balance=135000.00)" "GET" "http://localhost:18081/api/v1/accounts/$savingsAcc" -ExpectedStatus 200 | Out-Null

    Invoke-ApiTest "T21" "loan-service" "Repay 1st EMI on Personal loan" "POST" "http://localhost:18082/api/v1/loans/$personalLoan/repay-emi" @{
        paymentChannel = "AUTO_DEBIT"
        remarks = "EMI1-$suffix"
    } -ExpectedStatus 200 | Out-Null
    $pCheck = Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/$personalLoan" -Method Get
    if ($pCheck.data.remainingEmis -ne 23) { throw "Expected remainingEmis=23, got $($pCheck.data.remainingEmis)" }

    Invoke-ApiTest "T22" "loan-service" "Disburse CAR loan" "POST" "http://localhost:18082/api/v1/loans/$carLoan/disburse" -ExpectedStatus 200 | Out-Null
    $credited2 = Wait-Condition {
        $acc = Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$savingsAcc" -Method Get
        return ([decimal]$acc.data.balance -eq 735000.00)
    }
    if (-not $credited2) { throw "Kafka LOAN_DISBURSED for Car loan did not credit balance to 735000.00" }

    Invoke-ApiTest "T23" "loan-service" "Foreclose CAR loan early" "POST" "http://localhost:18082/api/v1/loans/$carLoan/foreclose" -ExpectedStatus 200 | Out-Null
    $cCheck = Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/$carLoan" -Method Get
    if ($cCheck.data.status -ne "CLOSED") { throw "Expected CLOSED status after foreclosure, got $($cCheck.data.status)" }

    Invoke-ApiTest "T24" "loan-service" "Get Personal loan details & repayments" "GET" "http://localhost:18082/api/v1/loans/$personalLoan" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T25" "loan-service" "List loans by account" "GET" "http://localhost:18082/api/v1/loans/account/$savingsAcc" -ExpectedStatus 200 | Out-Null

    # 4. Card Service: Debit & Credit + Sync RestClient + Async Kafka card.events.v1 -> account-service
    $debitCardResp = Invoke-ApiTest "T26" "card-service" "Issue DEBIT card (calls account-service RestClient)" "POST" "http://localhost:18083/api/v1/cards/issue" @{
        accountNumber = $savingsAcc
        cardType = "DEBIT"
        cardNetwork = "VISA"
        requestedDailyLimit = 40000.00
    } -ExpectedStatus 201
    $debitCardId = $debitCardResp.data.id

    $creditCardResp = Invoke-ApiTest "T27" "card-service" "Issue CREDIT card" "POST" "http://localhost:18083/api/v1/cards/issue" @{
        accountNumber = $savingsAcc
        cardType = "CREDIT"
        cardNetwork = "MASTERCARD"
        requestedDailyLimit = 100000.00
        requestedCreditLimit = 250000.00
    } -ExpectedStatus 201
    $creditCardId = $creditCardResp.data.id

    Invoke-ApiTest "T28" "card-service" "Activate DEBIT card & set PIN" "POST" "http://localhost:18083/api/v1/cards/$debitCardId/activate" @{ pin = "4321" } -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T29" "card-service" "Activate CREDIT card & set PIN" "POST" "http://localhost:18083/api/v1/cards/$creditCardId/activate" @{ pin = "9876" } -ExpectedStatus 200 | Out-Null

    Invoke-ApiTest "T30" "card-service" "Update DEBIT card daily limit" "PATCH" "http://localhost:18083/api/v1/cards/$debitCardId/limits" @{
        dailyLimit = 60000.00
    } -ExpectedStatus 200 | Out-Null

    Invoke-ApiTest "T31" "card-service" "Authorize DEBIT card txn 2500.00 (emits CARD_TXN_AUTHORIZED)" "POST" "http://localhost:18083/api/v1/cards/$debitCardId/authorize" @{
        amount = 2500.00
        merchantName = "Amazon India"
        pin = "4321"
    } -ExpectedStatus 200 | Out-Null

    # Verify async Kafka debit in account-service (735000 - 2500 = 732500)
    $debited = Wait-Condition {
        $acc = Invoke-RestMethod -Uri "http://localhost:18081/api/v1/accounts/$savingsAcc" -Method Get
        return ([decimal]$acc.data.balance -eq 732500.00)
    }
    if (-not $debited) { throw "Kafka CARD_TXN_AUTHORIZED did not debit savings account balance to 732500.00 within timeout" }
    Invoke-ApiTest "T32" "account-service" "Verify Savings account debited via Kafka CARD_TXN_AUTHORIZED (balance=732500.00)" "GET" "http://localhost:18081/api/v1/accounts/$savingsAcc" -ExpectedStatus 200 | Out-Null

    Invoke-ApiTest "T33" "card-service" "Authorize CREDIT card txn 5000.00" "POST" "http://localhost:18083/api/v1/cards/$creditCardId/authorize" @{
        amount = 5000.00
        merchantName = "Apple Store"
        pin = "9876"
    } -ExpectedStatus 200 | Out-Null
    $ccCheck = Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/$creditCardId" -Method Get
    if ([decimal]$ccCheck.data.card.availableCredit -ne 245000.00) { throw "Expected availableCredit 245000.00, got $($ccCheck.data.card.availableCredit)" }

    Invoke-ApiTest "T34" "card-service" "Freeze CREDIT card temporarily" "PATCH" "http://localhost:18083/api/v1/cards/$creditCardId/status" @{
        status = "FROZEN"
        reason = "Customer travel lock"
    } -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T35" "card-service" "Unblock CREDIT card back to ACTIVE" "PATCH" "http://localhost:18083/api/v1/cards/$creditCardId/status" @{
        status = "ACTIVE"
        reason = "Returned from travel"
    } -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T36" "card-service" "Get DEBIT card details & txns" "GET" "http://localhost:18083/api/v1/cards/$debitCardId" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T37" "card-service" "List cards by account" "GET" "http://localhost:18083/api/v1/cards/account/$savingsAcc" -ExpectedStatus 200 | Out-Null

    # 5. Dormancy Ripple via Kafka account.events.v1 -> card-service & loan-service
    Invoke-ApiTest "T38" "account-service" "Mark Savings account DORMANT (emits ACCOUNT_STATUS_CHANGED)" "PATCH" "http://localhost:18081/api/v1/accounts/$savingsAcc/dormancy" @{
        targetStatus = "DORMANT"
        reason = "No activity audit sweep"
    } -ExpectedStatus 200 | Out-Null

    $cardFrozen = Wait-Condition {
        $c = Invoke-RestMethod -Uri "http://localhost:18083/api/v1/cards/$debitCardId" -Method Get
        return ($c.data.card.status -eq "FROZEN")
    }
    if (-not $cardFrozen) { throw "DEBIT card did not auto-freeze when account became DORMANT via Kafka" }
    Invoke-ApiTest "T39" "card-service" "Verify DEBIT card auto-FROZEN via Kafka account.events.v1" "GET" "http://localhost:18083/api/v1/cards/$debitCardId" -ExpectedStatus 200 | Out-Null

    $loanAlerted = Wait-Condition {
        $l = Invoke-RestMethod -Uri "http://localhost:18082/api/v1/loans/$personalLoan" -Method Get
        return ($l.data.accountWatchStatus -eq "ACCOUNT_DORMANT_ALERT")
    }
    if (-not $loanAlerted) { throw "Personal loan did not get ACCOUNT_DORMANT_ALERT when account became DORMANT via Kafka" }
    Invoke-ApiTest "T40" "loan-service" "Verify loan flagged ACCOUNT_DORMANT_ALERT via Kafka account.events.v1" "GET" "http://localhost:18082/api/v1/loans/$personalLoan" -ExpectedStatus 200 | Out-Null

    # Negative check: applying loan on DORMANT account must fail with 422
    Invoke-ApiTest "T41" "loan-service" "Reject loan application on DORMANT account (422)" "POST" "http://localhost:18082/api/v1/loans/apply" @{
        accountNumber = $savingsAcc
        customerId = $savCustomerId
        loanType = "PERSONAL"
        principalAmount = 50000.00
        tenureMonths = 12
    } -ExpectedStatus 422 | Out-Null

    Invoke-ApiTest "T42" "account-service" "Run dormancy sweep endpoint" "POST" "http://localhost:18081/api/v1/accounts/dormancy/sweep?inactiveDays=180" -ExpectedStatus 200 | Out-Null
    Invoke-ApiTest "T43" "account-service" "Reactivate Savings account from DORMANT to ACTIVE" "PATCH" "http://localhost:18081/api/v1/accounts/$savingsAcc/dormancy" @{
        targetStatus = "ACTIVE"
        reason = "Customer KYC re-verified"
    } -ExpectedStatus 200 | Out-Null

    # Capture cluster & DB evidence
    $k8sSummary = kubectl get nodes,pods,svc,hpa -n $Namespace -o wide | Out-String
    $dbVerify = kubectl exec statefulset/mysql -n $Namespace -- mysql -uroot -pbanking-k8s-root -e "SELECT 'account_db.bank_accounts' AS table_name, COUNT(*) AS row_count FROM account_db.bank_accounts UNION ALL SELECT 'account_db.customer_kyc', COUNT(*) FROM account_db.customer_kyc UNION ALL SELECT 'account_db.account_transactions', COUNT(*) FROM account_db.account_transactions UNION ALL SELECT 'loan_db.loan_application', COUNT(*) FROM loan_db.loan_application UNION ALL SELECT 'loan_db.loan_repayment', COUNT(*) FROM loan_db.loan_repayment UNION ALL SELECT 'card_db.bank_cards', COUNT(*) FROM card_db.bank_cards UNION ALL SELECT 'card_db.card_transactions', COUNT(*) FROM card_db.card_transactions;" | Out-String
    $accLogs = kubectl logs deployment/account-service -n $Namespace --tail=25 | Out-String
    $loanLogs = kubectl logs deployment/loan-service -n $Namespace --tail=25 | Out-String
    $cardLogs = kubectl logs deployment/card-service -n $Namespace --tail=25 | Out-String

    $results | ConvertTo-Json -Depth 12 | Set-Content -Path "$EvidenceDir/e2e-api-results.json" -Encoding UTF8
    $k8sSummary | Set-Content -Path "$EvidenceDir/k8s-cluster-state.txt" -Encoding UTF8
    $dbVerify | Set-Content -Path "$EvidenceDir/mysql-row-counts.txt" -Encoding UTF8
    "=== ACCOUNT SERVICE LOGS ===`n$accLogs`n=== LOAN SERVICE LOGS ===`n$loanLogs`n=== CARD SERVICE LOGS ===`n$cardLogs" | Set-Content -Path "$EvidenceDir/pod-json-logs.txt" -Encoding UTF8

    $reportLines = [System.Collections.Generic.List[string]]::new()
    $reportLines.Add("# End-to-End Kubernetes Verification & Evidence Report")
    $reportLines.Add("")
    $reportLines.Add("- **Executed At (UTC)**: ``$ts``")
    $reportLines.Add("- **Kubernetes Namespace**: ``$Namespace`` (3-node Docker Desktop cluster)")
    $reportLines.Add("- **Total E2E Scenarios Executed**: **$($results.Count)** (All Passed: **$(($results | Where-Object { $_.passed }).Count) / $($results.Count)**)")
    $reportLines.Add("- **Sample Savings Account**: ``$savingsAcc`` | **Current Account**: ``$currentAcc`` | **Personal Loan**: ``$personalLoan`` | **Car Loan**: ``$carLoan`` | **Debit Card ID**: ``$debitCardId`` | **Credit Card ID**: ``$creditCardId``")
    $reportLines.Add("")
    $reportLines.Add("## 1. E2E API & Kafka Verification Matrix")
    $reportLines.Add("")
    $reportLines.Add("| # | Service | Scenario | Method & Path | Status | Correlation ID | Trace ID |")
    $reportLines.Add("| :--- | :--- | :--- | :--- | :---: | :--- | :--- |")
    foreach ($r in $results) {
        $shortPath = $r.url -replace "http://localhost:\d+", ""
        $reportLines.Add("| $($r.id) | ``$($r.service)`` | $($r.description) | ``$($r.method) $shortPath`` | **$($r.actualStatus)** | ``$($r.responseCorrelationId)`` | ``$($r.responseTraceId)`` |")
    }
    $reportLines.Add("")
    $reportLines.Add("## 2. Kubernetes Cluster State (``k8s-cluster-state.txt``)")
    $reportLines.Add('```text')
    $reportLines.Add($k8sSummary.Trim())
    $reportLines.Add('```')
    $reportLines.Add("")
    $reportLines.Add("## 3. MySQL Persistence Verification (``mysql-row-counts.txt``)")
    $reportLines.Add('```text')
    $reportLines.Add($dbVerify.Trim())
    $reportLines.Add('```')
    $reportLines.Add("")
    $reportLines.Add("## 4. Raw Artifacts")
    $reportLines.Add("- Full JSON request/response payloads: [e2e-api-results.json](e2e-api-results.json)")
    $reportLines.Add("- PII-masked structured JSON pod logs: [pod-json-logs.txt](pod-json-logs.txt)")
    $reportLines | Set-Content -Path "$EvidenceDir/E2E_TEST_REPORT.md" -Encoding UTF8

    Write-Host "`nALL $($results.Count) END-TO-END TESTS PASSED! Evidence saved to $EvidenceDir/"
} finally {
    foreach ($p in @($pfAccount, $pfLoan, $pfCard)) {
        if ($p -and -not $p.HasExited) {
            Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue
        }
    }
}
