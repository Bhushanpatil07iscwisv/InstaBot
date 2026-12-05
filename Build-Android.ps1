param([switch]$Install, [switch]$Test)
$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/android"
$bundled = "$env:ProgramFiles/Android/Android Studio/jbr"
if (Test-Path "$bundled/bin/java.exe") { $env:JAVA_HOME = $bundled; $env:Path = "$bundled/bin;$env:Path" }
if (!(Test-Path './local.properties')) {
 $sdk = "$env:LOCALAPPDATA/Android/Sdk"
 if (!(Test-Path $sdk)) { throw 'Install Android SDK using Android Studio, then set sdk.dir in android/local.properties.' }
 'sdk.dir=' + ($sdk -replace '\\','/') | Set-Content './local.properties'
}
if ($Test) {
  & ./gradlew.bat testDebugUnitTest connectedDebugAndroidTest
} elseif ($Install) {
 $adb = "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
 if (!(Test-Path $adb)) { throw 'Android platform-tools not found. Install them in Android Studio SDK Manager.' }
 $devices = & $adb devices
 if (!($devices -match '\sdevice$')) { throw 'No authorized device. Connect a phone, enable USB debugging and accept its prompt, or start an emulator. To build only, omit -Install.' }
 & ./gradlew.bat installDebug
} else { & ./gradlew.bat assembleDebug }
if ($LASTEXITCODE -ne 0) { throw 'Gradle failed. Read the What went wrong section above.' }
