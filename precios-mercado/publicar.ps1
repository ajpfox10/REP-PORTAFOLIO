# publicar.ps1 - compila la version release y la deja en release\ para que
# las apps instaladas la encuentren y se actualicen solas.
# Lo llama publicar.cmd. Despues hay que subir con sync-repos.cmd + git_sync.bat.
param([string]$Notas = "")
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "C:\android-tools\jdk-17.0.21.1+2" }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "C:\android-tools\sdk" }
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
"sdk.dir=$($env:ANDROID_HOME -replace '\\','/')" | Set-Content -Encoding ascii local.properties

# Version que figura en app\build.gradle.kts
$gradle = Get-Content app\build.gradle.kts -Raw
$code = [int]([regex]::Match($gradle, 'versionCode\s*=\s*(\d+)').Groups[1].Value)
$name = [regex]::Match($gradle, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value

# No publicar dos veces el mismo numero: las apps no la verian como nueva
$vj = "release\version.json"
if (Test-Path $vj) {
    $prev = Get-Content $vj -Raw | ConvertFrom-Json
    if ($prev.versionCode -ge $code) {
        Write-Host "[ERROR] Ya esta publicada la versionCode $($prev.versionCode)." -ForegroundColor Red
        Write-Host "        Subi versionCode (y versionName) en app\build.gradle.kts y volve a correr."
        exit 1
    }
}

Write-Host "=== Compilando version $name (code $code) ==="
& "$PSScriptRoot\gradlew.bat" testDebugUnitTest assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { Write-Host "[ERROR] Fallo la compilacion o un test." -ForegroundColor Red; exit 1 }

New-Item -ItemType Directory -Force release | Out-Null
Copy-Item app\build\outputs\apk\release\app-release.apk release\PreciosMercadoCentral.apk -Force
Copy-Item release\PreciosMercadoCentral.apk PreciosMercadoCentral.apk -Force
$sha = (Get-FileHash release\PreciosMercadoCentral.apk -Algorithm SHA256).Hash.ToLower()

if (-not $Notas -and (Test-Path release\NOTAS.txt)) { $Notas = (Get-Content release\NOTAS.txt -Raw -Encoding utf8).Trim() }

$json = [ordered]@{
    versionCode = $code
    versionName = $name
    apk         = "https://raw.githubusercontent.com/ajpfox10/REP-PORTAFOLIO/main/precios-mercado/release/PreciosMercadoCentral.apk"
    sha256      = $sha
    notas       = $Notas
} | ConvertTo-Json
[IO.File]::WriteAllText("$PSScriptRoot\$vj", $json, (New-Object Text.UTF8Encoding $false))

Write-Host ""
Write-Host "[OK] Publicada la $name en release\  (sha256 $sha)" -ForegroundColor Green
Write-Host "     Falta subirla:  D:\Repositorios\sync-repos.cmd   y despues   D:\Repositorios\git_sync.bat"
Write-Host "     Unos minutos despues las apps instaladas la ofrecen al abrirse."
