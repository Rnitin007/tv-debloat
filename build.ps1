# Builds the launcher APK -> launcher\app\build\outputs\apk\debug\app-debug.apk
$root = $PSScriptRoot; $t = "$root\toolchain"
$env:JAVA_HOME = "$t\jdk"; $env:ANDROID_HOME = "$t\sdk"; $env:ANDROID_SDK_ROOT = "$t\sdk"
$sdk = ($t + "\sdk") -replace '\\','\\'
Set-Content "$root\launcher\local.properties" "sdk.dir=$sdk"
Push-Location "$root\launcher"
& "$t\gradle\bin\gradle.bat" assembleDebug --no-daemon
Pop-Location
