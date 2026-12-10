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

# ---- make the Home button open Sidra ----
# Where the maker's launcher outranks every other app (Google TV) it is turned off first, then the setup wizard behind it,
# unless the Wi-Fi in use belongs to that wizard. If Home still does not open Sidra, everything is switched back on.
$homeQuery = '-a android.intent.action.MAIN -c android.intent.category.HOME'
function HomeIsSidra { "$(A shell "cmd package resolve-activity --brief $homeQuery")" -like "*$pkg/*" }
function ClaimHome {
  A shell cmd role add-role-holder --user 0 android.app.role.HOME $pkg | Out-Null
  A shell cmd package set-home-activity "$pkg/.MainActivity" | Out-Null
}
function SafeForWifi($owner) {   # Android forgets a Wi-Fi network when the app that saved it is turned off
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
function TurnOffHome($p) { if ("$(A shell pm disable-user --user 0 $p)" -match 'disabled') { $script:off += $p } }

$homes = @(A shell "cmd package query-activities --brief $homeQuery" | ForEach-Object { if ($_.Trim() -match '^([A-Za-z0-9_.]+)/\S+$') { $Matches[1] } } |
  Where-Object { $_ -notmatch '^(android|com\.sidra\..*|com\.cvte\..*|.*settings.*)$' } | Select-Object -Unique)
if ("$(A shell pm path com.smartdevice.global.service)" -like '*package:*') { $homes = @($homes | Where-Object { $_ -ne 'com.google.android.apps.tv.launcherx' }) }
$wizard = 'setup|wraith|provision'
$script:off = @()
$wifiAtRisk = $false
ClaimHome
foreach ($p in @($homes | Where-Object { $_ -notmatch $wizard })) { TurnOffHome $p }
ClaimHome
if (-not (HomeIsSidra)) {
  foreach ($p in @($homes | Where-Object { $_ -match $wizard })) { if (SafeForWifi $p) { TurnOffHome $p } else { $wifiAtRisk = $true } }
  ClaimHome
}
if (HomeIsSidra) {
  foreach ($p in $script:off) { Add-Content $ledger $p; Write-Host "Old home screen turned off: $p" }
  Write-Host 'The Home button now opens Sidra.' -ForegroundColor Green
} else {
  foreach ($p in $script:off) { A shell pm enable --user 0 $p | Out-Null }
  if ($wifiAtRisk) { Write-Host 'Home was left as it was: turning the old one off would make the TV forget its Wi-Fi. On the TV, forget the network, connect to it again, then run this once more.' -ForegroundColor Yellow }
  else { Write-Host 'The TV did not accept Sidra as the home screen, so the old one was left as it was.' -ForegroundColor Yellow }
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
