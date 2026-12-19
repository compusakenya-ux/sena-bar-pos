param(
  [ValidateSet("debug", "release")]
  [string]$Variant = "debug",
  [string]$DeviceSerial = "",
  [switch]$BuildOnly
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot

# Auto-detect JDK (falls back to Android Studio bundled JBR on Windows)
if (-not $env:JAVA_HOME) {
  $jbrPath = "C:\Program Files\Android\Android Studio\jbr"
  if (Test-Path $jbrPath) {
    $env:JAVA_HOME = $jbrPath
    $env:PATH = "$jbrPath\bin;$env:PATH"
    Write-Host "Using Android Studio JBR: $jbrPath" -ForegroundColor Cyan
  } else {
    Write-Error "JAVA_HOME is not set and Android Studio JBR was not found. Please install JDK 17+ or Android Studio."
  }
}

Push-Location $ProjectRoot
try {
  $task = if ($Variant -eq "release") { ":app:assembleRelease" } else { ":app:assembleDebug" }
  Write-Host "Building SENA-BAR v1.2 APK ($task)..." -ForegroundColor Green
  & .\gradlew.bat $task
  if ($LASTEXITCODE -ne 0) { throw "Gradle build failed with exit code $LASTEXITCODE." }

  $apkPath = if ($Variant -eq "release") {
    Join-Path $ProjectRoot "app\build\outputs\apk\release\app-release-unsigned.apk"
  } else {
    Join-Path $ProjectRoot "app\build\outputs\apk\debug\app-debug.apk"
  }

  if (-not (Test-Path $apkPath)) {
    throw "Expected APK not found at: $apkPath"
  }

  Write-Host "APK built successfully: $apkPath" -ForegroundColor Green
  if ($BuildOnly) { return }

  # Locate adb
  $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
  if (-not $adb -and $env:ANDROID_HOME) {
    $candidate = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
    if (Test-Path $candidate) { $adb = $candidate }
  }
  if (-not $adb) {
    $sdkCandidate = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
    if (Test-Path $sdkCandidate) { $adb = $sdkCandidate }
  }
  if (-not $adb) {
    throw "adb.exe not found in PATH, ANDROID_HOME\platform-tools, or LocalAppData\Android\Sdk\platform-tools."
  }

  Write-Host "`nChecking connected USB Android devices..." -ForegroundColor Cyan
  $devicesOut = & $adb devices
  $devicesOut | ForEach-Object { Write-Host $_ }

  $onlineDevices = @($devicesOut | Where-Object { $_ -match "\tdevice$" })
  if ($onlineDevices.Count -eq 0) {
    Write-Warning @"
No authorized Android device detected over USB!
Quick checklist on the bar/restaurant Android phone or tablet:
  1. Go to Settings -> About Phone -> tap 'Build Number' 7 times.
  2. Go to Settings -> System -> Developer Options -> enable 'USB Debugging'.
  3. On Xiaomi/Redmi/Tecno/Infinix: also enable 'Install via USB' if shown.
  4. Connect USB cable and tap 'Allow USB Debugging' on the device screen.
Then re-run: .\scripts\install-via-adb.ps1
"@
    exit 1
  }

  $adbArgs = @()
  if ($DeviceSerial) { $adbArgs += @("-s", $DeviceSerial) }
  $adbArgs += @("install", "-r", $apkPath)

  Write-Host "`nInstalling SENA-BAR v1.2 via USB ADB..." -ForegroundColor Green
  & $adb @adbArgs
  if ($LASTEXITCODE -ne 0) { throw "adb install failed with exit code $LASTEXITCODE." }

  Write-Host "`nInstalled successfully! Launching SENA-BAR v1.2..." -ForegroundColor Green
  $launchArgs = @()
  if ($DeviceSerial) { $launchArgs += @("-s", $DeviceSerial) }
  $launchArgs += @("shell", "monkey", "-p", "com.senabar.pos", "-c", "android.intent.category.LAUNCHER", "1")
  & $adb @launchArgs | Out-Null
  Write-Host "Done! Complete the Bar & Restaurant Branch Setup Wizard on the device." -ForegroundColor Green
} finally {
  Pop-Location
}
