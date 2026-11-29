@echo off
setlocal
cd /d "%~dp0"

set "PAGE=asterway-team-prototype.html"
set "PORT=8090"

if not exist "%PAGE%" (
  echo.
  echo [ERROR] Prototype file not found: %PAGE%
  echo Please keep this .bat file in the same folder as the .html file.
  echo.
  pause
  exit /b 1
)

echo.
echo Starting Asterway Team prototype...
echo.

where py >nul 2>nul
if %errorlevel%==0 (
  echo Local server: http://127.0.0.1:%PORT%/%PAGE%
  echo A server window will stay open. Close it when you finish.
  start "Asterway Prototype Server" cmd /k "py -3 -m http.server %PORT%"
  timeout /t 2 /nobreak >nul
  start "" "http://127.0.0.1:%PORT%/%PAGE%"
  exit /b 0
)

where python >nul 2>nul
if %errorlevel%==0 (
  echo Local server: http://127.0.0.1:%PORT%/%PAGE%
  echo A server window will stay open. Close it when you finish.
  start "Asterway Prototype Server" cmd /k "python -m http.server %PORT%"
  timeout /t 2 /nobreak >nul
  start "" "http://127.0.0.1:%PORT%/%PAGE%"
  exit /b 0
)

echo Python was not found. Opening the HTML file directly...
start "" "%PAGE%"
exit /b 0
