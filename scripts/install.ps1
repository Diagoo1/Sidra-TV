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
$pkg = 'com.sidra.tv'
$svc = 'com.sidra.tv/com.sidra.tv.RemoteAccess'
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
A shell cmd role add-role-holder --user 0 android.app.role.HOME $pkg | Out-Null
A shell cmd package set-home-activity "$pkg/.MainActivity" | Out-Null

# ---- turn the old home screen off, only once Home really opens Sidra ----
$homeQuery = '-a android.intent.action.MAIN -c android.intent.category.HOME'
function HomeIsSidra { "$(A shell "cmd package resolve-activity --brief $homeQuery")" -like "*$pkg/*" }
if (HomeIsSidra) {
  $others = @(A shell "cmd package query-activities --brief $homeQuery" | ForEach-Object { if ($_.Trim() -match '^([A-Za-z0-9_.]+)/\S+$') { $Matches[1] } } |
    Where-Object { $_ -notmatch '^(android|com\.sidra\..*|com\.cvte\..*|.*(settings|setup|wraith|provision).*)$' } | Select-Object -Unique)
  if ("$(A shell pm path com.smartdevice.global.service)" -like '*package:*') { $others = @($others | Where-Object { $_ -ne 'com.google.android.apps.tv.launcherx' }) }
  $off = @($others | Where-Object { "$(A shell pm disable-user --user 0 $_)" -match 'disabled' })
  if (HomeIsSidra) {
    foreach ($p in $off) { Add-Content $ledger $p; Write-Host "Old home screen turned off: $p" }
    Write-Host 'The Home button now opens Sidra.' -ForegroundColor Green
  } else {
    foreach ($p in $off) { A shell pm enable --user 0 $p | Out-Null }
    Write-Host 'The old home screen was switched back on, to be safe.' -ForegroundColor Yellow
  }
} else {
  Write-Host 'The TV did not make Sidra the home screen: press Home on the remote and choose Sidra. The old one was left as it is.' -ForegroundColor Yellow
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
