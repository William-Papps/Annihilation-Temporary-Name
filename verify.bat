@echo off
setlocal
cd /d "%~dp0"

powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0Verify-Annihilation.ps1"
set "VERIFY_EXIT=%ERRORLEVEL%"

if not "%VERIFY_EXIT%"=="0" (
    echo.
    echo Verification failed. No runtime plugin was installed.
)

exit /b %VERIFY_EXIT%
