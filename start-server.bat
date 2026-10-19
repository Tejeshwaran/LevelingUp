@echo off
setlocal
REM ============================================================
REM  Leveling Up - start the server on this laptop
REM
REM  Double-click this file. It will:
REM    1. check that Node 20 is active,
REM    2. install the server's packages (first time only),
REM    3. make server\.env with a random secret (first time only),
REM    4. start the server on http://localhost:3000.
REM
REM  Keep this window open while you use the app.
REM  Close the window (or press Ctrl+C) to stop the server.
REM ============================================================

cd /d "%~dp0server"

echo.
echo  [1 of 4]  Checking Node...
for /f "tokens=1 delims=." %%v in ('node -v 2^>nul') do set "NODEMAJOR=%%v"
if not "%NODEMAJOR%"=="v20" (
  echo.
  echo  ***  Node 20 is needed. You have: %NODEMAJOR%
  echo  Run this once in a terminal, then try again:   nvm use 20
  echo.
  pause
  exit /b 1
)

echo  [2 of 4]  Checking packages...
if not exist node_modules (
  echo           First time: installing. This takes a minute.
  call npm install
  if errorlevel 1 (
    echo  ***  npm install failed. Scroll up to read why.
    pause
    exit /b 1
  )
)

echo  [3 of 4]  Checking settings file...
if not exist .env (
  echo           First time: making server\.env with a random secret.
  copy /y .env.example .env >nul
  node -e "const fs=require('fs');const s=require('crypto').randomBytes(48).toString('base64url');fs.writeFileSync('.env',fs.readFileSync('.env','utf8').replace(/^JWT_SECRET=.*$/m,'JWT_SECRET='+s))"
)

echo  [4 of 4]  Starting the server...
echo.
call npm run dev
pause
