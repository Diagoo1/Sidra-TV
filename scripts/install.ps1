# Sidra TV: install and set up from a Windows PC (adb is downloaded for you if missing).
#   powershell -ExecutionPolicy Bypass -File scripts\install.ps1 -Ip 192.168.1.50
# On the TV first: Settings > About > press Build number 7 times > Developer options > USB debugging (and Network debugging).
param(
  [Parameter(Mandatory = $true)][string]$Ip,
  [string]$Apk = ''   # a local APK; empty = the latest release from GitHub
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
A shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 | Out-Null
Write-Host 'Done. Turn USB debugging off on the TV when you finish (Developer options).' -ForegroundColor Green
