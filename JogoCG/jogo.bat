@echo off
rem Atalho para o jogo.ps1 (Windows): jogo.bat [run|build|deps|clean] [argumentos do jogo]
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0jogo.ps1" %*
exit /b %ERRORLEVEL%
