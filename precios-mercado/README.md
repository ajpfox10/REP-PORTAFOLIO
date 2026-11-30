# Precios Mercado Central (Android)

App Android que baja los **precios mayoristas de frutas y hortalizas** del
[Mercado Central de Buenos Aires](https://www.mercadocentral.gob.ar/informaci%C3%B3n/precios-mayoristas)
y permite **armar un pedido** contando cuántos bultos y kilos se lleva de cada producto.

## Qué hace

- Entra a la página de precios mayoristas, busca el **ZIP más nuevo** de frutas y de
  hortalizas, lo baja y lee el Excel del **último día** (también se puede elegir otro día del mes).
- Muestra cada producto con su precio **modal por kilo**, y por bulto mínimo / modal / máximo,
  agrupado por especie con el promedio del día.
- Buscador por especie, variedad o procedencia (sin importar acentos).
- **Pedido**: tocás un producto, elegís bultos y/o kilos sueltos y ves el subtotal.
  Abajo queda el total en $, la cantidad de bultos y los kilos. Se puede compartir
  como texto (WhatsApp, etc.) o vaciar. El pedido queda guardado en el celular.
- Sin internet muestra lo último que se bajó.

## Cómo funciona por dentro

| Paso | Archivo |
|---|---|
| Baja la página y los ZIP | `app/src/main/java/.../data/Repositorio.kt` |
| Elige el ZIP más nuevo (los nombres vienen desprolijos: `FRUTRAS_AGOSTO-26_0.zip`, `HORTALIZA_SEPTIENBRE_26_0.zip`...) y separa los días (`RFddmmaa.XLS` / `RHddmmaa.XLS`) | `data/Parser.kt` |
| Lee el Excel | `data/Biff2Reader.kt` |
| Pedido (bultos/kilos, total, guardado) | `data/Pedido.kt`, `ui/PedidoUi.kt` |
| Pantalla principal | `ui/PreciosScreen.kt`, `ui/PreciosViewModel.kt` |

Los `.XLS` del Mercado Central están en formato **Excel 2.1 (BIFF2, de 1987)**, que las
librerías comunes no abren. Por eso hay un lector propio (`Biff2Reader.kt`), que además
decodifica la página de códigos DOS 850 para que "PIÑA" no salga como "PI�A".

Los tests (`app/src/test`) prueban el lector con ZIP reales de noviembre 2026.

## Compilar

Doble clic en **`compilar.cmd`** (o desde una consola):

```
compilar.cmd          compila y corre los tests
compilar.cmd rapido   compila sin tests
```

Deja **`PreciosMercadoCentral.apk`** en esta carpeta.

## Instalar en el celular

- **Opción fácil:** pasar `PreciosMercadoCentral.apk` al celular (WhatsApp, Drive, cable),
  abrirlo y aceptar "Instalar apps de origen desconocido".
- **Por USB:** activar *Depuración USB* en el celular, conectarlo y correr `instalar.cmd`.

> El APK está firmado con la clave de **debug**: sirve para instalarlo en tus celulares,
> pero no para Play Store. Para publicarlo habría que crear una clave propia (keystore).

## Actualizaciones automáticas

Desde la 0.3 la app se fija al abrirse si hay una versión nueva (también con
"Buscar actualización" al final de la lista). Si la hay, la baja, verifica el
sha256 y la instala **encima** de la anterior: la reemplaza y conserva los datos.
La primera vez Android pide habilitar "Permitir de esta fuente".

Lee `release/version.json` del repo público en GitHub
(`raw.githubusercontent.com/ajpfox10/REP-PORTAFOLIO/main/precios-mercado/release/`).

**Para publicar una versión nueva:**

1. Subir `versionCode` (+1) y `versionName` en `app/build.gradle.kts`.
2. Escribir los cambios en `release/NOTAS.txt` (se muestran en el aviso).
3. Correr **`publicar.cmd`**: compila, corre los tests y deja el APK y `version.json` en `release/`.
4. Subir con `D:\Repositorios\sync-repos.cmd` y `git_sync.bat`.
   A los pocos minutos las apps instaladas la ofrecen.

> **Clave de firma:** todas las versiones se firman con la clave de `C:\android-tools\keys\`
> (`precios-mercado-release.jks` desde la 0.7 + `firma.properties` con `storeFile`, `storePassword`,
> `keyAlias`, `keyPassword`). No está en el repo. **Hacer backup de esa carpeta**: si se pierde,
> las versiones nuevas no se pueden instalar encima (habría que desinstalar la app,
> perdiendo el pedido guardado).

## Página de descarga

<https://ajpfox10.github.io/precios-mercado/> — botón de descarga y pasos para instalar
(avisos de Chrome, "Permitir de esta fuente" y Play Protect). El código de la página está en
`web/index.html` y se publica en el repo público `ajpfox10/precios-mercado` (GitHub Pages).
El botón apunta al APK de `release/` en este repo, así que siempre baja la última versión
publicada. Desde la app: menú ⋮ → "Compartir la app".

## Preparar una PC nueva

En esta PC ya está todo en `C:\android-tools`. En otra PC:

1. **JDK 17** (Temurin) descomprimido en `C:\android-tools\jdk-17...`
   (o setear `JAVA_HOME` apuntando a un JDK 17).
2. **Android command-line tools** en `C:\android-tools\sdk\cmdline-tools\latest`, y luego:
   ```
   sdkmanager --sdk_root=C:\android-tools\sdk --licenses
   sdkmanager --sdk_root=C:\android-tools\sdk "platform-tools" "platforms;android-35" "build-tools;35.0.0"
   ```
3. Si el JDK o el SDK están en otro lado, setear `JAVA_HOME` / `ANDROID_HOME` antes de `compilar.cmd`.

Gradle se baja solo la primera vez (`gradlew.bat`).

## Subir a git

Este proyecto se sincroniza como el resto de `C:\apps`:

1. `D:\Repositorios\sync-repos.cmd` copia `C:\apps\precios-mercado` → `D:\Repositorios\precios-mercado`
   (sin `build`, `.gradle`, APK ni `local.properties`).
2. `D:\Repositorios\git_sync.bat` hace commit y push a GitHub.

## Datos técnicos

Kotlin 2.0 · Jetpack Compose (Material 3) · minSdk 26 (Android 8) · targetSdk 35 · sin dependencias de red externas
(usa `HttpURLConnection` y `java.util.zip`).
