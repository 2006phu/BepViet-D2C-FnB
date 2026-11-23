@echo off
chcp 65001 >nul
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "try { $c=[IO.File]::ReadAllText((Join-Path (Get-Location).Path 'RUN_PROJECT.bat'),[Text.Encoding]::UTF8);$m='###POWERSHELL_'+'START###';$p=($c -split $m,2)[1];Invoke-Expression $p } catch { Write-Host ('[ERROR] ' + $_.Exception.Message) -ForegroundColor Red; exit 1 }"
set "EC=%ERRORLEVEL%"
if not "%CHECK_ONLY%"=="1" (
    echo.
    pause
)
exit /b %EC%

###POWERSHELL_START###
$ErrorActionPreference = "Continue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$root = (Get-Location).Path
$backendDir = Join-Path $root "backend"
$androidDir = Join-Path $root "android-app"
$apkRelPath = "android-app\app\build\outputs\apk\debug\app-debug.apk"
$apkAbsPath = Join-Path $root $apkRelPath
$checkOnly  = ($env:CHECK_ONLY -eq "1")

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  BepViet D2C - 1-Click Project Launcher (Backend + Android)" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "Workspace : $root"

# 1. Verify Node.js & Android SDK tools
$nodeCmd = Get-Command node -ErrorAction SilentlyContinue
$npmCmd  = Get-Command npm -ErrorAction SilentlyContinue
if (-not $nodeCmd -or -not $npmCmd) {
    Write-Host "[ERROR] Khong tim thay Node.js / npm trong PATH. Vui long cai dat Node.js (>= 22)." -ForegroundColor Red
    exit 1
}

$sdkCandidates = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path $env:LOCALAPPDATA "Android\Sdk")) | Where-Object { $_ -and (Test-Path $_) }
$sdk = $sdkCandidates | Select-Object -First 1
if (-not $sdk) {
    Write-Host "[ERROR] Khong tim thay Android SDK. Hay thiet lap ANDROID_HOME hoac cai Android SDK mac dinh." -ForegroundColor Red
    exit 1
}

$adbExe = Join-Path $sdk "platform-tools\adb.exe"
$emuExe = Join-Path $sdk "emulator\emulator.exe"
if (-not (Test-Path $adbExe)) {
    Write-Host "[ERROR] Khong tim thay adb.exe tai: $adbExe" -ForegroundColor Red
    exit 1
}

$avds = @()
if (Test-Path $emuExe) {
    $avds = @(& $emuExe -list-avds 2>$null | ForEach-Object { $_.Trim() } | Where-Object { $_ })
}

Write-Host "[OK] Node.js  : $($nodeCmd.Source) ($(& node -v))"
Write-Host "[OK] SDK      : $sdk"
Write-Host "[OK] adb.exe  : $adbExe"
Write-Host "[OK] Emulator : $(if (Test-Path $emuExe) { $emuExe } else { 'N/A' }) (AVDs: $($avds -join ', '))"
Write-Host "[OK] APK Ready: $(Test-Path $apkAbsPath)"

if ($checkOnly) {
    Write-Host "[CHECK_ONLY=1] Environment check passed." -ForegroundColor Green
    exit 0
}

# 2. Install backend dependencies if missing & run idempotent seed
Write-Host "`n[1/5] Kiem tra Backend & Du lieu mau (SQLite)..." -ForegroundColor Yellow
Push-Location $backendDir
try {
    if (-not (Test-Path (Join-Path $backendDir "node_modules"))) {
        Write-Host "Dang cai dat npm dependencies trong backend/..."
        & npm install
        if ($LASTEXITCODE -ne 0) { throw "npm install that bai." }
    }
    & node src/db/seed.js
    if ($LASTEXITCODE -ne 0) { throw "Seed du lieu that bai." }
} finally {
    Pop-Location
}

# 3. Start Backend Server (port 3000) in a dedicated window if not already running
Write-Host "`n[2/5] Khoi chay Backend Node.js (http://localhost:3000)..." -ForegroundColor Yellow
function Test-BackendHealth {
    try {
        $resp = Invoke-WebRequest -Uri "http://127.0.0.1:3000/api/health" -UseBasicParsing -TimeoutSec 2
        return ($resp.StatusCode -eq 200)
    } catch {
        return $false
    }
}

if (Test-BackendHealth) {
    Write-Host "[OK] Backend dang chay san tai http://localhost:3000/api/health" -ForegroundColor Green
} else {
    Start-Process -FilePath "cmd.exe" `
        -ArgumentList "/k", "title BepViet D2C Backend (Port 3000) && node src/server.js" `
        -WorkingDirectory $backendDir | Out-Null

    $healthy = $false
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if (Test-BackendHealth) {
            $healthy = $true
            break
        }
    }
    if (-not $healthy) {
        throw "Backend khong phan hoi tai http://127.0.0.1:3000/api/health sau 15 giay."
    }
    Write-Host "[OK] Backend da san sang tai http://localhost:3000/api/health" -ForegroundColor Green
}

# 4. Ensure an Android device or emulator is connected and booted
Write-Host "`n[3/5] Kiem tra Android Device / Emulator..." -ForegroundColor Yellow
function Get-OnlineAdbSerial {
    $lines = & $adbExe devices 2>$null
    foreach ($ln in $lines) {
        if ($ln -match '^([^\s]+)\s+device\s*$') {
            return $Matches[1]
        }
    }
    return $null
}

$serial = Get-OnlineAdbSerial
if ($serial) {
    Write-Host "[OK] Phat hien thiet bi/emulator dang hoat dong: $serial" -ForegroundColor Green
} else {
    if (-not (Test-Path $emuExe) -or $avds.Count -eq 0) {
        throw "Khong co thiet bi Android nao ket noi va khong tim thay AVD trong emulator.exe."
    }
    $targetAvd = if ($avds -contains "medium_phone") { "medium_phone" } else { $avds[0] }
    Write-Host "Dang khoi dong Android Emulator '$targetAvd'..."
    Start-Process -FilePath $emuExe -ArgumentList "-avd", $targetAvd, "-netdelay", "none", "-netspeed", "full" | Out-Null

    & $adbExe wait-for-device 2>&1 | Out-Null
    $serial = $null
    for ($w = 0; $w -lt 90; $w++) {
        $serial = Get-OnlineAdbSerial
        if ($serial) {
            $booted = (& $adbExe -s $serial shell getprop sys.boot_completed 2>$null | Out-String).Trim()
            if ($booted -eq "1") { break }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $serial -or $booted -ne "1") {
        throw "Emulator khong hoan tat khoi dong trong thoi gian cho."
    }
    Start-Sleep -Seconds 2
    Write-Host "[OK] Emulator '$targetAvd' ($serial) da khoi dong xong." -ForegroundColor Green
}

# 5. Forward port 3000 & build/install/launch Android app
Write-Host "`n[4/5] Thiet lap adb reverse tcp:3000 & cai dat ung dung Android..." -ForegroundColor Yellow
& $adbExe -s $serial reverse tcp:3000 tcp:3000
if ($LASTEXITCODE -ne 0) { throw "adb reverse tcp:3000 that bai." }

if (-not (Test-Path $apkAbsPath)) {
    Write-Host "Chua co APK build san, dang bien dich :app:assembleDebug..."
    $drive = $null
    foreach ($letter in [char[]]('M','N','O','P','Q','R','S','T','U','V','W','X','Y','Z')) {
        if (-not (Test-Path "${letter}:")) { $drive = "${letter}:"; break }
    }
    if (-not $drive) { throw "Khong tim thay ky tu o dia trong de subst." }
    & subst $drive "$root"
    try {
        Push-Location "$drive\android-app"
        try {
            & .\gradlew.bat :app:assembleDebug
            if ($LASTEXITCODE -ne 0) { throw "Gradle assembleDebug that bai." }
        } finally {
            Pop-Location
        }
    } finally {
        & subst $drive /D | Out-Null
    }
}

Write-Host "[5/5] Dang cai dat APK va mo ung dung BepViet D2C..." -ForegroundColor Yellow
& $adbExe -s $serial install -r $apkRelPath
if ($LASTEXITCODE -ne 0) { throw "Cai dat APK that bai." }
& $adbExe -s $serial shell pm grant com.tdtu.d2cfnb android.permission.POST_NOTIFICATIONS 2>$null | Out-Null
& $adbExe -s $serial shell am start -n com.tdtu.d2cfnb/.MainActivity
if ($LASTEXITCODE -ne 0) { throw "Khong the mo com.tdtu.d2cfnb/.MainActivity." }

Write-Host "`n============================================================" -ForegroundColor Green
Write-Host "  HOAN TAT! Du an BepViet D2C da san sang." -ForegroundColor Green
Write-Host "  - Backend Health : http://localhost:3000/api/health" -ForegroundColor Green
Write-Host "  - Android Device : $serial (da reverse tcp:3000)" -ForegroundColor Green
Write-Host "  - Luu y: Giu cua so 'BepViet D2C Backend (Port 3000)' mo khi su dung app." -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
