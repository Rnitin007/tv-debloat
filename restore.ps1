# Re-enables every package disabled by the debloat. Usage: .\restore.ps1 [tv-ip:5555]
param([string]$Tv = "192.168.55.101:5555")
$root = $PSScriptRoot; $adb = "$root\platform-tools\adb.exe"
& $adb connect $Tv | Out-Null
Get-Content "$root\backup\disabled-by-us.txt" | Where-Object { $_ -and $_ -notmatch '^#' } | ForEach-Object {
  Write-Host "enable $_"; & $adb -s $Tv shell "pm enable --user 0 $_"
}
