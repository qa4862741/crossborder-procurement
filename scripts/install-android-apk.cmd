@echo off
setlocal
for %%i in ("%~dp0..") do set ROOT=%%~fi
set SDK=%ROOT%\.android-sdk
set ADB=%SDK%\platform-tools\adb.exe
set APK=%ROOT%\deliverables\RiPick-1.0.0-debug.apk
"%ADB%" install -r "%APK%"
"%ADB%" shell am start -n com.crossborder.procurement.android/.ui.LoginActivity
