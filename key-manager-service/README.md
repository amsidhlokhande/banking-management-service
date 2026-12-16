# Banking OAuth 2.0 Key Manager Service (`key-manager-service` · Port `8084`)

Standalone OAuth 2.0 authorization, access/refresh token lifecycle, RSA-2048 JWKS publishing, and customer/staff RBAC identity service (`com.amsidh.mvc.keymanager`).

## Seeded Identities & Clients
| Type | Identifier | Secret / Password | Roles / Grants |
| :--- | :--- | :--- | :--- |
| Bank Teller & Officer | `teller1` | `BankTeller@123` | `ROLE_BANK_TELLER`, `ROLE_KYC_OFFICER`, `ROLE_LOAN_OFFICER`, `ROLE_CARD_OFFICER` |
| KYC Officer | `kyc1` | `KycOfficer@123` | `ROLE_KYC_OFFICER` |
| Banking Admin | `admin1` | `BankAdmin@123` | `ROLE_ADMIN` + all Officer/Teller roles |
| Customer (Meera) | `meera.customer` | `Customer@123` | `ROLE_CUSTOMER` (`customerId=CUST-021E9D3B`) |
| Customer (Rohit) | `rohit.customer` | `Customer@123` | `ROLE_CUSTOMER` (`customerId=CUST-ROHIT-002`) |
| Portal OAuth Client | `banking-portal-client` | `banking-portal-secret` | `password,refresh_token` |
| Loan S2S Client | `loan-service-client` | `loan-service-secret` | `client_credentials` (`ROLE_SERVICE`) |
| Card S2S Client | `card-service-client` | `card-service-secret` | `client_credentials` (`ROLE_SERVICE`) |
| E2E / k6 Client | `k6-e2e-client` | `k6-e2e-secret` | `client_credentials,password,refresh_token` |
