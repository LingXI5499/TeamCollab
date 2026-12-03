@echo off
setlocal
cd /d "%~dp0"

rem Prefer PowerShell 7 when installed, otherwise use Windows PowerShell 5.1.
set "PS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if exist "%ProgramFiles%\PowerShell\7\pwsh.exe" set "PS=%ProgramFiles%\PowerShell\7\pwsh.exe"

"%PS%" -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-demo.ps1" -MemoryMq
if errorlevel 1 (
    echo.
    echo Startup failed. Check logs: %%TEMP%%\TeamCollab\logs
    pause
    exit /b 1
)

echo.
echo TeamCollab is running: http://127.0.0.1:5174/login
pause
