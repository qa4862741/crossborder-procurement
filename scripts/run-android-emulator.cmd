@echo off
setlocal
for %%i in ("%~dp0..") do set ROOT=%%~fi
set SDK=%ROOT%\.android-sdk
set ANDROID_SDK_ROOT=%SDK%
set ANDROID_HOME=%SDK%
set ANDROID_AVD_HOME=%ROOT%\.android-avd
set ANDROID_USER_HOME=%ROOT%\.android-home
set ANDROID_EMULATOR_HOME=%ROOT%\.android-emulator-home
set TEMP=%ROOT%\.tmp
set TMP=%ROOT%\.tmp
if not exist "%TEMP%" mkdir "%TEMP%"
"%SDK%\emulator\emulator.exe" -avd cb_api34 -gpu swiftshader_indirect -no-snapshot -no-audio
