@echo off
setlocal
REM ============================================================
REM  GrowUp - one click run
REM
REM  Double click this file. It will:
REM    1. use your real phone if one is plugged in,
REM       otherwise start the emulator (fake phone),
REM    2. build the app,
REM    3. install it,
REM    4. open it.
REM
REM  Nothing here needs Android Studio.
REM  The local server must be running (cd server, npm run dev).
REM ============================================================

set "JAVA_HOME=C:\Users\tejes\AppData\Local\Programs\jdk21"
set "ANDROID_HOME=C:\Users\tejes\AppData\Local\Android\Sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "EMU=%ANDROID_HOME%\emulator\emulator.exe"
set "APPID=com.tejesh.growup.debug"

echo.
echo  ===========================================
echo    GrowUp
echo  ===========================================
echo.

echo  [1 of 4]  Looking for a phone...
"%ADB%" start-server >nul 2>&1
"%ADB%" get-state >nul 2>&1
if %errorlevel%==0 (
  echo           Found one already connected.
  goto build
)

echo           None found. Starting the emulator.
echo           A phone window will pop up. Do not close it.
start "Android Emulator" "%EMU%" -avd MorningTest -no-snapshot -no-boot-anim
echo           Waiting for it to start. This takes 1 to 2 minutes...
"%ADB%" wait-for-device

:waitboot
"%ADB%" shell getprop sys.boot_completed 2>nul | find "1" >nul
if errorlevel 1 (
  timeout /t 5 /nobreak >nul
  goto waitboot
)
echo           Emulator is ready.

:build
echo.
echo  [2 of 4]  Building the app...
echo           The very first build downloads about 1 GB and can take
echo           5 to 10 minutes. Later builds take under a minute.
echo.
cd /d "%~dp0"
call gradlew.bat assembleDebug
if errorlevel 1 (
  echo.
  echo  ***  BUILD FAILED  ***
  echo  Scroll up to read the red text. That is the reason.
  echo.
  pause
  exit /b 1
)

echo.
echo  [3 of 4]  Installing on the phone...
"%ADB%" install -r "app\build\outputs\apk\debug\app-debug.apk"
if errorlevel 1 (
  echo.
  echo  ***  INSTALL FAILED  ***
  echo  If it says UPDATE_INCOMPATIBLE, delete the old copy from the
  echo  phone first, then run this file again.
  echo.
  pause
  exit /b 1
)

echo.
echo  [4 of 4]  Opening the app...
"%ADB%" shell am start -n %APPID%/com.tejesh.growup.MainActivity >nul

echo.
echo  ===========================================
echo    Done. Look at the phone.
echo  ===========================================
echo.
echo  Remember: the server must be running on this laptop.
echo  (Open a terminal in the server folder and run: npm run dev)
echo.
pause
