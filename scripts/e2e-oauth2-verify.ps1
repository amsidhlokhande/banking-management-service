param(
    [string]$BaseUrl = "https://api.banking.com/banking",
    [string]$ReportPath = "docs/e2e-test-evidence/oauth2-e2e-report.json"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $ReportPath) | Out-Null

$certArg = @()
if (Test-Path "$env:TEMP\api-gateway.cer") {
    $certArg = @("--cacert", "$env:TEMP\api-gateway.cer")
} elseif (Test-Path "$env:TEMP\api-gateway.pem") {
    $certArg = @("--cacert", "$env:TEMP\api-gateway.pem")
} else {
    $certArg = @("-k")
}

$results = [System.Collections.Generic.List[object]]::new()

function Invoke-Api {
    param(
        [string]$Id,
        [string]$Method,
        [string]$Path,
        [int]$ExpectedStatus,
        [string]$Token = "",
        [string]$Body = "",
        [string]$Description = ""
    )
    $url = "$BaseUrl$Path"
    $tmpBody = [System.IO.Path]::GetTempFileName()
    $argsList = @("-s", "-o", $tmpBody, "-w", "%{http_code}") + $certArg + @("-X", $Method, $url, "-H", "X-Correlation-Id: e2e-$Id")
    if ($Token) {
        $argsList += @("-H", "Authorization: Bearer $Token")
    }
    $tmpPayload = $null
    if ($Body) {
        $tmpPayload = [System.IO.Path]::GetTempFileName()
        [System.IO.File]::WriteAllText($tmpPayload, $Body, [System.Text.UTF8Encoding]::new($false))
        $argsList += @("-H", "Content-Type: application/json", "--data-binary", "@$tmpPayload")
    }

    $rawStatus = & curl.exe @argsList
    $status = [int]$rawStatus.Trim()
    $respText = if (Test-Path $tmpBody) { Get-Content -Raw -Path $tmpBody } else { "" }
    Remove-Item -Force -ErrorAction SilentlyContinue $tmpBody
    if ($tmpPayload) { Remove-Item -Force -ErrorAction SilentlyContinue $tmpPayload }

    $passed = ($status -eq $ExpectedStatus)
    $record = [ordered]@{
        id          = $Id
        method      = $Method
        path        = $Path
        expected    = $ExpectedStatus
        actual      = $status
        passed      = $passed
        description = $Description
    }
    $results.Add($record)
    $tag = if ($passed) { "PASS" } else { "FAIL" }
    Write-Host "[$tag] $Id | $Method $Path -> HTTP $status (expected $ExpectedStatus) | $Description"
    if (-not $passed) {
        Write-Host "  Response body: $respText"
        throw "Step $Id failed: expected $ExpectedStatus, got $status"
    }

    $json = $null
    if ($respText) {
        try { $json = $respText | ConvertFrom-Json } catch {}
    }
    return [pscustomobject]@{ Status = $status; Text = $respText; Json = $json }
}

# 1. Public OIDC Discovery, JWKS, and Scalar/OpenAPI docs
Invoke-Api "01-OIDC" "GET" "/.well-known/openid-configuration" 200 "" "" "OIDC discovery document" | Out-Null
$jwksResp = Invoke-Api "02-JWKS" "GET" "/oauth2/jwks" 200 "" "" "Public RSA JWK Set"
if ($jwksResp.Json.keys.Count -lt 1) { throw "Expected at least 1 RSA key in JWKS" }
Invoke-Api "03-DOCS-ACCT" "GET" "/docs/account-service/v3/api-docs" 200 "" "" "Public OpenAPI spec via gateway" | Out-Null

# 2. Gateway Edge Authentication (401 without token or with malformed JWT)
$u1 = Invoke-Api "04-NOAUTH-ACCT" "GET" "/api/v1/accounts" 401 "" "" "Reject unauthenticated account list at gateway"
if ($u1.Json.errorCode -ne "ERR_UNAUTHORIZED") { throw "Expected ERR_UNAUTHORIZED, got $($u1.Json.errorCode)" }
Invoke-Api "05-BADJWT-LOAN" "GET" "/api/v1/loans/LN-0000" 401 "invalid.jwt.token" "" "Reject invalid JWT at gateway" | Out-Null
Invoke-Api "06-NOAUTH-CARD" "GET" "/api/v1/cards/1" 401 "" "" "Reject unauthenticated card read at gateway" | Out-Null

# 3. OAuth 2.0 Password Login + Refresh Rotation + Reuse Protection + S2S Client Credentials
$tellerLoginBody = '{"grant_type":"password","client_id":"banking-portal-client","client_secret":"banking-portal-secret","username":"teller1","password":"BankTeller@123","scope":"openid banking.read banking.write"}'
$t1 = Invoke-Api "07-LOGIN-TELLER" "POST" "/oauth2/token" 200 "" $tellerLoginBody "Teller password login"
$tellerAccess1 = $t1.Json.access_token
$tellerRefresh1 = $t1.Json.refresh_token

$userInfo = Invoke-Api "08-USERINFO" "GET" "/api/v1/auth/userinfo" 200 $tellerAccess1 "" "Verify teller claims via userinfo"
if (-not ($userInfo.Json.roles -contains "ROLE_BANK_TELLER")) { throw "Expected ROLE_BANK_TELLER in userinfo" }

$refreshBody = "{`"grant_type`":`"refresh_token`",`"client_id`":`"banking-portal-client`",`"client_secret`":`"banking-portal-secret`",`"refresh_token`":`"$tellerRefresh1`"}"
$t2 = Invoke-Api "09-REFRESH-ROTATE" "POST" "/oauth2/token" 200 "" $refreshBody "Rotate teller refresh token"
$tellerAccess = $t2.Json.access_token

# Reusing rotated refresh token must fail (401)
Invoke-Api "10-REFRESH-REUSE" "POST" "/oauth2/token" 401 "" $refreshBody "Reuse of rotated refresh token rejected" | Out-Null

$s2sBody = '{"grant_type":"client_credentials","client_id":"k6-e2e-client","client_secret":"k6-e2e-secret","scope":"internal.read"}'
Invoke-Api "11-CLIENT-CREDS" "POST" "/oauth2/token" 200 "" $s2sBody "Service-to-service client_credentials grant" | Out-Null

$meeraBody = '{"grant_type":"password","client_id":"banking-portal-client","client_secret":"banking-portal-secret","username":"meera.customer","password":"Customer@123","scope":"openid banking.read banking.write"}'
$meeraAccess = (Invoke-Api "12-LOGIN-MEERA" "POST" "/oauth2/token" 200 "" $meeraBody "Customer Meera password login").Json.access_token

$rohitBody = '{"grant_type":"password","client_id":"banking-portal-client","client_secret":"banking-portal-secret","username":"rohit.customer","password":"Customer@123","scope":"openid banking.read banking.write"}'
$rohitAccess = (Invoke-Api "13-LOGIN-ROHIT" "POST" "/oauth2/token" 200 "" $rohitBody "Other customer Rohit password login").Json.access_token

# 4. End-to-End Account + Auth Register + RBAC + Ownership
$rand4 = Get-Random -Minimum 1000 -Maximum 9999
$rand9 = Get-Random -Minimum 100000000 -Maximum 999999999
$rand8 = Get-Random -Minimum 10000000 -Maximum 99999999
$pan = "ETEST${rand4}K"
$aadhaar = "888$rand9"
$phone = "+9198$rand8"
$email = "e2e.$rand4@example.com"
$createAcctBody = "{`"accountType`":`"SAVINGS`",`"fullName`":`"E2E Customer $rand4`",`"email`":`"$email`",`"phone`":`"$phone`",`"dateOfBirth`":`"1994-05-12`",`"panNumber`":`"$pan`",`"aadhaarNumber`":`"$aadhaar`",`"address`":`"Indiranagar, Bengaluru`",`"initialDeposit`":50000.00}"

Invoke-Api "14-CUST-OPEN-FORBID" "POST" "/api/v1/accounts" 403 $meeraAccess $createAcctBody "Customer cannot open accounts (403)" | Out-Null

$createdAcct = (Invoke-Api "15-TELLER-OPEN-ACCT" "POST" "/api/v1/accounts" 201 $tellerAccess $createAcctBody "Teller opens Savings account").Json.data
$acctNum = $createdAcct.accountNumber
$custId = $createdAcct.customerId

# Register dynamic customer user bound to the newly created customerId
$regUser = "e2euser$rand4"
$regBody = "{`"username`":`"$regUser`",`"password`":`"Customer@123`",`"fullName`":`"E2E Customer $rand4`",`"email`":`"$email`",`"customerId`":`"$custId`"}"
Invoke-Api "16-REGISTER-CUST" "POST" "/api/v1/auth/register" 201 "" $regBody "Register customer credentials for new account" | Out-Null
$ownerLoginBody = "{`"grant_type`":`"password`",`"client_id`":`"banking-portal-client`",`"client_secret`":`"banking-portal-secret`",`"username`":`"$regUser`",`"password`":`"Customer@123`",`"scope`":`"openid banking.read banking.write`"}"
$ownerAccess = (Invoke-Api "17-LOGIN-OWNER" "POST" "/oauth2/token" 200 "" $ownerLoginBody "Login newly registered account owner").Json.access_token

$kycBody = "{`"email`":`"$email`",`"phone`":`"$phone`",`"address`":`"Koramangala, Bengaluru`",`"kycStatus`":`"VERIFIED`"}"
Invoke-Api "18-CUST-KYC-FORBID" "PUT" "/api/v1/accounts/$acctNum/kyc" 403 $ownerAccess $kycBody "Owner cannot self-verify KYC (403)" | Out-Null
Invoke-Api "19-TELLER-KYC-OK" "PUT" "/api/v1/accounts/$acctNum/kyc" 200 $tellerAccess $kycBody "Teller verifies customer KYC (200)" | Out-Null

Invoke-Api "20-OTHER-READ-ACCT-403" "GET" "/api/v1/accounts/$acctNum" 403 $rohitAccess "" "Cross-customer GET account blocked (403)" | Out-Null
Invoke-Api "21-OWNER-READ-ACCT-200" "GET" "/api/v1/accounts/$acctNum" 200 $ownerAccess "" "Owner GET own account succeeds (200)" | Out-Null
$listResp = Invoke-Api "22-OWNER-LIST-SCOPED" "GET" "/api/v1/accounts?page=0&size=20" 200 $ownerAccess "" "Customer list returns only own account"
if ($listResp.Json.data.totalElements -ne 1) { throw "Expected customer list count=1, got $($listResp.Json.data.totalElements)" }

$creditBody = '{"txnType":"CREDIT","amount":5000.00,"description":"Salary credit"}'
Invoke-Api "23-OTHER-TXN-403" "POST" "/api/v1/accounts/$acctNum/transactions" 403 $rohitAccess $creditBody "Cross-customer account transaction blocked (403)" | Out-Null
Invoke-Api "24-OWNER-TXN-201" "POST" "/api/v1/accounts/$acctNum/transactions" 201 $ownerAccess $creditBody "Owner credits own account (201)" | Out-Null

# 5. End-to-End Loan Service Flow + RBAC + Ownership + Bearer Relay
$loanApplyBody = "{`"accountNumber`":`"$acctNum`",`"customerId`":`"$custId`",`"loanType`":`"PERSONAL`",`"principalAmount`":120000.00,`"tenureMonths`":12}"
Invoke-Api "25-OTHER-LOAN-APPLY-403" "POST" "/api/v1/loans/apply" 403 $rohitAccess $loanApplyBody "Other customer cannot apply loan for someone else (403)" | Out-Null
$loanNum = (Invoke-Api "26-OWNER-LOAN-APPLY" "POST" "/api/v1/loans/apply" 201 $ownerAccess $loanApplyBody "Owner applies for Personal loan with Bearer relay").Json.data.loanNumber

Invoke-Api "27-CUST-DISBURSE-403" "POST" "/api/v1/loans/$loanNum/disburse" 403 $ownerAccess "" "Customer cannot disburse own loan (403)" | Out-Null
Invoke-Api "28-TELLER-DISBURSE-200" "POST" "/api/v1/loans/$loanNum/disburse" 200 $tellerAccess "" "Teller disburses loan (200)" | Out-Null
Invoke-Api "29-OWNER-EMI-200" "POST" "/api/v1/loans/$loanNum/repay-emi" 200 $ownerAccess '{"paymentChannel":"UPI"}' "Owner pays loan EMI (200)" | Out-Null
Invoke-Api "30-OTHER-LOAN-GET-403" "GET" "/api/v1/loans/$loanNum" 403 $rohitAccess "" "Cross-customer loan read blocked (403)" | Out-Null
Invoke-Api "31-OWNER-LOAN-GET-200" "GET" "/api/v1/loans/$loanNum" 200 $ownerAccess "" "Owner gets own loan details (200)" | Out-Null
Invoke-Api "32-OWNER-LOAN-FORECLOSE" "POST" "/api/v1/loans/$loanNum/foreclose" 200 $ownerAccess "" "Owner forecloses loan (200)" | Out-Null

# 6. End-to-End Card Service Flow + RBAC + Ownership
$cardIssueBody = "{`"accountNumber`":`"$acctNum`",`"cardType`":`"DEBIT`",`"cardNetwork`":`"VISA`"}"
Invoke-Api "33-CUST-ISSUE-CARD-403" "POST" "/api/v1/cards/issue" 403 $ownerAccess $cardIssueBody "Customer cannot self-issue card (403)" | Out-Null
$cardId = (Invoke-Api "34-TELLER-ISSUE-CARD" "POST" "/api/v1/cards/issue" 201 $tellerAccess $cardIssueBody "Teller issues Debit card (201)").Json.data.id

Invoke-Api "35-OTHER-CARD-ACTIVATE-403" "POST" "/api/v1/cards/$cardId/activate" 403 $rohitAccess '{"pin":"4321"}' "Cross-customer card activation blocked (403)" | Out-Null
Invoke-Api "36-OWNER-CARD-ACTIVATE-200" "POST" "/api/v1/cards/$cardId/activate" 200 $ownerAccess '{"pin":"4321"}' "Owner activates own card (200)" | Out-Null
Invoke-Api "37-CUST-CARD-LIMITS-403" "PATCH" "/api/v1/cards/$cardId/limits" 403 $ownerAccess '{"dailyLimit":75000.00}' "Customer cannot raise own card limits (403)" | Out-Null
Invoke-Api "38-TELLER-CARD-LIMITS-200" "PATCH" "/api/v1/cards/$cardId/limits" 200 $tellerAccess '{"dailyLimit":75000.00}' "Teller updates card limits (200)" | Out-Null
Invoke-Api "39-OWNER-CARD-AUTH-200" "POST" "/api/v1/cards/$cardId/authorize" 200 $ownerAccess '{"merchantName":"Amazon India","amount":1500.00,"pin":"4321"}' "Owner authorizes Debit card purchase (200)" | Out-Null
Invoke-Api "40-OTHER-CARD-GET-403" "GET" "/api/v1/cards/$cardId" 403 $rohitAccess "" "Cross-customer card inquiry blocked (403)" | Out-Null
Invoke-Api "41-OWNER-CARD-GET-200" "GET" "/api/v1/cards/$cardId" 200 $ownerAccess "" "Owner gets card details (200)" | Out-Null
Invoke-Api "42-OWNER-CARD-FREEZE-200" "PATCH" "/api/v1/cards/$cardId/status" 200 $ownerAccess '{"status":"FROZEN","reason":"Temporary freeze"}' "Owner freezes card (200)" | Out-Null

$summary = [ordered]@{
    timestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    baseUrl   = $BaseUrl
    total     = $results.Count
    passed    = ($results | Where-Object { $_.passed }).Count
    failed    = ($results | Where-Object { -not $_.passed }).Count
    artifacts = [ordered]@{
        accountNumber = $acctNum
        customerId    = $custId
        loanNumber    = $loanNum
        cardId        = $cardId
        registeredUser = $regUser
    }
    checks    = $results
}
$summary | ConvertTo-Json -Depth 6 | Set-Content -Path $ReportPath -Encoding UTF8
Write-Host ""
Write-Host "=== E2E OAuth2 Security Suite Complete: $($summary.passed)/$($summary.total) Passed ==="
