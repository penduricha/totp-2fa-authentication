# 🔐 TOTP 2FA Authentication

**Tiếng Việt:** [README.md](README.md) | **English Version**

Admin login system with **Two-Factor Authentication using TOTP** (time-based 6-digit codes like Google Authenticator), running entirely with **Docker**.

| Component | Role | Technology |
|---|---|---|
| `be-web-admin` | Login API, TOTP issuance/verification, JWT | Spring Boot, MariaDB, Redis |
| `fe_web_admin` | Admin web: login, enable/disable 2FA | Vue, Vite, Nginx |
| `app_mobile` | **Authenticator App**: stores secret keys and generates 6-digit codes | Flutter (web or Android APK) |

## 📑 Table of Contents

1. [Architecture and Ports](#-architecture-and-ports)
2. [Login and 2FA Activation Flow](#-login-and-2fa-activation-flow)
3. [System Requirements & Docker Installation](#-system-requirements--docker-installation)
   - [On Windows 10](#on-windows-10)
   - [Docker Installation on Linux or WSL 2 (Including User Permissions)](#docker-installation-on-linux-or-wsl-2-including-user-permissions)
4. [Clone Repository & Run Containers via Script](#-clone-repository--run-containers-via-script)
   - [Running via Bash Script (`./build-containers.sh`) on Linux/WSL/macOS](#running-via-bash-script-build-containerssh-on-linuxwslmacos)
   - [Running on Windows (`.bat` / `.ps1`)](#running-on-windows-bat--ps1)
5. [Script Command Reference](#-script-command-reference)
6. [Step-by-Step 2FA Demo](#-step-by-step-2fa-demo)
7. [Android Emulator & LAN Access](#-android-emulator--lan-access)
8. [`.env` Configuration](#-env-configuration)
9. [Troubleshooting on Windows](#-troubleshooting-on-windows)
10. [Folder Structure](#-folder-structure)
11. [Security Notes](#-security-notes)

---

## 🧭 Architecture and Ports

```mermaid
flowchart LR
    subgraph PC["💻 Your Machine (Windows 10)"]
        B1["🌐 Browser<br/>Vue web admin"]
        B2["🌐 Browser<br/>Flutter web"]
        EMU["📱 Android emulator<br/>Flutter app (APK)"]
    end

    subgraph DK["🐳 Docker Desktop · totp-net network"]
        VUE["vue-web<br/>Nginx :5374"]
        FLW["flutter-web<br/>Nginx :5375"]
        SPR["spring-app<br/>Spring Boot :8081<br/>context-path /api"]
        DB[("mariadb<br/>:3307")]
        RD[("redis<br/>:6380")]
    end

    B1 -->|"localhost:5374"| VUE
    B2 -->|"localhost:5375"| FLW
    EMU -->|"10.0.2.2:8081"| SPR
    VUE -->|"/api/ proxy"| SPR
    FLW -->|"/api/ proxy"| SPR
    SPR -->|"JDBC"| DB
    SPR -->|"tokens, temp keys, fail counts"| RD
```

### Port Table

| Port | Container | Exposed To | Purpose |
|:---:|---|---|---|
| **5374** | `vue-web` | All host addresses | Admin web (Vue). Nginx proxies `/api/` to Spring Boot |
| **5375** | `flutter-web` | All host addresses | Flutter app on browser. Nginx proxies `/api/` to Spring Boot |
| **8081** | `spring-app` | All host addresses | Direct API (`/api/...`). Android emulator calls via `10.0.2.2:8081` |
| **3307** | `mariadb` | `127.0.0.1` only | Database (not default 3306) |
| **6380** | `redis` | `127.0.0.1` only | Redis (not default 6379) |

> [!NOTE]
> All 5 ports must be **free** on the host before running. The `up` command auto-checks and warns. MariaDB and Redis only bind to `127.0.0.1` so other machines on LAN cannot access them directly.

---

## 🔄 Login and 2FA Activation Flow

### Login (single request flow)

`POST /api/web/admin/auth/login` receives `adminId` + `password`; if 2FA is required, web completes via `POST /api/web/admin/auth/login/totp` with `challengeId` + `totpCode`:

```mermaid
flowchart TD
    A["Web login: adminId + password"] --> B{"BCrypt password correct?"}
    B -- No --> X1["BAD_CREDENTIALS<br/>generic message"]
    B -- Yes --> C{"Admin has 2FA enabled?"}
    C -- Not yet --> OK["Issue short-lived access token<br/>refresh token in HttpOnly cookie"]
    C -- Yes --> D["Create random challenge<br/>TTL 3 min, bound to IP"]
    D --> T["POST challengeId + TOTP code<br/>password NOT sent again"]
    T --> E{"Code valid, not replayed<br/>and challenge unused?"}
    E -- Yes --> OK
    E -- No --> F{"Hit attempt limit?"}
    F -- Yes --> L["LOCKED<br/>rate-limit by IP/account"]
    F -- No --> T
```

Web never resends the password at the TOTP step. Mobile app uses its own login endpoint. Web refresh token is stored in an `HttpOnly; SameSite=Strict` cookie and rotates only once; web access token lives only in JavaScript memory. Every failed login is rate-limited by IP; TOTP codes also have per-account limits. Refresh/logout cookies are accepted only from exact allowlist origins; set `AUTH_COOKIE_SECURE=true` when serving via HTTPS. Docker web calls API via same-origin path `/api/web`, proxied by Nginx to Spring to avoid mixed content and `localhost` URLs in the browser.

Only after the password is verified does the server count TOTP failures, so an attacker without the password cannot deliberately lock an admin account.

### Enable 2FA (3 phases)

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant W as Vue web (5374)
    participant S as Spring Boot (8081)
    participant R as Redis
    participant D as MariaDB
    participant M as Flutter App (Authenticator)

    Note over A,M: Phase 1: generate key on web
    A->>W: Open 2FA activation popup
    W->>S: POST /api/web/admin/2fa/enrollment
    S->>R: Store Base32 secret temporarily
    S-->>W: secretKey for admin to view

    Note over A,M: Phase 2: write key, await confirmation
    A->>W: Click Activate
    W->>S: POST /api/web/admin/2fa/enrollment/activate
    S->>D: Write AES-GCM encrypted key, confirmed = false
    W-->>A: Status: Pending confirmation (max 10 min)

    Note over A,M: Phase 3: confirm on app
    A->>M: Enter secretKey into Enter secret key popup
    M->>S: GET /api/mobile/admin/2fa/enrollment/pending
    S-->>M: algorithm, digits, periodSeconds (NO secret returned)
    M->>M: Auto-generate 6-digit code from key + current time
    M->>S: POST /api/mobile/admin/2fa/enrollment/confirm
    S->>D: confirmed = true
    S-->>W: ENABLED event, web auto-switches to Activated
```

- Algorithm `HmacSHA256`, 6 digits, period **15 / 30 / 45 / 60 seconds** (chosen at step 1, default 30).
- Server **never sends the secret to the app**: the secret is manually entered by the admin from the web screen.
- Calling `confirm` incorrectly 5 times deletes the pending setup; admin must click Activate again on web.
- Disable 2FA: delete TOTP in app, call `POST /api/mobile/admin/2fa/disable` with current code.

---

---

## 💻 System Requirements & Docker Installation

### On Windows 10

| Requirement | Details |
|---|---|
| **Windows 10 64-bit** | Version 22H2 (build 19045) or later. Docker only supports Windows versions still within Microsoft's support lifecycle |
| **Docker Desktop** | **WSL 2** backend, **Linux containers** mode. Virtualization must be enabled in BIOS/UEFI, 8 GB RAM minimum. See [official requirements](https://docs.docker.com/desktop/setup/install/windows-install/) |
| **Git for Windows** | For cloning the repo |
| **PowerShell 5.1** | Built into Windows 10, no extra install needed |
| **Internet Connection** | First build downloads Gradle, npm, Flutter SDK — can take a while. Subsequent runs are fast due to cache |

Quick check in PowerShell:

```powershell
docker --version
docker compose version
git --version
```

### Docker Installation on Linux or WSL 2 (Including User Permissions)

Applies to **Ubuntu / Debian / WSL 2 (Ubuntu/Debian mode)**:

#### 1. Install Docker and Docker Compose v2

```bash
# Update package list and install docker, docker compose plugin, git
sudo apt update
sudo apt install -y docker.io docker-compose-v2 git
```

*(Alternatively, use Docker's official convenience script: `curl -fsSL https://get.docker.com | sh`)*

#### 2. Enable and Start Docker Service

- **On standard Linux (Systemd):**
  ```bash
  sudo systemctl enable --now docker
  ```
- **On WSL 2 (if docker service is not automatically started):**
  ```bash
  sudo service docker start
  ```

#### 3. Add Current User to `docker` Group (Run Docker without `sudo`)

By default, only `root` or users with `sudo` privileges can run `docker` commands. Add your current user to the `docker` group:

```bash
sudo usermod -aG docker $USER
```

> ⚠️ **IMPORTANT NOTE:**
> After running `usermod`, you must **log out and log back in** (or run `newgrp docker`) for the new group membership to take effect in your current terminal session.

#### 4. Verify Docker Installation and Permissions

```bash
docker --version
docker compose version
docker info
```
If `docker info` prints system details **without requiring `sudo`** or throwing `Permission denied`, your environment is ready!

---

## 🚀 Clone Repository & Run Containers via Script

### Running via Bash Script (`./build-containers.sh`) on Linux/WSL/macOS

#### Step 1: Clone the repository
```bash
git clone https://github.com/penduricha/totp-2fa-authentication.git
cd totp-2fa-authentication
```

#### Step 2: Make the script executable
```bash
chmod +x build-containers.sh
```

#### Step 3: Initialize environment config file `.env`
Create `be-web-admin/.env` containing secure random secrets (`MARIADB_PASSWORD`, `REDIS_PASSWORD`, `TOTP_MASTER_KEY_V2`, `JWT_SECRET_BASE64`):
```bash
./build-containers.sh init
```

#### Step 4: Build and start all 5 Containers
```bash
./build-containers.sh up
```
This command automatically creates the Docker network `totp-net`, verifies ports (8081, 5374, 5375, 3307, 6380), builds images, and starts all 5 containers: `mariadb`, `redis`, `spring-app`, `vue-web`, `flutter-web`.

*(Alternatively, if you prefer standard Docker Compose directly from the root directory):*
```bash
docker compose up -d --build
```

#### Step 5: Common container management commands (from `run.txt`)
- **Check container status in `totp-net`:**
  ```bash
  ./build-containers.sh ps
  ```
- **View Spring Boot (Backend) logs:**
  ```bash
  ./build-containers.sh logs
  # Or view logs for a specific container (e.g. vue-web):
  ./build-containers.sh logs vue-web
  ```
- **Stop containers (keep MariaDB & Redis data):**
  ```bash
  ./build-containers.sh down
  ```
- **Stop containers and delete ALL DB/Redis data & Docker network:**
  ```bash
  ./build-containers.sh clean
  ```

---

### Running on Windows (`.bat` / `.ps1`)

**Step 1. Clone** (always outside folders needing Admin rights, e.g., `C:\dev`):

```powershell
git clone https://github.com/penduricha/totp-2fa-authentication.git
cd totp-2fa-authentication
```

**Step 2. Open Docker Desktop** and wait until it says *Engine running*.

**Step 3. Create config file** `be-web-admin\.env` (contains passwords and keys, **do not commit**):

```powershell
.\build-containers.bat init
```

Linux/macOS: `./build-containers.sh init`. Both commands only create a new `.env` file; they do **not** overwrite existing config/volumes.

**Step 4. Check machine then run:**

```powershell
.\build-containers.bat doctor     # checks Docker, .env, 5 ports, line endings
.\build-containers.bat up -Open   # build + run 5 containers, auto-opens browser
```

**Step 5. Open browser:**

| Page | URL |
|---|---|
| Admin Web (Vue) | <http://localhost:5374> |
| Flutter App (web) | <http://localhost:5375> |
| Spring Boot API | <http://localhost:8081/api> |

Login with the [demo accounts](#demo-accounts) below.

> [!TIP]
> Run directly via PowerShell: `powershell -ExecutionPolicy Bypass -File .\build-containers.ps1 up`. The `.bat` file auto-adds `-ExecutionPolicy Bypass` for that run. Running `.\build-containers.bat` without arguments shows a **menu** to pick commands.

### Demo Accounts

On first run (when database is empty) the system auto-creates 10 demo admins, **all with password `1234`**:

| Group | Admin IDs (`adminId`) |
|---|---|
| Course 1 | `2500021771`, `2500021772`, `2500021773`, `2500021774`, `2500021775` |
| Course 2 | `2600021781`, `2600021782`, `2600021783`, `2600021784`, `2600021785` |

Quick API login test (account has no 2FA yet, returns token immediately):

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:5374/api/web/admin/auth/login `
  -ContentType 'application/json' `
  -Body '{"adminId":2500021771,"password":"1234"}'
```

---

## 🧰 Script Command Reference

`build-containers.bat` is just a launcher for `build-containers.ps1`. Both accept the same arguments.

| Command | Purpose |
|---|---|
| `init` | Create `be-web-admin\.env` with random passwords and keys. Add `-Force` to regenerate (old file saved as `.env.bak`) |
| `doctor` | Check Docker, Linux containers, RAM, `.env`, line endings, 5 ports |
| `up` | Build and run 5 containers in order: backend, Vue, Flutter. Add `-Open` to launch browser |
| `build` | Build images only |
| `ps` | Show container status |
| `logs [name]` | View logs, default `spring-app`. Example: `logs vue-web`. Exit with `Ctrl+C` |
| `down` | Stop and remove containers, **keep** MariaDB and Redis data |
| `clean` | Like `down` but **also deletes data** and `totp-net` network. Prompts for confirmation; add `-Force` to skip |
| `restart` | `down` then `up` |
| `apk` | Build `app_mobile\dist\app-debug.apk` for Android emulator |
| `fix-eol` | Convert Dockerfiles from CRLF to LF (see [troubleshooting](#-troubleshooting-on-windows)) |

Parameters: `-PublicHost <address>` (default `localhost`), `-Open`, `-Force`.

Container names: `mariadb`, `redis`, `spring-app`, `vue-web`, `flutter-web`. Data lives in volumes `totp-backend_mariadb-data` and `totp-backend_redis-data`.

On Linux/macOS, fresh install uses `./build-containers.sh init` once then `./build-containers.sh up`. The `init` command only creates `.env` when no file or volume exists; it never overwrites existing config/data.

---

## 📲 Step-by-Step 2FA Demo

1. Open <http://localhost:5374>, login `2500021771` / `1234` (no 2FA yet, logs in directly).
2. Go to admin info page, open **Enable 2FA** popup, pick period (default 30s). Web displays the **secret key** (Base32 string).
3. Click **Activate**: web changes to *Pending confirmation* (~10 minutes left).
4. Open Flutter app at <http://localhost:5375> (or APK on emulator), login with **same account**, go to Authenticator screen, enter the secret key into **Enter secret key** field and click **Activate**.
5. App auto-generates 6-digit code and sends confirmation. Web auto-switches to **Activated** without reload.
6. Log out and log in again: after correct password, web asks for **6-digit code** from app.
7. Try entering wrong code 5 times in a row to see account lock for 5 minutes (`LOCKED`).

---

## 📱 Android Emulator & LAN Access

### Run app on Android Emulator

```powershell
.\build-containers.bat up      # backend must be running first
.\build-containers.bat apk     # creates app_mobile\dist\app-debug.apk (first run is slow)
adb install -r app_mobile\dist\app-debug.apk
```

Inside the emulator, `localhost` refers to the emulator itself. The app automatically uses `10.0.2.2:8081` to call Spring Boot on the Windows host, so port **8081 must be running**.

### Access web from another machine on LAN

1. Get Windows IP (`ipconfig`, e.g., `192.168.1.10`).
2. Add frontend origins to `CORS_ALLOWED_ORIGINS` in `be-web-admin\.env` (e.g., `http://192.168.1.10:5374,http://192.168.1.10:5375`), then rerun so Spring reloads config. CORS origin must be exact scheme + host + port; no `*`.
3. Rerun with that address (address is embedded in build, so `up` again required):

   ```powershell
   .\build-containers.bat up -PublicHost 192.168.1.10
   ```

4. Open ports in Windows Firewall (PowerShell **as Administrator**):

   ```powershell
   New-NetFirewallRule -DisplayName "TOTP 2FA (5374,5375,8081)" -Direction Inbound `
     -Protocol TCP -LocalPort 5374,5375,8081 -Action Allow -Profile Private
   ```

5. From other machine open `http://192.168.1.10:5374`.

---

## 🔧 `.env` Configuration

File `be-web-admin\.env` is loaded by Docker Compose **at container runtime**; Docker build context and images do **not** contain this file. When running Spring directly, Spring Boot reads `.env` via optional import config. The `.env` file contains secrets and must be kept out of Git. Repo only publishes `be-web-admin/.env.example` as a template; the `change-me` values inside are intentionally invalid to prevent accidental runs.

| Variable | Meaning | Default / Notes |
|---|---|---|
| `IP_ADDRESS` | DB/Redis host when running Spring directly on host | `127.0.0.1`. In Docker, overridden by service names `mariadb`, `redis` |
| `SPRING_BOOT_PORT` | Spring Boot port | `8081` |
| `MARIADB_PORT` | MariaDB port (inside and outside container) | `3307` |
| `MARIADB_DBS` | Database name, auto-created on first run | `ntt_university` |
| `MARIADB_USERNAME` | DB username | **Must be `root`** (compose only creates root user) |
| `MARIADB_PASSWORD` | MariaDB root password | Required |
| `REDIS_PORT` | Redis port | `6380` |
| `REDIS_USERNAME` | Redis username | `default` |
| `REDIS_PASSWORD` | Redis password | Required |
| `REDIS_DBS` | Redis database number | `1` |
| `TOTP_MASTER_KEY_V2` | AES key (Base64 of 32 bytes) encrypting TOTP secrets in MariaDB | Required. Generate with `openssl rand -base64 32` or `init` command |
| `JWT_SECRET_BASE64` | JWT HS256 signing key (Base64 of ≥32 random bytes) | Required; `init` auto-generates. Changing key invalidates all existing JWTs |
| `CORS_ALLOWED_ORIGINS` | Comma-separated list of allowed frontend origins | Default local: ports 5374, 5375, 5173; production must use exact HTTPS origins |
| `AUTH_COOKIE_SECURE` | Set `Secure` flag on web refresh cookie | `false` for HTTP local only; production **must** be `true` behind HTTPS |
| `JPA_DDL_AUTO` | Hibernate DDL strategy | `update` |

> If you have an old `.env` from a previous version, **add** `JWT_SECRET_BASE64=$(openssl rand -base64 32)` (or equivalent CSPRNG) and verify `CORS_ALLOWED_ORIGINS`. Do not run `init -Force` on a machine with existing data unless you intentionally want to replace all passwords/keys; changing `TOTP_MASTER_KEY_V2` can make activated TOTP secrets undecryptable.

> [!WARNING]
> - **Changing `MARIADB_PASSWORD` or `REDIS_PASSWORD` after `up`** leaves old passwords in volumes; Spring Boot cannot connect to DB. Run `clean` then `up` to reinitialize.
> - **Losing or changing `TOTP_MASTER_KEY_V2`** makes activated TOTP secrets undecryptable. Back up this key safely.

Inspect data inside:

```powershell
# MariaDB (prompts for root password)
docker exec -it mariadb mariadb -uroot -p -P3307 -h127.0.0.1 ntt_university

# Redis (password already in container via REDISCLI_AUTH)
docker exec -it redis redis-cli -p 6380 -n 1 keys "*"
```

---

## 🩺 Troubleshooting on Windows

| Symptom | Cause | Fix |
|---|---|---|
| `Cannot connect to Docker engine` | Docker Desktop not running | Open Docker Desktop, wait for *Engine running* |
| `Docker is in Windows containers mode` | Docker set to Windows containers | Right-click Docker tray icon, select **Switch to Linux containers** |
| Build error like `/bin/sh^M: bad interpreter`, or `gen-env.sh` won't run | Git converted Dockerfiles to **CRLF** on clone (due to `core.autocrlf=true`) | Run `.\build-containers.bat fix-eol` then `up` again. Repo's `.gitattributes` enforces LF for Dockerfiles and `*.sh` on fresh clones |
| `bind: An attempt was made to access a socket in a way forbidden by its access permissions` | Port in Windows reserved range (Hyper-V, WinNAT) | PowerShell as Admin: `net stop winnat` then `net start winnat`. View reserved ranges: `netsh interface ipv4 show excludedportrange protocol=tcp`. Or change ports |
| `port is already allocated` or port-in-use warning | Another process (local MariaDB/Redis/Spring) holding the port | `Get-NetTCPConnection -State Listen -LocalPort 3307 | Select-Object OwningProcess`, then `Get-Process -Id <pid>` to identify and stop it |
| `Access denied for user 'root'` in `spring-app` log | `.env` password differs from old MariaDB volume | `clean` then `up` (wipes data) OR revert `.env` to old password |
| Build stops, exit code `137` | OOM in WSL 2 | Create `%UserProfile%\.wslconfig` with `[wsl2]` and `memory=6GB`, run `wsl --shutdown`, restart Docker Desktop |
| `running scripts is disabled on this system` | Execution Policy blocks `.ps1` | Use `build-containers.bat` (already `Bypass`), or `powershell -ExecutionPolicy Bypass -File .\build-containers.ps1 ...`. If repo downloaded as ZIP: `Unblock-File .\build-containers.ps1` |
| Vietnamese text garbled in console | Console font or code page | Use **Windows Terminal**, or run `chcp 65001` first |
| Web loads but API fails after changing `-PublicHost` | Old address baked into build | Run `up -PublicHost <new address>` again, then `Ctrl+F5` in browser |

View logs on error:

```powershell
.\build-containers.bat logs spring-app
.\build-containers.bat logs vue-web
.\build-containers.bat logs flutter-web
```

---

## 📁 Folder Structure

```text
totp-2fa-authentication/
├── build-containers.bat      # Windows: launcher, double-clickable
├── build-containers.ps1      # Windows: main script (PowerShell 5.1+)
├── build-containers.sh       # Linux/macOS: equivalent script
├── .gitattributes            # LF for Dockerfile/*.sh, CRLF for *.bat/*.ps1
├── be-web-admin/             # Spring Boot + MariaDB + Redis
│   ├── docker-compose.yml
│   ├── Dockerfile
│   ├── .env.example          # template, copy to .env (do not commit)
│   └── src/
├── fe_web_admin/             # Vue + Vite, Nginx port 5374
│   ├── docker-compose.yml
│   └── Dockerfile
└── app_mobile/               # Flutter: web (Nginx port 5375) + APK
    ├── docker-compose.yml
    └── Dockerfile
```

---

## 🔒 Security Notes

Current configuration is for **learning and personal demo only**. Before deploying to production:

- Change the `1234` password of demo admins.
- JWT validated centrally in Spring Security; every API requires a valid, unexpired access token that still exists in Redis. Only login and refresh endpoints are intentionally public.
- `JWT_SECRET_BASE64` and `TOTP_MASTER_KEY_V2` **must** come from environment secrets; no default keys in source code. Rotating JWT key invalidates active sessions.
- Docker Compose loads `.env` at runtime; Dockerfile does not copy secrets into images. Continue protecting `.env` and never commit it to Git. Do not put passwords/keys in `VITE_*` variables: Vite embeds them into downloadable JavaScript. Basic Auth credentials removed from frontend; if old values used elsewhere, rotate them.
- Admin CRUD test APIs (`POST/GET /api/web/admin`) and JWT cache ops are only registered when Spring profile `dev` is active; **do not enable this profile in production**.
- Ports `8081`, `5374`, `5375` are open to all addresses. Only open Firewall for trusted networks.
- Back up `TOTP_MASTER_KEY_V2` securely; keep both `TOTP_MASTER_KEY_V2` and `JWT_SECRET_BASE64` in external secret store, not in repo.
- Web no longer stores passwords or refresh tokens in JavaScript: refresh token in HttpOnly/SameSite=Strict cookie, access token only in memory and cleared on reload/logout. "Remember me" only stores admin ID. XSS can still act within open session; enforce HTTPS, `AUTH_COOKIE_SECURE=true`, strict CSP, and limit third-party scripts.
- Demo accounts `1234` and demo ports are for learning only. **Mandatory** to change defaults and configure domain/CORS before deployment.
