# SENA-BAR v1.2 — Bar & Restaurant USB ADB Deployment Guide

You can install **one single universal APK** (`com.senabar.pos`, version `1.2`) onto Android phones or tablets for any bar, lounge, pub, nyama choma joint, sports bar, or hotel restaurant across Kenya.

## 1. Preparing the Bar / Restaurant Android Phone or Tablet
1. Open **Settings -> About Phone** and tap **Build Number** 7 times until *"You are now a developer!"* appears.
2. Open **Settings -> System -> Developer Options** and turn ON **USB Debugging**.
   - **Xiaomi / Redmi / Poco**: Also enable **Install via USB** and **USB Debugging (Security Settings)**.
   - **Tecno / Infinix / Itel**: Enable **USB Debugging** and accept the RSA fingerprint prompt when plugged into your laptop.
3. Connect the device to your Windows PC via USB data cable and tap **Always allow from this computer -> Allow**.

## 2. Install via USB ADB (One Click)
Run from the project folder in PowerShell (or double-click `scripts\install-via-adb.bat`):
```powershell
.\scripts\install-via-adb.ps1
```
To install a pre-built APK directly onto another counter phone, waiter tablet, or kitchen display tablet without rebuilding:
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## 3. On-Site Branch Provisioning (Per Bar / Restaurant)
When **SENA-BAR v1.2** launches for the first time on a new venue's device:
1. Enter the venue's **Business Name**, **Business Type** (`Bar & Grill`, `Lounge & Club`, `Sports Bar`, `Pub & Restaurant`, or `Hotel Bar`), **Branch Name**, **Location**, **Phone**, and optional **KRA PIN / M-Pesa Till / Paybill**.
2. Create the initial **Manager** account (Name + 4-6 digit PIN), and optionally set starter PINs for **Supervisor**, **Waiter**, and **Chef / Kitchen**.
3. Choose whether to load the **Kenyan Bar & Restaurant Starter Menu** (Kenyan beer brands, spirits/tots, wines/cocktails, soft drinks, nyama choma, fish & mains, and sides in KES) or start with a blank menu.
4. Go to **Users & Roles** to configure staff across all **4 Hospitality Roles**:
   - **Manager (`MANAGER`)**: Full control — branch setup, user management, cost/margin & full financial reports, stock/menu pricing, voids/discounts, POS, KDS, audit trail, Google Drive/Sheets sync & CSV backup.
   - **Supervisor (`SUPERVISOR`)**: Floor & shift supervision — POS sales, table/tab management, KDS monitoring, void/refund approval & PIN override, shift discounts, stock receiving/edits, shift sales reports, audit trail view.
   - **Waiter (`WAITER`)**: Front-of-house service — POS order taking, table/tab open & settle, send bar/kitchen tickets, print/share receipts, view own shift sales; voids/discounts require **Supervisor/Manager PIN override**.
   - **Chef / Kitchen (`CHEF_KITCHEN`)**: Kitchen Display System (KDS) — view incoming food/grill tickets, progress `PENDING -> PREPARING -> READY -> SERVED`, and 86 (mark out-of-stock) kitchen dishes in real time.
5. Go to **Branch & Google Sheets Sync** to connect the owner's Google Account and auto-create their Branch Google Sheet (or run 100% offline with **Export Full Offline CSV Backup**).

## 4. Security, Receipt Footer, Immutability & Offline Reliability
- **Receipt Footer**: Every printed, thermal, Kitchen Order Ticket (KOT), and WhatsApp/shared receipt displays `Poughkeepsie Limited-All Rights Reserved`.
- **Zero Firebase dependency**: All data is stored locally in an offline-first Room SQLite database (`SenaBarDatabase`), with optional direct Google Drive & Google Sheets sync.
- **No unencrypted cloud auto-backup**: `backup_rules.xml` and `data_extraction_rules.xml` exclude local SQLite databases and PIN hashes from Android Auto Backup; cleartext HTTP traffic is disabled.
- **Immutable Ledger & SHA-256 Audit Chain**: Completed sales, voids/reversals, PIN overrides, kitchen 86/status updates, stock/price edits, user role changes, and login attempts are recorded in a tamper-evident hash chain.
