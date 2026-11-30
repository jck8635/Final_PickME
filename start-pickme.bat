@echo off
setlocal EnableExtensions
title PickME Launcher

set "ROOT=%~dp0"
cd /d "%ROOT%"

echo ==========================================
echo          PickME Server Launcher
echo ==========================================
echo.

REM ==========================================
REM 1. Check required files
REM ==========================================

echo [1/6] Checking project files...

if not exist "%ROOT%backend\gradlew.bat" goto missing_files
if not exist "%ROOT%frontend\package.json" goto missing_files
if not exist "%ROOT%compose.redis.yml" goto missing_files

REM Find Python virtual environment
set "PYTHON_EXE=%ROOT%.venv\Scripts\python.exe"

if not exist "%PYTHON_EXE%" (
    set "PYTHON_EXE=%ROOT%ai-server\.venv\Scripts\python.exe"
)

if not exist "%PYTHON_EXE%" (
    echo [ERROR] Python virtual environment not found.
    goto failed
)

where npm.cmd >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Node.js or npm is not installed.
    goto failed
)

echo [OK] Project files checked.
echo.

REM ==========================================
REM 2. Check Docker
REM ==========================================

echo [2/6] Checking Docker Desktop...

docker info >nul 2>&1

if errorlevel 1 (
    echo [ERROR] Docker Desktop is not running.
    echo Please start Docker Desktop and try again.
    goto failed
)

echo [OK] Docker is running.
echo.

REM ==========================================
REM 3. Start Redis
REM ==========================================

echo [3/6] Starting Redis...

docker compose -f "%ROOT%compose.redis.yml" up -d

if errorlevel 1 (
    echo [ERROR] Failed to start Redis.
    goto failed
)

set /a RETRY=0

:redis_check

docker compose -f "%ROOT%compose.redis.yml" exec -T redis redis-cli ping 2>nul | findstr /x "PONG" >nul

if not errorlevel 1 goto redis_ready

set /a RETRY+=1

if %RETRY% GEQ 15 (
    echo [ERROR] Redis did not respond.
    goto failed
)

timeout /t 2 /nobreak >nul
goto redis_check

:redis_ready

echo [OK] Redis is ready - PONG
echo.

REM ==========================================
REM 4. Start Spring Boot Backend
REM ==========================================

echo [4/6] Starting Backend...

start "PickME Backend" /D "%ROOT%backend" powershell.exe -NoExit -Command ".\gradlew.bat bootRun"

echo [OK] Backend launch requested.
echo.

REM ==========================================
REM 5. Start FastAPI AI Server
REM ==========================================

echo [5/6] Starting AI Server...

start "PickME AI Server" /D "%ROOT%ai-server" powershell.exe -NoExit -Command "$env:PYTHONUTF8='1'; & $env:PYTHON_EXE -m uvicorn app.main:app --reload --port 8000"

echo [OK] AI Server launch requested.
echo.

REM ==========================================
REM 6. Start React Frontend
REM ==========================================

echo [6/6] Starting Frontend...

start "PickME Frontend" /D "%ROOT%frontend" powershell.exe -NoExit -Command "npm.cmd run dev"

echo [OK] Frontend launch requested.
echo.

echo ==========================================
echo       All server launches requested
echo ==========================================
echo.
echo Frontend : http://localhost:5173
echo Backend  : http://localhost:8080
echo AI Server: http://localhost:8000
echo Redis    : localhost:6379
echo.
echo Wait for each server to finish starting.
echo Check the server terminals for errors.
echo.

pause
exit /b 0

:missing_files

echo [ERROR] Required project files are missing.

:failed

echo.
echo PickME startup failed.
pause
exit /b 1
