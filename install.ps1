# Installs the launcher on the TV and makes it the home app. Usage: .\install.ps1 [tv-ip:5555]
param([string]$Tv = "192.168.55.101:5555")
$root = $PSScriptRoot; $adb = "$root\platform-tools\adb.exe"
$apk = "$root\launcher\app\build\outputs\apk\debug\app-debug.apk"
& $adb connect $Tv | Out-Null
& $adb -s $Tv push $apk /data/local/tmp/launcher.apk
& $adb -s $Tv shell "pm install -r /data/local/tmp/launcher.apk"
& $adb -s $Tv shell "pm grant com.debloat.tvlauncher android.permission.ACCESS_FINE_LOCATION"
& $adb -s $Tv shell "cmd package set-home-activity com.debloat.tvlauncher/.MainActivity"
# Remote Settings button (KEYCODE_NOTIFICATION) is delivered only to an accessibility key service.
& $adb -s $Tv shell "settings put secure enabled_accessibility_services com.debloat.tvlauncher/com.debloat.tvlauncher.KeyService"
& $adb -s $Tv shell "settings put secure accessibility_enabled 1"
