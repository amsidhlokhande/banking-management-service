# End-to-End Kubernetes Verification & Evidence Report

- **Executed At (UTC)**: `2026-12-16T06:13:01Z`
- **Kubernetes Namespace**: `banking-platform` (3-node Docker Desktop cluster)
- **Total E2E Scenarios Executed**: **44** (All Passed: **44 / 44**)
- **Sample Savings Account**: `ACC501570724108` | **Current Account**: `ACC972707919731` | **Personal Loan**: `LN-B0E5DEC645E8` | **Car Loan**: `LN-40E8F4FF6A7F` | **Debit Card ID**: `123` | **Credit Card ID**: `124`

## 1. E2E API & Kafka Verification Matrix

| # | Service | Scenario | Method & Path | Status | Correlation ID | Trace ID |
| :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| T01 | `account-service` | Readiness probe | `GET /actuator/health/readiness` | **200** | `e2e-T01-5009` | `abce0957f546d675d6245d7ab339ad3b` |
| T02 | `loan-service` | Readiness probe | `GET /actuator/health/readiness` | **200** | `e2e-T02-5009` | `6c633cb08d081c7a2690e7697978eb05` |
| T03 | `card-service` | Readiness probe | `GET /actuator/health/readiness` | **200** | `e2e-T03-5009` | `4a27f57bce288662e7460be8c25f4d54` |
| T04 | `account-service` | OpenAPI spec available | `GET /v3/api-docs` | **200** | `e2e-T04-5009` | `d1ff2d97436404ea8509f901e545e1cf` |
| T05 | `loan-service` | Scalar UI available | `GET /scalar` | **200** | `e2e-T05-5009` | `d3e1a330d69f2efbf5e7cef584de4f73` |
| T06 | `card-service` | Scalar UI available | `GET /scalar` | **200** | `e2e-T06-5009` | `77c558d3cf46d2607bb68ee9a76ed617` |
| T07 | `account-service` | Create SAVINGS account with full KYC | `POST /api/v1/accounts` | **201** | `e2e-T07-5009` | `7e08068d88517b15bd1a754cd88b1511` |
| T08 | `account-service` | Create CURRENT account with full KYC | `POST /api/v1/accounts` | **201** | `e2e-T08-5009` | `ac1518467e154f1dd2e784a7d5728810` |
| T09 | `account-service` | Update KYC details on Savings account | `PUT /api/v1/accounts/ACC501570724108/kyc` | **200** | `e2e-T09-5009` | `b1560f63218c4b37830fb9b6145435b0` |
| T09B | `account-service` | Verify KYC on Current account | `PUT /api/v1/accounts/ACC972707919731/kyc` | **200** | `e2e-T09B-5009` | `35b851395ebcdb1306227a1864b8d1fd` |
| T10 | `account-service` | Deposit 15000 into Savings account | `POST /api/v1/accounts/ACC501570724108/transactions` | **201** | `e2e-T10-5009` | `6404277e5ad0cfeba55930f81195e75e` |
| T11 | `account-service` | Withdraw 5000 from Savings account | `POST /api/v1/accounts/ACC501570724108/transactions` | **201** | `e2e-T11-5009` | `bf3eab3c7380ef1ebfc5782d5eae296c` |
| T12 | `account-service` | Get Savings account details with parallel txn enrichment | `GET /api/v1/accounts/ACC501570724108` | **200** | `e2e-T12-5009` | `94b339e43d8649376e89d5974628778a` |
| T13 | `account-service` | List paginated accounts | `GET /api/v1/accounts?page=0&size=10` | **200** | `e2e-T13-5009` | `83ef86f03460dc229f177e392befa703` |
| T14 | `account-service` | Inter-service validation contract | `GET /api/v1/accounts/ACC501570724108/validation` | **200** | `e2e-T14-5009` | `6320e43f0fe533afebe108857d44ac6f` |
| T15 | `account-service` | Verify 8-key CommonErrorResponse on 404 | `GET /api/v1/accounts/ACC-NONEXISTENT-5009` | **404** | `e2e-T15-5009` | `8c548027bb47a1bf8a2085916bbe153c` |
| T16 | `loan-service` | Apply PERSONAL loan (calls account-service RestClient) | `POST /api/v1/loans/apply` | **201** | `e2e-T16-5009` | `116764e3c4c5bb276b148fac2b97f9af` |
| T17 | `loan-service` | Apply HOME loan with property collateral | `POST /api/v1/loans/apply` | **201** | `e2e-T17-5009` | `4999400290256451316755883799889f` |
| T18 | `loan-service` | Apply CAR loan with vehicle collateral | `POST /api/v1/loans/apply` | **201** | `e2e-T18-5009` | `1a924e8a6d50bbcaf65ad2ce872dc9c4` |
| T19 | `loan-service` | Disburse PERSONAL loan (emits LOAN_DISBURSED to Kafka) | `POST /api/v1/loans/LN-B0E5DEC645E8/disburse` | **200** | `e2e-T19-5009` | `98c594154bacf198027adfe54238198e` |
| T20 | `account-service` | Verify Savings account credited via Kafka LOAN_DISBURSED (balance=135000.00) | `GET /api/v1/accounts/ACC501570724108` | **200** | `e2e-T20-5009` | `7a5275b0e8fa11f400417a50d529c379` |
| T21 | `loan-service` | Repay 1st EMI on Personal loan | `POST /api/v1/loans/LN-B0E5DEC645E8/repay-emi` | **200** | `e2e-T21-5009` | `65b30e6097656f2085a905036ba3d157` |
| T22 | `loan-service` | Disburse CAR loan | `POST /api/v1/loans/LN-40E8F4FF6A7F/disburse` | **200** | `e2e-T22-5009` | `c8805e851e71670f8d03f0ee05f3f8de` |
| T23 | `loan-service` | Foreclose CAR loan early | `POST /api/v1/loans/LN-40E8F4FF6A7F/foreclose` | **200** | `e2e-T23-5009` | `9affb529fbf81dc82ad66bb6cd29a383` |
| T24 | `loan-service` | Get Personal loan details & repayments | `GET /api/v1/loans/LN-B0E5DEC645E8` | **200** | `e2e-T24-5009` | `b175dfe7076606b094b5e6dc77be7630` |
| T25 | `loan-service` | List loans by account | `GET /api/v1/loans/account/ACC501570724108` | **200** | `e2e-T25-5009` | `bfc074e77782213f44ebdf0a17f750c1` |
| T26 | `card-service` | Issue DEBIT card (calls account-service RestClient) | `POST /api/v1/cards/issue` | **201** | `e2e-T26-5009` | `5710d5865b122af8ecab655bd06a7765` |
| T27 | `card-service` | Issue CREDIT card | `POST /api/v1/cards/issue` | **201** | `e2e-T27-5009` | `ba7a737025cc9b5f7ebc588508fc86ae` |
| T28 | `card-service` | Activate DEBIT card & set PIN | `POST /api/v1/cards/123/activate` | **200** | `e2e-T28-5009` | `20be460d2d8cc84ce11997aa2e56d74b` |
| T29 | `card-service` | Activate CREDIT card & set PIN | `POST /api/v1/cards/124/activate` | **200** | `e2e-T29-5009` | `bbaa96e8898818943cc31387b9d00fa5` |
| T30 | `card-service` | Update DEBIT card daily limit | `PATCH /api/v1/cards/123/limits` | **200** | `e2e-T30-5009` | `b78da6cd4cc0f276cec45f6d922d8095` |
| T31 | `card-service` | Authorize DEBIT card txn 2500.00 (emits CARD_TXN_AUTHORIZED) | `POST /api/v1/cards/123/authorize` | **200** | `e2e-T31-5009` | `97e3842a15424906b5065bcb943d90bb` |
| T32 | `account-service` | Verify Savings account debited via Kafka CARD_TXN_AUTHORIZED (balance=732500.00) | `GET /api/v1/accounts/ACC501570724108` | **200** | `e2e-T32-5009` | `859736330b9054be865449b548833097` |
| T33 | `card-service` | Authorize CREDIT card txn 5000.00 | `POST /api/v1/cards/124/authorize` | **200** | `e2e-T33-5009` | `115713b9f4fd4507f63a92d0257f7a28` |
| T34 | `card-service` | Freeze CREDIT card temporarily | `PATCH /api/v1/cards/124/status` | **200** | `e2e-T34-5009` | `b7d034eac7d74c39c8240b4eb4f65470` |
| T35 | `card-service` | Unblock CREDIT card back to ACTIVE | `PATCH /api/v1/cards/124/status` | **200** | `e2e-T35-5009` | `9a13698f87d991d44a86e855d5a73d20` |
| T36 | `card-service` | Get DEBIT card details & txns | `GET /api/v1/cards/123` | **200** | `e2e-T36-5009` | `56d83667524a62b84dcad86a3fb5fbbf` |
| T37 | `card-service` | List cards by account | `GET /api/v1/cards/account/ACC501570724108` | **200** | `e2e-T37-5009` | `8d3f78b875ed6206e3f7d11cee371987` |
| T38 | `account-service` | Mark Savings account DORMANT (emits ACCOUNT_STATUS_CHANGED) | `PATCH /api/v1/accounts/ACC501570724108/dormancy` | **200** | `e2e-T38-5009` | `312dd64e8328caf138d77db59f339fec` |
| T39 | `card-service` | Verify DEBIT card auto-FROZEN via Kafka account.events.v1 | `GET /api/v1/cards/123` | **200** | `e2e-T39-5009` | `600134ff9fd282f38ec889ae9d2c0a67` |
| T40 | `loan-service` | Verify loan flagged ACCOUNT_DORMANT_ALERT via Kafka account.events.v1 | `GET /api/v1/loans/LN-B0E5DEC645E8` | **200** | `e2e-T40-5009` | `ab1792c1dac290f318a20b19823d1ea6` |
| T41 | `loan-service` | Reject loan application on DORMANT account (422) | `POST /api/v1/loans/apply` | **422** | `e2e-T41-5009` | `918f271f366b932f56f5b8b9fcf0b274` |
| T42 | `account-service` | Run dormancy sweep endpoint | `POST /api/v1/accounts/dormancy/sweep?inactiveDays=180` | **200** | `e2e-T42-5009` | `4038ce0a78921f30ddc7942a760b46fc` |
| T43 | `account-service` | Reactivate Savings account from DORMANT to ACTIVE | `PATCH /api/v1/accounts/ACC501570724108/dormancy` | **200** | `e2e-T43-5009` | `7f183e11f53c24f9f2e7b7a59c433063` |

## 2. Kubernetes Cluster State (`k8s-cluster-state.txt`)
```text
NAME                         STATUS   ROLES           AGE   VERSION   INTERNAL-IP   EXTERNAL-IP   OS-IMAGE                       KERNEL-VERSION                              CONTAINER-RUNTIME
node/desktop-control-plane   Ready    control-plane   17h   v1.36.1   172.18.0.3    <none>        Debian GNU/Linux 13 (trixie)   6.18.58.1-microsoft-standard-WSL2 (amd64)   containerd://2.3.1
node/desktop-worker          Ready    <none>          17h   v1.36.1   172.18.0.4    <none>        Debian GNU/Linux 13 (trixie)   6.18.58.1-microsoft-standard-WSL2 (amd64)   containerd://2.3.1
node/desktop-worker2         Ready    <none>          17h   v1.36.1   172.18.0.2    <none>        Debian GNU/Linux 13 (trixie)   6.18.58.1-microsoft-standard-WSL2 (amd64)   containerd://2.3.1

NAME                                   READY   STATUS    RESTARTS   AGE     IP            NODE              NOMINATED NODE   READINESS GATES
pod/account-service-8574664665-l5f8h   1/1     Running   0          19m     10.244.1.48   desktop-worker    <none>           <none>
pod/account-service-8574664665-mkqpl   1/1     Running   0          20m     10.244.2.42   desktop-worker2   <none>           <none>
pod/account-service-8574664665-mtptb   1/1     Running   0          13m     10.244.2.46   desktop-worker2   <none>           <none>
pod/card-service-b59c7dcb4-mdchz       1/1     Running   0          20m     10.244.1.46   desktop-worker    <none>           <none>
pod/card-service-b59c7dcb4-tt8kb       1/1     Running   0          18m     10.244.2.44   desktop-worker2   <none>           <none>
pod/card-service-b59c7dcb4-wp2sp       1/1     Running   0          11m     10.244.2.48   desktop-worker2   <none>           <none>
pod/kafka-0                            1/1     Running   0          34m     10.244.2.39   desktop-worker2   <none>           <none>
pod/loan-service-75dbddbb6f-chbwt      1/1     Running   0          20m     10.244.1.47   desktop-worker    <none>           <none>
pod/loan-service-75dbddbb6f-vl2m4      1/1     Running   0          12m     10.244.1.50   desktop-worker    <none>           <none>
pod/loan-service-75dbddbb6f-zcxd7      1/1     Running   0          18m     10.244.2.43   desktop-worker2   <none>           <none>
pod/mysql-0                            1/1     Running   0          5m22s   10.244.1.54   desktop-worker    <none>           <none>
pod/otel-collector-5664dfdb9b-h8r4x    1/1     Running   0          34m     10.244.2.38   desktop-worker2   <none>           <none>

NAME                      TYPE        CLUSTER-IP      EXTERNAL-IP   PORT(S)                       AGE   SELECTOR
service/account-service   ClusterIP   10.96.75.208    <none>        8081/TCP                      16h   app=account-service
service/card-service      ClusterIP   10.96.112.125   <none>        8083/TCP                      16h   app=card-service
service/kafka             ClusterIP   10.96.134.166   <none>        9092/TCP                      17h   app=kafka
service/kafka-headless    ClusterIP   None            <none>        9092/TCP                      34m   app=kafka
service/loan-service      ClusterIP   10.96.94.154    <none>        8082/TCP                      16h   app=loan-service
service/mysql             ClusterIP   10.96.160.129   <none>        3306/TCP                      17h   app=mysql
service/mysql-headless    ClusterIP   None            <none>        3306/TCP                      34m   app=mysql
service/otel-collector    ClusterIP   10.96.162.85    <none>        4317/TCP,4318/TCP,13133/TCP   34m   app=otel-collector

NAME                                                      REFERENCE                    TARGETS       MINPODS   MAXPODS   REPLICAS   AGE
horizontalpodautoscaler.autoscaling/account-service-hpa   Deployment/account-service   cpu: 2%/85%   2         3         3          16h
horizontalpodautoscaler.autoscaling/card-service-hpa      Deployment/card-service      cpu: 4%/85%   2         3         3          16h
horizontalpodautoscaler.autoscaling/loan-service-hpa      Deployment/loan-service      cpu: 3%/85%   2         3         3          16h
```

## 3. MySQL Persistence Verification (`mysql-row-counts.txt`)
```text
table_name	row_count
account_db.bank_accounts	124
account_db.customer_kyc	124
account_db.account_transactions	2752
loan_db.loan_application	2083
loan_db.loan_repayment	4
card_db.bank_cards	124
card_db.card_transactions	2721
```

## 4. Raw Artifacts
- Full JSON request/response payloads: [e2e-api-results.json](e2e-api-results.json)
- PII-masked structured JSON pod logs: [pod-json-logs.txt](pod-json-logs.txt)
