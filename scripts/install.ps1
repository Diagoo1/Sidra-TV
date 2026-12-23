# Sidra TV: install and set up from a Windows PC (adb is downloaded for you if missing).
#   powershell -ExecutionPolicy Bypass -File scripts\install.ps1 -Ip 192.168.1.50
# After installing it asks about the apps on the TV: keep, turn off, or remove. To turn the disabled ones back on:
#   powershell -ExecutionPolicy Bypass -File scripts\install.ps1 -Ip 192.168.1.50 -Restore
# On the TV first: Settings > About > press Build number 7 times > Developer options > USB debugging (and Network debugging).
param(
  [Parameter(Mandatory = $true)][string]$Ip,
  [string]$Apk = '',   # a local APK; empty = the latest release from GitHub
  [switch]$Restore     # only turn back on what this script turned off
)
$ErrorActionPreference = 'Stop'
$pkg = 'com.sidra.tv.app'
$svc = 'com.sidra.tv.app/com.sidra.tv.RemoteAccess'
$home_ = Join-Path $env:LOCALAPPDATA 'SidraSetup'
$adb = Join-Path $home_ 'platform-tools\adb.exe'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

if (-not (Test-Path $adb)) {
  Write-Host 'Downloading adb from Google (once)...'
  New-Item -ItemType Directory -Force $home_ | Out-Null
  $zip = Join-Path $home_ 'pt.zip'
  Invoke-WebRequest 'https://dl.google.com/android/repository/platform-tools-latest-windows.zip' -OutFile $zip
  Expand-Archive $zip $home_ -Force
  Remove-Item $zip
}
function A { & $adb -s "${Ip}:5555" @args }

& $adb connect "${Ip}:5555" | Out-Host
Write-Host 'If the TV asks "Allow USB debugging?", choose Always allow.' -ForegroundColor Yellow
New-Item -ItemType Directory -Force $home_ | Out-Null
$ledger = Join-Path $home_ "disabled-$Ip.txt"

if ($Restore) {
  if (-not (Test-Path $ledger)) { Write-Host 'Nothing was turned off from this computer.'; return }
  foreach ($p in Get-Content $ledger) { A shell pm enable --user 0 $p | Out-Host }
  Remove-Item $ledger
  return
}

if (-not $Apk) {
  Write-Host 'Getting the latest Sidra...'
  $rel = Invoke-RestMethod 'https://api.github.com/repos/Diagoo1/Sidra-TV/releases/latest' -Headers @{ 'User-Agent' = 'sidra-install' }
  $asset = $rel.assets | Where-Object { $_.name -like '*.apk' } | Select-Object -First 1
  $Apk = Join-Path $env:TEMP $asset.name
  Invoke-WebRequest $asset.browser_download_url -OutFile $Apk
}
A install -r $Apk
foreach ($c in "appops set $pkg SYSTEM_ALERT_WINDOW allow", "appops set $pkg REQUEST_INSTALL_PACKAGES allow", "appops set $pkg SCHEDULE_EXACT_ALARM allow", "pm grant $pkg android.permission.POST_NOTIFICATIONS", "dumpsys deviceidle whitelist +$pkg") { A shell $c | Out-Null }
$cur = (A shell settings get secure enabled_accessibility_services).Trim()
if ($cur -notlike "*$svc*") {
  $v = if (-not $cur -or $cur -eq 'null') { $svc } else { "$cur`:$svc" }
  A shell "settings put secure enabled_accessibility_services '$v'" | Out-Null
  A shell settings put secure accessibility_enabled 1 | Out-Null
}

# ---- make the Home button open Sidra (unified detect, claim, disable, KEYCODE_HOME verify, auto-rollback) ----
$homeQuery = '-a android.intent.action.MAIN -c android.intent.category.HOME'
$keepHome = '^(android|com\.sidra\..*|com\.cvte\..*|.*settings.*|.*fallback.*|com\.android\.systemui|.*packageinstaller.*|.*permissioncontroller.*)$'
function ResolveHome {
  $lines = @(A shell "cmd package resolve-activity --brief $homeQuery")
  $found = ''
  foreach ($l in $lines) { if ("$l" -match '([A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+)') { $found = $Matches[1] } }
  return $found
}
function HomeIsSidra { (ResolveHome) -like "$pkg/*" }
function TopActivity {
  foreach ($cmd in @("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity|mFocusedActivity'", "dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'")) {
    foreach ($l in @(A shell $cmd)) {
      if ("$l" -match '([A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+)') { return $Matches[1] }
    }
  }
  return ''
}
$script:lastOpened = ''
function TestHomeKey {
  $cur = TopActivity
  if ($cur -like "$pkg/com.sidra.tv.MainActivity*" -or $cur -like "$pkg/com.sidra.tv.MainActivity*") {
    A shell am start -a android.settings.SETTINGS | Out-Null
    Start-Sleep -Milliseconds 600
  }
  A shell input keyevent KEYCODE_HOME | Out-Null
  $script:lastOpened = ''
  for ($i = 0; $i -lt 6; $i++) {
    Start-Sleep -Milliseconds 450
    $a = TopActivity
    if ($a) { $script:lastOpened = $a }
    if ($a -like "$pkg/com.sidra.tv.MainActivity*" -or $a -like "$pkg/com.sidra.tv.MainActivity*") { return $true }
    if ($i -ge 2 -and $a -and ($a -notlike "$pkg/*")) { return $false }
  }
  return $false
}
function ClaimHome {
  A shell cmd role add-role-holder --user 0 android.app.role.HOME $pkg | Out-Null
  A shell cmd package set-home-activity "$pkg/com.sidra.tv.MainActivity" | Out-Null
}
function SafeForWifi($owner) {
  $d = @(A shell "dumpsys wifi | grep -E 'mWifiInfo|ID: [0-9]+ SSID|cname='")
  if (-not ($d -like "*cname=$owner*")) { return $true }
  $id = $null
  foreach ($l in $d) { if ($l -match 'mWifiInfo.*Net ID: (-?\d+)') { $id = $Matches[1]; break } }
  if ($null -eq $id -or $id -eq '-1') { return "$(A shell ip route)" -like '*dev eth*' }
  $current = $false
  foreach ($l in $d) {
    if ($l -match '\bID: (\d+) SSID') { $current = $Matches[1] -eq $id }
    elseif ($current -and $l -match 'cname=(\S+)') { return $Matches[1] -ne $owner }
  }
  return $false
}
$script:off = @()
$script:refused = @()
function TurnOffHome($p) {
  $out = "$(A shell pm disable-user --user 0 $p 2>&1)".Trim()
  if ($out -match 'disabled') { $script:off += $p } else { $script:refused += "${p}: $out" }
}

$prevHome = ResolveHome
$homesRaw = @(A shell "cmd package query-activities --brief $homeQuery")
if (-not ($homesRaw -match "$pkg/")) {
  Write-Host 'Aborted: Sidra is not registered as a HOME activity on this TV.' -ForegroundColor Yellow
} else {
  $homes = @($homesRaw | ForEach-Object { if ($_.Trim() -match '^([A-Za-z0-9_.-]+)/\S+$') { $Matches[1] } } |
    Where-Object { $_ -notmatch $keepHome } | Select-Object -Unique)
  if ("$(A shell pm path com.smartdevice.global.service)" -like '*package:*') { $homes = @($homes | Where-Object { $_ -ne 'com.google.android.apps.tv.launcherx' }) }
  $wizard = 'setup|wraith|provision'
  $wifiBlocker = ''
  $homeOk = $false
  ClaimHome
  if ((HomeIsSidra) -and (TestHomeKey)) {
    $homeOk = $true
  } else {
    foreach ($p in @($homes | Where-Object { $_ -notmatch $wizard })) { TurnOffHome $p }
    ClaimHome
    if (-not (HomeIsSidra)) {
      foreach ($p in @($homes | Where-Object { $_ -match $wizard })) { if (SafeForWifi $p) { TurnOffHome $p } else { $wifiBlocker = $p } }
      ClaimHome
    }
    if ((HomeIsSidra) -and (TestHomeKey)) { $homeOk = $true }
  }

  if ($homeOk) {
    foreach ($p in $script:off) { Add-Content $ledger $p; Write-Host "Old home screen turned off: $p" }
    Write-Host 'Verified: the Home button now opens Sidra.' -ForegroundColor Green
  } else {
    foreach ($p in $script:off) { A shell pm enable --user 0 $p | Out-Null }
    $prevPkg = ($prevHome -split '/')[0]
    if ($prevPkg -and $prevPkg -ne $pkg -and $prevPkg -ne 'android' -and ($prevHome -notmatch 'ResolverActivity')) {
      A shell cmd role add-role-holder --user 0 android.app.role.HOME $prevPkg | Out-Null
      A shell cmd package set-home-activity $prevHome | Out-Null
    }
    if ($wifiBlocker) {
      Write-Host "Rolled back to protect Wi-Fi: $wifiBlocker owns the saved network. Forget and reconnect Wi-Fi on the TV, then retry." -ForegroundColor Yellow
    } elseif ($script:lastOpened) {
      Write-Host "Rolled back: pressing Home still opened $($script:lastOpened) instead of Sidra. Refused: $($script:refused -join ' | ')" -ForegroundColor Yellow
    } else {
      Write-Host "Rolled back: the TV did not accept Sidra as Home. Refused: $($script:refused -join ' | ')" -ForegroundColor Yellow
    }
  }
}
A shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 | Out-Null

# ---- the apps on the TV: keep, turn off or remove ----
function Packages { A shell pm list packages @args | ForEach-Object { ($_ -replace '^package:', '').Trim() } }
function Pick($text, $max) { @((Read-Host $text) -split '[^0-9]+' | Where-Object { $_ } | ForEach-Object { [int]$_ } | Where-Object { $_ -ge 1 -and $_ -le $max }) }
function TurnOff($p) {
  if ("$(A shell pm disable-user --user 0 $p)" -match 'disabled') { Add-Content $ledger $p; Write-Host "  off: $p" } else { Write-Host "  the TV refused: $p" }
}

$listFile = Join-Path $PSScriptRoot '..\app\src\main\assets\debloat.txt'
if (-not (Test-Path $listFile)) {
  $listFile = Join-Path $env:TEMP 'sidra-debloat.txt'
  Invoke-WebRequest 'https://raw.githubusercontent.com/Diagoo1/Sidra-TV/main/app/src/main/assets/debloat.txt' -OutFile $listFile
}
$on = @(Packages -e)
$known = @(Get-Content $listFile -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*#' -and ($_ -split '\|').Count -eq 3 } |
  ForEach-Object { $f = $_ -split '\|'; [pscustomobject]@{ Pkg = $f[0].Trim(); What = $f[2].Trim() } })
$rec = @($known | Where-Object { $on -contains $_.Pkg })

if ($rec.Count) {
  Write-Host "`nSafe to turn off (can be undone):" -ForegroundColor Cyan
  for ($i = 0; $i -lt $rec.Count; $i++) { Write-Host ('{0,3}. {1}  ({2})' -f ($i + 1), $rec[$i].What, $rec[$i].Pkg) }
  $a = Read-Host 'Enter = turn them all off | numbers = the ones to KEEP (e.g. 2 5) | n = keep all'
  if ($a -ne 'n') {
    $keep = @($a -split '[^0-9]+' | Where-Object { $_ } | ForEach-Object { [int]$_ })
    for ($i = 0; $i -lt $rec.Count; $i++) { if ($keep -notcontains ($i + 1)) { TurnOff $rec[$i].Pkg } }
  }
}

$mine = @(Packages -3 -e | Where-Object { $_ -and $_ -ne $pkg -and $known.Pkg -notcontains $_ } | Sort-Object)
if ($mine.Count) {
  Write-Host "`nApps installed on this TV:" -ForegroundColor Cyan
  for ($i = 0; $i -lt $mine.Count; $i++) { Write-Host ('{0,3}. {1}' -f ($i + 1), $mine[$i]) }
  $off = Pick 'Numbers to TURN OFF (Enter = none)' $mine.Count
  $gone = @(Pick 'Numbers to REMOVE for good, with their data (Enter = none)' $mine.Count)
  foreach ($n in $off) { if ($gone -notcontains $n) { TurnOff $mine[$n - 1] } }
  if ($gone.Count) {
    $gone | ForEach-Object { Write-Host "  will be removed: $($mine[$_ - 1])" -ForegroundColor Yellow }
    if ((Read-Host 'Type yes to remove them') -eq 'yes') { foreach ($n in $gone) { A shell pm uninstall --user 0 $mine[$n - 1] | Out-Host } }
  }
}
Write-Host 'Done. Turn USB debugging off on the TV when you finish (Developer options).' -ForegroundColor Green
