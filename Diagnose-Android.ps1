$ErrorActionPreference = 'Stop'
$adb = "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
if (!(Test-Path $adb)) { throw 'Android platform-tools not found.' }
& $adb devices
& $adb shell dumpsys package com.instabot.app | Select-String 'versionName|versionCode'
& $adb shell settings get secure enabled_accessibility_services
& $adb logcat -d -t 1500 | Select-String 'AndroidRuntime|FATAL EXCEPTION|com.instabot.app|FloatingOverlay|SecurityException|WindowManager' | Set-Content "$PSScriptRoot/device-errors.txt"
Write-Host 'Saved device-errors.txt. Review it before sharing; it may contain device log details.'
