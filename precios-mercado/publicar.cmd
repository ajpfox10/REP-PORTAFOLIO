@echo off
REM ================================================================
REM  publicar.cmd  -  publica una version nueva para que las apps
REM  instaladas se actualicen solas.
REM  1) Subir versionCode y versionName en app\build.gradle.kts
REM  2) Escribir que cambio en release\NOTAS.txt
REM  3) Correr este script
REM  4) Subir: D:\Repositorios\sync-repos.cmd y git_sync.bat
REM ================================================================
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0publicar.ps1" %*
pause
