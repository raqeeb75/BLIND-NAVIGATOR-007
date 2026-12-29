@echo off
echo Starting Navigation Human Help Backend & LiveKit Server...
cd /d %~dp0
echo Installing backend dependencies...
call npm install
echo Detecting local network IP...
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /i "IPv4"') do (
    set LOCAL_IP=%%a
    goto :found_ip
)
:found_ip
set LOCAL_IP=%LOCAL_IP:~1%
echo Local LAN IP detected: %LOCAL_IP%
set PORT=3000
echo Starting Node.js backend server...
start cmd /k "node server.js"
echo Server started successfully! Backend API available at http://%LOCAL_IP%:3000
pause
