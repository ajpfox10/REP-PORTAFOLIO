@echo off
REM ================================================================
REM  instalar.cmd  -  instala el APK en un celular conectado por USB
REM  Antes: en el celular activar "Opciones de desarrollador" y
REM  "Depuracion USB", conectarlo y aceptar el aviso de la PC.
REM ================================================================
setlocal
cd /d "%~dp0"
if not defined ANDROID_HOME set "ANDROID_HOME=C:\android-tools\sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"

if not exist "PreciosMercadoCentral.apk" (
  echo [ERROR] No hay APK. Corre primero compilar.cmd
  pause
  exit /b 1
)
"%ADB%" devices
"%ADB%" install -r "PreciosMercadoCentral.apk"
if errorlevel 1 (
  echo [ERROR] No se pudo instalar. Revisa que el celular aparezca arriba como "device".
) else (
  echo [OK] Instalada. Buscala en el celular como "Precios Mercado Central".
)
pause
