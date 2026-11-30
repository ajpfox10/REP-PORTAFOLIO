@echo off
REM ================================================================
REM  compilar.cmd  -  compila la app y deja el APK listo para instalar
REM  Uso:  compilar.cmd          (compila + corre los tests)
REM        compilar.cmd rapido   (solo compila, sin tests)
REM  Resultado: PreciosMercadoCentral.apk en esta misma carpeta
REM ================================================================
setlocal EnableExtensions
cd /d "%~dp0"

REM Herramientas instaladas en C:\android-tools (JDK 17 + SDK de Android)
if not defined JAVA_HOME set "JAVA_HOME=C:\android-tools\jdk-17.0.21.1+2"
if not defined ANDROID_HOME set "ANDROID_HOME=C:\android-tools\sdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"

if not exist "%JAVA_HOME%\bin\java.exe" (
  echo [ERROR] No encuentro el JDK 17 en %JAVA_HOME%
  echo         Ver README.md, seccion "Preparar una PC nueva".
  pause
  exit /b 1
)
if not exist "%ANDROID_HOME%\platforms" (
  echo [ERROR] No encuentro el SDK de Android en %ANDROID_HOME%
  echo         Ver README.md, seccion "Preparar una PC nueva".
  pause
  exit /b 1
)

REM local.properties le dice a Gradle donde esta el SDK (no se sube a git)
set "SDKFWD=%ANDROID_HOME:\=/%"
> local.properties echo sdk.dir=%SDKFWD%

set "TAREAS=testDebugUnitTest assembleRelease"
if /i "%~1"=="rapido" set "TAREAS=assembleRelease"

echo === Compilando (%TAREAS%) ===
call "%~dp0gradlew.bat" %TAREAS% --console=plain
if errorlevel 1 (
  echo.
  echo [ERROR] Fallo la compilacion o algun test.
  pause
  exit /b 1
)

copy /y "app\build\outputs\apk\release\app-release.apk" "PreciosMercadoCentral.apk" >nul
echo.
echo [OK] APK listo: %CD%\PreciosMercadoCentral.apk
echo      Pasalo al celular (WhatsApp, Drive o cable) y abrilo para instalar.
echo      Con el celular conectado por USB tambien podes usar:  instalar.cmd
pause
