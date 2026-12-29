@echo off
setlocal
rem Installs Hearthstone Voice on your phone over wireless debugging.
cd /d "%~dp0"
set "ADB=adb"
where adb >nul 2>nul && goto ready
set "ADB=platform-tools\adb.exe"
if exist "%ADB%" goto ready
echo Downloading adb from Google...
curl -fL -o pt.zip https://dl.google.com/android/repository/platform-tools-latest-windows.zip || goto failed
tar -xf pt.zip || goto failed
del pt.zip
:ready
echo On the phone: Settings, Developer options, Wireless debugging (same Wi-Fi as this computer).
set /p PAIRED=Already paired with this computer? (y/n) 
if /i "%PAIRED%"=="y" goto connect
echo Tap "Pair device with pairing code".
set /p A=Address in that popup (like 192.168.1.20:37123): 
set /p C=Pairing code: 
"%ADB%" pair %A% %C% || goto failed
:connect
set /p A=Address on the main Wireless debugging screen (a different port!): 
"%ADB%" connect %A%
"%ADB%" -s %A% install -r hearthstone-voice.apk || goto failed
echo Done. Open Hearthstone Voice on your phone.
pause
exit /b 0
:failed
echo Something went wrong. Copy the text above and send it to Claude.
pause
exit /b 1
