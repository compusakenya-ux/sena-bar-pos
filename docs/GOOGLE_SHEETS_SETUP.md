# SENA-BAR v1.2 — Google Drive & Google Sheets Setup (5 Minutes, Free, Zero Firebase)

**SENA-BAR v1.2** works **100% offline out-of-the-box** using its local Room SQLite database and CSV backups.
To enable **automatic cloud backup and multi-tab syncing to a bar or restaurant owner's Google Drive / Google Sheets**, create one free Google Cloud Android OAuth 2.0 Client ID for your APK signing key (no Firebase project or billing card needed).

## Step 1: Get Your APK Signing SHA-1 Fingerprint
From PowerShell on your Windows machine:
```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
```
*(For production deployments across multiple bar/restaurant venues, create a dedicated release keystore and use its SHA-1 instead.)*

## Step 2: Enable Google Drive & Google Sheets APIs
1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a project (e.g., `SenaBar-POS`).
2. Go to **APIs & Services -> Library** and enable:
   - **Google Drive API**
   - **Google Sheets API**

## Step 3: Configure OAuth Consent Screen
1. Go to **APIs & Services -> OAuth consent screen** (Google Auth Platform).
2. Choose **External** (so each venue owner can sign in with their own `@gmail.com` or Google Workspace account).
3. Add scopes:
   - `https://www.googleapis.com/auth/drive.file`
   - `https://www.googleapis.com/auth/spreadsheets`
   - `https://www.googleapis.com/auth/userinfo.email`
4. While in Testing mode, add each venue owner's Gmail address under **Test Users** (up to 100 venues immediately without verification), or submit for verification when scaling further.

## Step 4: Create Android OAuth 2.0 Client ID
1. Go to **APIs & Services -> Credentials -> Create Credentials -> OAuth client ID**.
2. Application type: **Android**.
3. Package name: `com.senabar.pos`
4. SHA-1 certificate fingerprint: paste the SHA-1 from Step 1.
5. Click **Create** — Google Play Services automatically matches your installed APK by Package Name + SHA-1 (no client secret is stored in the APK).

## Step 5: Connect Inside SENA-BAR v1.2 (Manager Only)
1. Sign in as **Manager** -> open **Branch & Google Sheets Sync**.
2. Tap **Connect & Create Sheet** and sign in with the venue owner's Google Account.
3. SENA-BAR v1.2 automatically creates the Google Drive backup folder (`SENA-BAR POS Backups/<Branch>`) and a multi-tab Google Sheet (`Products`, `Sales`, `SaleItems`, `StockMovements`, `Users`, `AuditLogs`, `BranchSummary` — plus branch metadata) capturing bar/kitchen stations, table/tab numbers, kitchen order statuses, 4-role staff accounts, and audit logs.
4. To connect a **2nd bar counter tablet or kitchen KDS tablet** at the same venue, paste that Sheet's ID into **Existing Google Sheet ID -> Link**.
