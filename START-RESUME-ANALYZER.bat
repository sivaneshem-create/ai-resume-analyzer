
@echo off
setlocal
title AI Resume Analyzer - One Click Startup
color 0B

set "PROJECT=%~dp0"
set "DB_CONTAINER=resume-analyzer-db"

echo ==========================================
echo       AI RESUME ANALYZER
echo ==========================================

if not exist "%PROJECT%\backend\mvnw.cmd" (
    echo ERROR: Backend project not found.
    pause
    exit /b 1
)

if not exist "%PROJECT%\frontend\package.json" (
    echo ERROR: Frontend project not found.
    pause
    exit /b 1
)

echo.
echo [1/5] Starting Docker Desktop...

start "" "%LOCALAPPDATA%\Programs\DockerDesktop\Docker Desktop.exe"

:WAIT_DOCKER
docker info >nul 2>&1
if errorlevel 1 (
    timeout /t 3 /nobreak >nul
    goto WAIT_DOCKER
)

echo Docker is ready.

echo.
echo [2/5] Checking PostgreSQL...

docker inspect "%DB_CONTAINER%" >nul 2>&1
if errorlevel 1 (
    echo ERROR: PostgreSQL container not found.
    echo Create the existing container before running this launcher.
    pause
    exit /b 1
)

docker start "%DB_CONTAINER%" >nul 2>&1

echo Waiting for PostgreSQL...

:WAIT_DB
docker exec "%DB_CONTAINER%" pg_isready -U postgres -d resume_analyzer >nul 2>&1
if errorlevel 1 (
    timeout /t 2 /nobreak >nul
    goto WAIT_DB
)

echo PostgreSQL is ready.

echo.
echo [3/5] Checking Ollama...

powershell -NoProfile -Command "try { Invoke-WebRequest -UseBasicParsing http://localhost:11434/api/tags -TimeoutSec 2 | Out-Null; exit 0 } catch { exit 1 }"

if errorlevel 1 (
    start "Ollama AI" cmd /k "ollama serve"
    timeout /t 5 /nobreak >nul
)

echo.
echo [4/5] Starting Spring Boot...

start "Resume Analyzer Backend" powershell -NoExit -ExecutionPolicy Bypass -Command ^
"$secure = Read-Host 'Enter PostgreSQL password' -AsSecureString; ^
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secure).Password; ^
$env:DB_USERNAME = 'postgres'; ^
$env:DB_URL = 'jdbc:postgresql://localhost:5432/resume_analyzer'; ^
$env:SERVER_PORT = '8081'; ^
$env:OLLAMA_ENABLED = 'true'; ^
$env:OLLAMA_MODEL = 'qwen3:4b'; ^
Set-Location '%PROJECT%\backend'; ^
.\mvnw.cmd '-Dspring-boot.run.fork=false' spring-boot:run"

echo.
echo [5/5] Checking React Frontend...

powershell -NoProfile -Command "try { $r = Invoke-WebRequest -UseBasicParsing http://localhost:5173 -TimeoutSec 2; exit 0 } catch { exit 1 }"

if errorlevel 1 (
    start "Resume Analyzer Frontend" cmd /k "cd /d ""%PROJECT%\frontend"" && npm run dev -- --host 0.0.0.0"
) else (
    echo Frontend is already running on port 5173.
)

echo.
echo ==========================================
echo       STARTUP COMMANDS LAUNCHED
echo ==========================================
echo Website: http://localhost:5173
echo Backend: http://localhost:8081
echo.
echo Enter your PostgreSQL password in the backend window.
echo Keep the service windows open.
pause
