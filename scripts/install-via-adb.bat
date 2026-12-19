@echo off
powershell -ExecutionPolicy Bypass -File "%~dp0install-via-adb.ps1" %*
pause
