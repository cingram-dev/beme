# Distribute latest BeMe Android APK to Firebase App Distribution with all testers
param(
    [string]$ReleaseNotes = ""
)

$ErrorActionPreference = "Stop"

$appId = "1:425605698324:android:7d9f19051a07bde4d5e801"
$groups = "main-group,testers"
$apkPath = "androidApp\build\outputs\apk\debug\androidApp-debug.apk"

if (-not (Test-Path $apkPath)) {
    Write-Host "APK not found at $apkPath. Building debug APK first..." -ForegroundColor Yellow
    .\gradlew.bat :androidApp:assembleDebug
}

if ([string]::IsNullOrWhiteSpace($ReleaseNotes)) {
    # Extract version from build.gradle.kts
    $buildGradle = Get-Content "androidApp\build.gradle.kts" -Raw
    $versionCode = [regex]::Match($buildGradle, 'versionCode\s*=\s*(\d+)').Groups[1].Value
    $versionName = [regex]::Match($buildGradle, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
    $ReleaseNotes = "BeMe v$versionName (Build $versionCode) - Quality & feature update"
}

Write-Host "Distributing to Firebase App Distribution..." -ForegroundColor Cyan
Write-Host "App ID: $appId"
Write-Host "Groups: $groups"
Write-Host "Notes:  $ReleaseNotes"

& firebase.cmd appdistribution:distribute $apkPath `
    --app $appId `
    --release-notes $ReleaseNotes `
    --groups $groups

Write-Host "Release distribution complete! Testers in $groups have been notified." -ForegroundColor Green
