# TOTP 2FA Authentication System - DFD Level 2 Diagrams

Comprehensive Data Flow Diagrams (Level 2) for all features of the TOTP 2FA Authentication System.

---

## Table of Contents

1. [Context Diagram (Level 0)](#context-diagram-level-0)
2. [Level 1 Overview](#level-1-overview)
3. [Feature Area 1: Authentication & Authorization](#feature-area-1-authentication--authorization)
4. [Feature Area 2: TOTP 2FA Enrollment (3-Phase Flow)](#feature-area-2-totp-2fa-enrollment-3-phase-flow)
5. [Feature Area 3: TOTP Verification](#feature-area-3-totp-verification)
5. [Feature Area 4: Admin Management (Web)](#feature-area-4-admin-management-web)
6. [Feature Area 5: Mobile App Features](#feature-area-5-mobile-app-features)
7. [Feature Area 6: Security Infrastructure](#feature-area-6-security-infrastructure)
8. [Data Dictionary](#data-dictionary)

---

## Context Diagram (Level 0)

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        AdminUser["👤 Admin User\n(Web Browser)"]
        MobileUser["📱 Mobile User\n(Flutter App)"]
        DockerHost["🐳 Docker Host\n(System)"]
    end
    
    subgraph SYS["TOTP 2FA Authentication System"]
        System["🔐 TOTP 2FA System"]
    end
    
    AdminUser -->|"Login Credentials\n2FA Codes\nAdmin Actions"| System
    System -->|"JWT Tokens\nQR Codes\nAdmin Data\nTOTP Status"| AdminUser
    
    MobileUser -->|"Enrollment Requests\nTOTP Codes\nAccount Data"| System
    System -->|"Pending Enrollment\nConfirmation Result\nTOTP Config"| MobileUser
    
    DockerHost -->|"Container Orchestration\nSecrets/Config\nVolumes/Networks"| System
    System -->|"Health Status\nLogs\nMetrics"| DockerHost
    
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    classDef system fill:#dbeafe,stroke:#3b82f6,stroke-width:3px;
    class AdminUser,MobileUser,DockerHost external;
    class System system;
```

---

## Level 1 Overview

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        Admin["👤 Admin User"]
        Mobile["📱 Mobile User"]
        Docker["🐳 Docker Host"]
    end
    
    subgraph SYS["TOTP 2FA System"]
        P1["1.0\nAuthentication &\nAuthorization"]
        P2["2.0\nTOTP 2FA\nEnrollment"]
        P3["3.0\nTOTP\nVerification"]
        P4["4.0\nAdmin\nManagement"]
        P5["5.0\nMobile App\nFeatures"]
        P6["6.0\nSecurity\nInfrastructure"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\n(admins, roles,\ntotp_credentials,\nrefresh_tokens)")]
        D2[("D2\nRedis\n(sessions, blacklist,\nrate_limits,\nused_totp_codes)")]
        D3[("D3\nIn-Memory\n(JWT Secrets,\nMaster Keys)")]
    end
    
    Admin -->|"Credentials, Requests"| P1
    Admin -->|"Admin Actions"| P4
    Admin -.->|"Views"| P5
    
    Mobile -->|"Enrollment, Codes"| P2
    Mobile -->|"TOTP Generation"| P3
    Mobile -->|"App Features"| P5
    
    Docker -->|"Orchestration"| P6
    
    P1 -->|"Read/Write"| D1
    P1 -->|"Read/Write"| D2
    P1 -->|"Read Keys"| D3
    
    P2 -->|"Read/Write"| D1
    P2 -->|"Read/Write"| D2
    P2 -->|"Encrypt/Decrypt"| D3
    
    P3 -->|"Read"| D1
    P3 -->|"Read/Write"| D2
    P3 -->|"Decrypt"| D3
    
    P4 -->|"Read/Write"| D1
    P4 -->|"Read"| D2
    
    P5 -->|"Read/Write"| D1
    P5 -.->|"Read"| D2
    
    P6 -->|"Manage"| D1
    P6 -->|"Manage"| D2
    P6 -->|"Manage"| D3
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P1,P2,P3,P4,P5,P6 process;
    class D1,D2,D3 store;
    class Admin,Mobile,Docker external;
```

---

## Feature Area 1: Authentication & Authorization

### DFD Level 2 - Authentication & Authorization

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        Admin["👤 Admin User\n(Browser)"]
    end
    
    subgraph AUTH["1.0 Authentication & Authorization"]
        P11["1.1\nLogin Process\n(username/password → JWT)"]
        P12["1.2\nToken Refresh\n(refresh token → new access token)"]
        P13["1.3\nLogout/Revoke\n(invalidate refresh token)"]
        P14["1.4\nAccess Control\n(RBAC validation)"]
        P15["1.5\nRate Limit Check\n(IP-based login attempts)"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\nadmins, roles,\nrefresh_tokens")]
        D2[("D2\nRedis\nsessions,\nrefresh_token_blacklist,\nrate_limit:login:ip")]
        D3[("D3\nIn-Memory\nJWT_SECRET_BASE64")]
    end
    
    %% Data Flows
    Admin -->|"1. Login Request\n(username, password)"| P11
    P11 -->|"2. Rate Limit Check"| P15
    P15 -->|"3. Check/Increment\nCounter"| D2
    P11 -->|"4. Validate Credentials\nRead Admin + Role"| D1
    P11 -->|"5. Sign Access Token\n(5 min, JWT)"| D3
    P11 -->|"6. Create Refresh Token\nStore in DB + Cookie"| D1
    P11 -->|"7. Set HttpOnly Cookie\n(SameSite=Strict)"| Admin
    P11 -->|"8. Return Access Token\n+ User Info"| Admin
    
    Admin -->|"9. Refresh Request\n(cookie with refresh token)"| P12
    P12 -->|"10. Validate Refresh Token\nCheck DB + Blacklist"| D1
    P12 -->|"11. Check Blacklist"| D2
    P12 -->|"12. Rotate: Invalidate Old\nIssue New Refresh Token"| D1
    P12 -->|"13. Sign New Access Token"| D3
    P12 -->|"14. Set New Cookie\nReturn New Access Token"| Admin
    
    Admin -->|"15. Logout Request"| P13
    P13 -->|"16. Blacklist Refresh Token"| D2
    P13 -->|"17. Delete from DB"| D1
    P13 -->|"18. Clear Cookie"| Admin
    
    Admin -.->|"19. API Request\n(Authorization: Bearer)"| P14
    P14 -->|"20. Verify JWT Signature"| D3
    P14 -->|"21. Extract Claims\nCheck Role/Permission"| D1
    P14 -->|"22. Allow/Deny Access"| Admin
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P11,P12,P13,P14,P15 process;
    class D1,D2,D3 store;
    class Admin external;
```

---

## Feature Area 2: TOTP 2FA Enrollment (3-Phase Flow)

### DFD Level 2 - TOTP 2FA Enrollment

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        AdminWeb["👤 Admin User\n(Web Browser)"]
        MobileApp["📱 Mobile User\n(Flutter App)"]
    end
    
    subgraph ENROLL["2.0 TOTP 2FA Enrollment"]
        %% Phase 1
        P21["2.1\nGenerate Secret\n& QR Code"]
        %% Phase 2
        P22["2.2\nStore Encrypted\nSecret (confirmed=false)"]
        %% Phase 3
        P23["2.3\nVerify TOTP &\nActivate 2FA"]
        %% Cancel
        P24["2.4\nCancel\nEnrollment"]
        %% Status
        P25["2.5\nCheck Enrollment\nStatus"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\nadmins,\ntotp_credentials\n(encrypted_secret,\nconfirmed, period,\nalgorithm, version)")]
        D2[("D2\nRedis\nrate_limit:totp_confirm:\nadmin_id")]
        D3[("D3\nIn-Memory\nTOTP_MASTER_KEY_V2\n(v1, v2, ...)")]
    end
    
    %% Phase 1: Generate (Web)
    AdminWeb -->|"1. POST /api/web/enroll/generate"| P21
    P21 -->|"2. Generate Random\nSecret (20 bytes)"| P21
    P21 -->|"3. Build otpauth:// URI\nwith issuer, account"| P21
    P21 -->|"4. Generate QR Code\n(PNG/Base64)"| P21
    P21 -->|"5. Return Secret + QR\n+ Period + Algorithm"| AdminWeb
    
    %% Phase 2: Activate (Web) - Store encrypted, confirmed=false
    AdminWeb -->|"6. POST /api/web/enroll/activate\n(secret, period, algorithm)"| P22
    P22 -->|"7. Encrypt Secret\nAES-256-GCM + HKDF\nAAD: totp:{adminId}:v{version}"| D3
    P22 -->|"8. Store Encrypted Secret\nconfirmed=false"| D1
    P22 -->|"9. Return Success\n(pending confirmation)"| AdminWeb
    
    %% Mobile: Fetch Pending Params
    MobileApp -->|"10. GET /api/mobile/enroll/pending"| P22
    P22 -->|"11. Read Pending\nCredential (decrypt)"| D1
    P22 -->|"12. Decrypt Secret\nAAD validation"| D3
    P22 -->|"13. Return Params\n(secret, period, algorithm)"| MobileApp
    
    %% Phase 3: Confirm (Mobile)
    MobileApp -->|"14. POST /api/mobile/enroll/confirm\n(totp_code)"| P23
    P23 -->|"15. Rate Limit Check\n(per account)"| D2
    P23 -->|"16. Read Credential\nDecrypt Secret"| D1
    P23 -->|"17. Verify TOTP\n(HMAC-SHA256, constant-time)"| P23
    P23 -->|"18. Check Replay\n(used_codes in Redis)"| D2
    P23 -->|"19. Mark Code Used\n(TTL = period)"| D2
    P23 -->|"20. Update DB\nconfirmed=true, 2fa_enabled=true"| D1
    P23 -->|"21. Return Success\n(2FA Activated)"| MobileApp
    
    %% Cancel Enrollment
    AdminWeb -->|"22. POST /api/web/enroll/cancel"| P24
    P24 -->|"23. Delete Credential"| D1
    P24 -->|"24. Return Success"| AdminWeb
    
    %% Status Check
    AdminWeb -->|"25. GET /api/web/enroll/status"| P25
    MobileApp -.->|"26. GET /api/mobile/enroll/status"| P25
    P25 -->|"27. Read Credential\nStatus"| D1
    P25 -->|"28. Return Status\n(confirmed, 2fa_enabled)"| AdminWeb
    P25 -.->|"29. Return Status"| MobileApp
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P21,P22,P23,P24,P25 process;
    class D1,D2,D3 store;
    class AdminWeb,MobileApp external;
```

---

### Enrollment Sequence Diagram (Detail)

```mermaid
sequenceDiagram
    participant Admin as 👤 Admin (Web)
    participant Mobile as 📱 Mobile App
    participant Backend as 🔐 Backend API
    participant DB as 🗄️ MariaDB
    participant Redis as 🔴 Redis
    participant Crypto as 🔑 Crypto Service

    Note over Admin,Mobile: PHASE 1: Generate Secret & QR Code
    Admin->>Backend: POST /api/web/enroll/generate
    Backend->>Crypto: Generate random secret (20 bytes)
    Crypto-->>Backend: secret
    Backend->>Backend: Build otpauth:// URI
    Backend->>Backend: Generate QR Code (PNG/Base64)
    Backend-->>Admin: {secret, qrCode, period, algorithm}

    Note over Admin,Mobile: PHASE 2: Store Encrypted Secret (confirmed=false)
    Admin->>Backend: POST /api/web/enroll/activate {secret, period, algorithm}
    Backend->>Crypto: Encrypt secret with AES-256-GCM + HKDF
    Note right of Crypto: AAD = "totp:{adminId}:v{version}"
    Crypto-->>Backend: encryptedSecret
    Backend->>DB: INSERT totp_credentials (encrypted_secret, confirmed=false, period, algorithm, version)
    Backend-->>Admin: {success: true, message: "Pending mobile confirmation"}

    Note over Admin,Mobile: MOBILE: Fetch Pending Parameters
    Mobile->>Backend: GET /api/mobile/enroll/pending
    Backend->>DB: SELECT totp_credentials WHERE admin_id AND confirmed=false
    Backend->>Crypto: Decrypt secret (validate AAD)
    Crypto-->>Backend: secret
    Backend-->>Mobile: {secret, period, algorithm}

    Note over Admin,Mobile: PHASE 3: Verify TOTP & Activate
    Mobile->>Backend: POST /api/mobile/enroll/confirm {totpCode}
    Backend->>Redis: CHECK rate_limit:totp_confirm:{adminId}
    Backend->>DB: SELECT totp_credentials
    Backend->>Crypto: Decrypt secret (validate AAD)
    Backend->>Backend: Generate expected TOTP (HMAC-SHA256)
    Backend->>Backend: Constant-time comparison
    Backend->>Redis: CHECK used_totp_codes:{adminId}:{code}
    Backend->>Redis: SET used_totp_codes:{adminId}:{code} (TTL=period)
    Backend->>DB: UPDATE totp_credentials SET confirmed=true, 2fa_enabled=true
    Backend-->>Mobile: {success: true, message: "2FA activated"}
```

---

## Feature Area 3: TOTP Verification

### DFD Level 2 - TOTP Verification

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        MobileUser["📱 Mobile User\n(Flutter App)"]
        LoginUser["👤 User\n(Login with 2FA)"]
    end
    
    subgraph TOTP["3.0 TOTP Verification"]
        P31["3.1\nGenerate TOTP\nCode (Mobile)"]
        P32["3.2\nVerify TOTP\nCode (Backend)"]
        P33["3.3\nReplay\nProtection"]
        P34["3.4\nRate Limit\nVerification"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\ntotp_credentials\n(encrypted_secret,\nconfirmed, period,\nalgorithm, version)")]
        D2[("D2\nRedis\nused_totp_codes:\n{adminId}:{code}\nrate_limit:totp_verify:\n{adminId}")]
        D3[("D3\nIn-Memory\nTOTP_MASTER_KEY_V2")]
    end
    
    %% Mobile: Generate TOTP
    MobileUser -->|"1. App Open / Refresh"| P31
    P31 -->|"2. Read Stored\nAccounts (local)"| P31
    P31 -->|"3. For Each Account:\n  - Get secret, period, algorithm\n  - Compute counter = floor(time/period)\n  - HMAC-SHA{1/256/512}(secret, counter)\n  - Truncate to 6 digits"| P31
    P31 -->|"4. Display Codes\nwith Countdown Timer"| MobileUser
    
    %% Login with 2FA
    LoginUser -->|"5. POST /api/web/auth/login-2fa\n(username, password, totp_code)"| P32
    P32 -->|"6. Validate Credentials\n(user + password)"| D1
    P32 -->|"7. Check 2FA Enabled\nRead totp_credentials"| D1
    P32 -->|"8. Rate Limit Check"| P34
    P34 -->|"9. Check/Increment\nCounter"| D2
    P32 -->|"10. Decrypt Secret\nAES-256-GCM + HKDF\nAAD: totp:{adminId}:v{version}"| D3
    P32 -->|"11. Generate Expected\nTOTP (HMAC-SHA256)"| P32
    P32 -->|"12. Constant-Time\nComparison"| P32
    P32 -->|"13. Check Replay\nused_totp_codes"| P33
    P33 -->|"14. Check Redis\nfor Used Code"| D2
    P33 -->|"15. If Not Used:\n  Mark Used (TTL=period)"| D2
    P32 -->|"16. Issue JWT Tokens\n(Access + Refresh)"| D3
    P32 -->|"17. Return Tokens\n+ User Info"| LoginUser
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P31,P32,P33,P34 process;
    class D1,D2,D3 store;
    class MobileUser,LoginUser external;
```

---

### TOTP Generation Algorithm Detail

```mermaid
flowchart LR
    subgraph MOBILE["Mobile App (totp_generator.dart)"]
        A1["Current Unix Time\n(seconds)"]
        A2["Time Step\n(period: 15/30/45/60)"]
        A3["Counter = floor(time/period)\n8-byte big-endian"]
        A4["Secret Key\n(Base32 decoded)"]
        A5["Algorithm\nSHA1 / SHA256 / SHA512"]
        A6["HMAC(secret, counter)\n→ 20/32/64 bytes"]
        A7["Dynamic Truncation:\n  offset = last_byte & 0x0F\n  code = (bytes[offset]...<<24) & 0x7FFFFFFF\n  code % 1,000,000"]
        A8["6-Digit Code\n(padded with leading zeros)"]
        A9["Remaining Seconds\n= period - (time % period)"]
    end
    
    A1 --> A3
    A2 --> A3
    A3 --> A6
    A4 --> A6
    A5 --> A6
    A6 --> A7
    A7 --> A8
    A1 --> A9
    A2 --> A9
    
    classDef mobile fill:#e0e7ff,stroke:#6366f1,stroke-width:2px;
    class A1,A2,A3,A4,A5,A6,A7,A8,A9 mobile;
```

---

## Feature Area 4: Admin Management (Web)

### DFD Level 2 - Admin Management

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        Admin["👤 Admin User\n(Web Browser)"]
    end
    
    subgraph ADMIN["4.0 Admin Management"]
        P41["4.1\nList Admins\n(paginated, filtered)"]
        P42["4.2\nCreate Admin\n(username, password, role)"]
        P43["4.3\nUpdate Admin\n(username, role, status)"]
        P44["4.4\nDelete Admin\n(soft/hard delete)"]
        P45["4.5\nAssign/Change Role"]
        P46["4.6\nView 2FA Status\n(enabled, confirmed)"]
        P47["4.7\nReset 2FA\n(admin-initiated)"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\nadmins,\nroles,\ntotp_credentials")]
        D2[("D2\nRedis\nsessions\n(optional invalidation)")]
    end
    
    Admin -->|"1. GET /api/web/admins\n(page, size, filter)"| P41
    P41 -->|"2. Query DB\nJoin admins + roles +\ntotp_credentials"| D1
    P41 -->|"3. Return Paginated\nList with 2FA Status"| Admin
    
    Admin -->|"4. POST /api/web/admins\n(username, password, role_id)"| P42
    P42 -->|"5. Hash Password\n(BCrypt)"| P42
    P42 -->|"6. Insert Admin\n+ Assign Role"| D1
    P42 -->|"7. Return Created\nAdmin Info"| Admin
    
    Admin -->|"8. PUT /api/web/admins/{id}\n(username, role_id, enabled)"| P43
    P43 -->|"9. Update Admin\nRecord"| D1
    P43 -->|"10. If Disabled:\nInvalidate Sessions"| D2
    P43 -->|"11. Return Updated\nAdmin Info"| Admin
    
    Admin -->|"12. DELETE /api/web/admins/{id}"| P44
    P44 -->|"13. Soft Delete\n(deleted_at) or Hard"| D1
    P44 -->|"14. Invalidate Sessions"| D2
    P44 -->|"15. Return Success"| Admin
    
    Admin -->|"16. PUT /api/web/admins/{id}/role\n(role_id)"| P45
    P45 -->|"17. Update Role\nAssignment"| D1
    P45 -->|"18. Return Success"| Admin
    
    Admin -->|"19. GET /api/web/admins/{id}/2fa-status"| P46
    P46 -->|"20. Read totp_credentials\n(confirmed, 2fa_enabled)"| D1
    P46 -->|"21. Return Status"| Admin
    
    Admin -->|"22. POST /api/web/admins/{id}/reset-2fa"| P47
    P47 -->|"23. Delete\nCredentials"| D1
    P47 -->|"24. Invalidate Sessions"| D2
    P47 -->|"25. Return Success\n(2FA Reset)"| Admin
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P41,P42,P43,P44,P45,P46,P47 process;
    class D1,D2 store;
    class Admin external;
```

---

## Feature Area 5: Mobile App Features

### DFD Level 2 - Mobile App Features

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        MobileUser["📱 Mobile User\n(Flutter App)"]
    end
    
    subgraph MOBILE["5.0 Mobile App Features"]
        P51["5.1\nAccount\nEnrollment Flow"]
        P52["5.2\nTOTP Code\nDisplay & Countdown"]
        P53["5.3\nMulti-Account\nManagement"]
        P54["5.4\nSettings\n(Period, Algorithm)"]
        P55["5.5\nLocal Storage\n(Encrypted)"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\ntotp_credentials\n(via API)")]
        D2[("D2\nRedis\nrate limits\n(via API)")]
        D3[("D3\nLocal Device\nSQLite/SharedPrefs\n(accounts, settings)")]
    end
    
    %% Enrollment Flow
    MobileUser -->|"1. Scan QR / Enter\nManual Secret"| P51
    P51 -->|"2. GET /api/mobile/enroll/pending"| D1
    P51 -->|"3. Receive Params\n(secret, period, algorithm)"| P51
    P51 -->|"4. Store Account\nLocally (Encrypted)"| D3
    P51 -->|"5. POST /api/mobile/enroll/confirm\n(totp_code)"| D1
    P51 -->|"6. Receive Success\n(2FA Activated)"| MobileUser
    
    %% TOTP Display
    MobileUser -.->|"7. App Foreground\n/ Pull to Refresh"| P52
    P52 -->|"8. Read Accounts\nfrom Local Storage"| D3
    P52 -->|"9. For Each: Generate\nTOTP + Countdown"| P52
    P52 -->|"10. Render UI:\nCode + Timer + Account Name"| MobileUser
    
    %% Multi-Account
    MobileUser -->|"11. Add/Edit/Delete\nAccounts"| P53
    P53 -->|"12. CRUD Local\nAccounts"| D3
    P53 -->|"13. Sync with\nBackend (optional)"| D1
    P53 -->|"14. Updated List"| MobileUser
    
    %% Settings
    MobileUser -->|"15. Change Period\n(15/30/45/60s)"| P54
    P54 -->|"16. Update Local\nSettings"| D3
    P54 -->|"17. Change Algorithm\n(SHA1/256/512)"| P54
    P54 -->|"18. Update Local\nSettings"| D3
    P54 -->|"19. Updated Config"| MobileUser
    
    %% Local Storage
    P55 -->|"20. Encrypt/Decrypt\nAccounts (AES-GCM)"| D3
    P55 -->|"21. Persist\nSettings"| D3
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P51,P52,P53,P54,P55 process;
    class D1,D2,D3 store;
    class MobileUser external;
```

---

## Feature Area 6: Security Infrastructure

### DFD Level 2 - Security Infrastructure

```mermaid
flowchart TB
    subgraph EXT["External Entities"]
        Docker["🐳 Docker Host\n(Orchestration)"]
        DevOps["👨‍💻 DevOps\n(Secrets Management)"]
    end
    
    subgraph SEC["6.0 Security Infrastructure"]
        P61["6.1\nEncryption Service\n(AES-256-GCM + HKDF)"]
        P62["6.2\nKey Management\n(Versioning, Rotation)"]
        P63["6.3\nJWT Service\n(Signing, Verification)"]
        P64["6.4\nRate Limiting\n(IP + Account based)"]
        P65["6.5\nCORS & Security\nHeaders"]
        P66["6.6\nSecret Generation\n& Validation"]
    end
    
    subgraph DB["Data Stores"]
        D1[("D1\nMariaDB\nEncrypted Data")]
        D2[("D2\nRedis\nRate Limit Windows,\nBlacklists, Used Codes")]
        D3[("D3\nIn-Memory\nMaster Keys,\nJWT Secrets")]
        D4[("D4\nEnv Files\n(.env - Build Time)")]
    end
    
    %% Encryption Service
    DevOps -->|"1. Provide Master Keys\nTOTP_MASTER_KEY_V2\nJWT_SECRET_BASE64"| D4
    D4 -->|"2. Load at Startup"| P61
    D4 -->|"3. Load at Startup"| P63
    P61 -->|"4. HKDF-SHA256\nDerive Key per Version"| D3
    P61 -->|"5. AES-256-GCM\nEncrypt/Decrypt\nAAD: totp:{id}:v{ver}"| D1
    P61 -->|"6. Version in\nCiphertext Header"| D1
    
    %% Key Management
    DevOps -->|"7. Rotate Keys\nNew Version"| P62
    P62 -->|"8. Store New Key\nVersion in Memory"| D3
    P62 -->|"9. Re-encrypt on Read\n(transparent migration)"| D1
    P62 -->|"10. Maintain Old Keys\nfor Decryption"| D3
    
    %% JWT Service
    P63 -->|"11. Sign Access Token\n(HS256, 5 min)"| D3
    P63 -->|"12. Sign Refresh Token\n(HS256, 7 days)"| D3
    P63 -->|"13. Verify Signature\n+ Expiry + Claims"| D3
    P63 -->|"14. Token Refresh\nRotation + Blacklist"| D2
    
    %% Rate Limiting
    P64 -->|"15. Login: Key=IP\nWindow=15min, Max=5"| D2
    P64 -->|"16. TOTP Confirm:\nKey=adminId\nWindow=1hr, Max=10"| D2
    P64 -->|"17. TOTP Verify:\nKey=adminId\nWindow=1hr, Max=20"| D2
    P64 -->|"18. Sliding Window\n(Redis Sorted Sets)"| D2
    
    %% CORS & Headers
    P65 -->|"19. Allowed Origins\n(CORS_ALLOWED_ORIGINS)"| P65
    P65 -->|"20. Security Headers:\n  X-Content-Type-Options\n  X-Frame-Options\n  Content-Security-Policy"| P65
    P65 -->|"21. Cookie Config:\n  HttpOnly, Secure,\n  SameSite=Strict"| P65
    
    %% Secret Validation
    DevOps -->|"22. Generate Secrets\nopenssl rand -base64 32"| P66
    P66 -->|"23. Validate:\n  - Base64 Standard\n  - Min 32 bytes\n  - No URL-safe chars"| P66
    P66 -->|"24. Write to .env\n(chmod 600)"| D4
    
    Docker -->|"25. Health Checks\nMariaDB, Redis, Spring"| D1
    Docker -->|"26. Health Checks"| D2
    Docker -.->|"27. Network Isolation\ntotp-net bridge"| P65
    
    classDef process fill:#dbeafe,stroke:#3b82f6,stroke-width:2px;
    classDef store fill:#fce7f3,stroke:#ec4899,stroke-width:2px;
    classDef external fill:#fef3c7,stroke:#f59e0b,stroke-width:2px;
    class P61,P62,P63,P64,P65,P66 process;
    class D1,D2,D3,D4 store;
    class Docker,DevOps external;
```

---

## Data Dictionary

### External Entities

| ID | Name | Description |
|----|------|-------------|
| E1 | Admin User (Web) | Authenticated administrator accessing the web admin panel via browser |
| E2 | Mobile User | End user with Flutter authenticator app on Android/emulator |
| E3 | Docker Host | Infrastructure orchestrating containers, networks, volumes |
| E4 | DevOps Engineer | Manages secrets, deployment, key rotation |

### Processes (Level 2 Decomposition)

| ID | Name | Parent | Description |
|----|------|--------|-------------|
| 1.1 | Login Process | 1.0 | Validate credentials, issue JWT access + refresh tokens |
| 1.2 | Token Refresh | 1.0 | Rotate refresh token, issue new access token |
| 1.3 | Logout/Revoke | 1.0 | Blacklist refresh token, clear cookie |
| 1.4 | Access Control | 1.0 | Verify JWT, check RBAC permissions |
| 1.5 | Rate Limit Check | 1.0 | Check/increment IP-based login attempt counter |
| 2.1 | Generate Secret & QR | 2.0 | Create random secret, build otpauth URI, generate QR code |
| 2.2 | Store Encrypted Secret | 2.0 | Encrypt with AES-256-GCM+HKDF, store with confirmed=false |
| 2.3 | Verify TOTP & Activate | 2.0 | Verify mobile TOTP, check replay, set confirmed=true |
| 2.4 | Cancel Enrollment | 2.0 | Delete pending credential |
| 2.5 | Check Enrollment Status | 2.0 | Return 2FA status (confirmed, enabled) |
| 3.1 | Generate TOTP Code | 3.0 | Mobile: HMAC-SHA{1/256/512}, truncate to 6 digits |
| 3.2 | Verify TOTP Code | 3.0 | Backend: decrypt secret, generate expected, constant-time compare |
| 3.3 | Replay Protection | 3.0 | Track used codes in Redis with TTL=period |
| 3.4 | Rate Limit Verification | 3.0 | Per-account limits on verification attempts |
| 4.1 | List Admins | 4.0 | Paginated, filtered list with 2FA status |
| 4.2 | Create Admin | 4.0 | Hash password, insert admin + role |
| 4.3 | Update Admin | 4.0 | Modify admin, optionally invalidate sessions |
| 4.4 | Delete Admin | 4.0 | Soft/hard delete, invalidate sessions |
| 4.5 | Assign/Change Role | 4.0 | Update role assignment |
| 4.6 | View 2FA Status | 4.0 | Read credential status |
| 4.7 | Reset 2FA | 4.0 | Admin-initiated credential deletion |
| 5.1 | Account Enrollment Flow | 5.0 | Mobile: fetch pending → store locally → confirm |
| 5.2 | TOTP Display & Countdown | 5.0 | Generate and display codes with timer |
| 5.3 | Multi-Account Management | 5.0 | CRUD local accounts, optional backend sync |
| 5.4 | Settings | 5.0 | Configure period (15/30/45/60s) and algorithm |
| 5.5 | Local Storage | 5.0 | Encrypted persistence of accounts/settings |
| 6.1 | Encryption Service | 6.0 | AES-256-GCM + HKDF-SHA256 with versioned keys |
| 6.2 | Key Management | 6.0 | Versioning, rotation, transparent re-encryption |
| 6.3 | JWT Service | 6.0 | HS256 signing, verification, refresh rotation |
| 6.4 | Rate Limiting | 6.0 | Sliding window (Redis sorted sets) for IP/account |
| 6.5 | CORS & Security Headers | 6.0 | Origin validation, security headers, cookie config |
| 6.6 | Secret Generation & Validation | 6.0 | OpenSSL-based generation, Base64 validation |

### Data Stores

| ID | Name | Type | Description | Tables/Keys |
|----|------|------|-------------|-------------|
| D1 | MariaDB | Relational DB | Primary persistent storage | `admins`, `roles`, `totp_credentials`, `refresh_tokens` |
| D2 | Redis | In-Memory KV | Sessions, rate limits, blacklists, used codes | `sessions`, `refresh_token_blacklist`, `rate_limit:*`, `used_totp_codes:*` |
| D3 | In-Memory | Application Memory | Runtime secrets (never persisted) | `JWT_SECRET_BASE64`, `TOTP_MASTER_KEY_V1`, `TOTP_MASTER_KEY_V2`, ... |
| D4 | Env Files | File System | Build-time configuration | `.env` (chmod 600) |
| D5 | Local Device | Mobile Storage | Encrypted local account storage | SQLite/SharedPreferences (AES-GCM encrypted) |

### Key Data Elements

| Element | Description | Classification |
|---------|-------------|----------------|
| `username` | Admin login identifier | PII |
| `password_hash` | BCrypt hashed password | Secret |
| `refresh_token` | Opaque token for session renewal | Secret |
| `access_token` | JWT (5 min expiry) | Token |
| `totp_secret` | 20-byte random (Base32 encoded) | **Highly Sensitive** |
| `encrypted_totp_secret` | AES-256-GCM ciphertext + IV + tag | Encrypted |
| `totp_code` | 6-digit time-based code | Transient Secret |
| `otpauth_uri` | `otpauth://totp/issuer:account?secret=...` | Contains Secret |
| `qr_code_png` | PNG image of QR code | Contains Secret |
| `master_key_vN` | Base64 32+ byte encryption key | **Master Secret** |
| `jwt_secret` | Base64 32+ byte signing key | **Master Secret** |

---

## Diagram Conventions

- **External Entities**: 👤 Users, 📱 Mobile, 🐳 Infrastructure (Yellow)
- **Processes**: Numbered by feature area (Blue)
- **Data Stores**: D1=MariaDB, D2=Redis, D3=In-Memory, D4=Files, D5=Mobile (Pink)
- **Data Flows**: Numbered arrows showing sequence
- **Trust Boundaries**: 
  - Solid lines = Trusted internal
  - Dashed lines = Cross-boundary (mobile ↔ backend)
  - Dotted lines = Optional/async

---

*Generated for TOTP 2FA Authentication System - DFD Level 2 Analysis*