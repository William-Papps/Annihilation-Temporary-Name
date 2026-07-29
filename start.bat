@echo off
setlocal
cd /d "%~dp0"
title Annihilation Server Launcher

powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0Start-Annihilation.ps1"
set "LAUNCHER_EXIT=%ERRORLEVEL%"

if not "%LAUNCHER_EXIT%"=="0" (
    echo.
    echo The launcher stopped because something failed. Read the error above.
) else (
    echo.
    echo The Annihilation launcher finished successfully.
)

pause
exit /b %LAUNCHER_EXIT%
