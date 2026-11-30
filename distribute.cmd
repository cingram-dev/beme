@echo off
setlocal

set "APP_ID=1:425605698324:android:7d9f19051a07bde4d5e801"
set "GROUPS=main-group,testers"
set "APK_PATH=androidApp\build\outputs\apk\debug\androidApp-debug.apk"
set "NOTES=%~1"

if "%NOTES%"=="" (
    set "NOTES=BeMe release update with all testers"
)

if not exist "%APK_PATH%" (
    echo [INFO] APK not found. Building debug APK first...
    call gradlew.bat :androidApp:assembleDebug
)

echo [INFO] Distributing to Firebase App Distribution...
echo [INFO] App ID: %APP_ID%
echo [INFO] Groups: %GROUPS%
echo [INFO] Notes:  %NOTES%

call firebase.cmd appdistribution:distribute "%APK_PATH%" --app "%APP_ID%" --release-notes "%NOTES%" --groups "%GROUPS%"

echo [SUCCESS] Release distributed! Testers have been notified.
endlocal
