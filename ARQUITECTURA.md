# Arquitectura de Tienda

Tienda descarga `catalog.json` (raíz de este repo) y, cuando el usuario lo pide, el APK de cada app de la familia; lo
comprueba y lo instala con el instalador de Android.

Carpeta = package (`android/app/src/main/java/com/zirakusa/tienda/`):

| Carpeta | Qué hay |
|---|---|
| `data/` | Lógica pura, con pruebas. `Sources` (`AllowedHost`: solo https a `raw.githubusercontent.com` y a `media.githubusercontent.com` (APK en Git LFS); `Sources.BASE` y el repo con su nombre nuevo `tienda-de-app` antes que el viejo `Contactos-mcp`, para el catálogo y el APK de Tienda). `Catalog` (`CatalogParser`; opcionales `size`, `category` e `icon` —un PNG en `raw.githubusercontent.com`—, que si están mal se ignoran: un archivo roto es error; una app con un campo malo, repetida o con un APK fuera de `AllowedHost` se deja fuera). `Versions` (`compareNames`, `RowState` por versionCode: No instalada, Al día, Actualizar; `UpdateAll.order`: Tienda la última). `ApkCheck` (`verify`: paquete, versionCode y firma igual a la de Tienda; `Problem`). `StoreSettings` (ajustes tipados sobre `KeyValues`: tema, solo con Wi‑Fi, mostrar no instaladas, buscar al abrir) y `SettingsRules` (filas visibles, huella `63:C0:…`). |
| `ui/` | `StoreState` (único dueño del estado: filas, carga, error del catálogo, instalación en curso y cola, fallo, notas abiertas, captura abierta en pantalla completa, permiso) y la interfaz `Engine` (lo que la app hace fuera de la pantalla; `FakeEngine` en pruebas). |
| `ui/screens/` | `AppRowView` (icono real con anillo de progreso, categoría y versión, etiquetas de tamaño y «Verificada», botón redondeado), `AppDetails` (la ficha al tocar una app, como Google Play: fila de capturas, novedades, la fila «Acerca de esta app →» con etiquetas y «Desinstalar»), `AboutScreen` (la página «Acerca de esta app» / Detalles: resumen grande, descripción, etiquetas, clasificación por edad, «Información de la app» con permisos en palabras de `Permissions`, `CompatSection` con el modelo de este teléfono y `SafetySection`, la tarjeta «Seguridad de los datos»; las piezas pequeñas están en `AboutParts`), `ScreenshotViewer` (las capturas en pantalla completa, se deslizan entre ellas), `IconCard` (Icono de la app), `SettingsScreen` (Ajustes: tema, interruptores y Acerca de con versión, firma y privacidad), `AppsScreen` (cabecera con «Actualizar todo», «Recargar» y Ajustes, avisos y lista que se recarga deslizando), `AppRowView` (punto de color con la inicial, versiones, botón, progreso y novedades) y `Notices` (permiso, mensajes de error claros por cada `Problem`). Solo pintan y avisan. |
| `ui/theme/` | `StoreColors` (sigue al teléfono: negro de noche, claro de día; acento verde). |
| `Net.kt` | OkHttp con un guardián (`AllowedHost`) en cada petición y cada redirección; texto con tope y descarga con progreso. |
| `Platform.kt` | PackageManager: versión instalada, firmas (propias y del APK: `GET_SIGNING_CERTIFICATES` en 28+, `GET_SIGNATURES` antes), «Instalar apps desconocidas», abrir una app. |
| `Installer.kt` | Sesión de `PackageInstaller`, `InstallReceiver` (no exportado) e `Installs` (respuestas por sesión). En 31+, `USER_ACTION_NOT_REQUIRED` para apps que Tienda ya instaló. |
| `data/Patches`, `data/Motor`, `motor/` | «Bajar solo lo que cambia»: `Patches` busca el parche cuyo `from` es el SHA-256 del APK instalado y comprueba el del rehecho; `Motor` es el puente JNI; `motor/` (Rust: `apk` lee el ZIP, `zlib` la zlib oficial incluida, `lib` aplica, `crea` y `bin/parche` hacen parches solo en el ordenador). Trabaja a trozos con un archivo en `cache/apks`. |
| `AndroidEngine.kt` | El `Engine` real: catálogo (y su copia para abrir sin internet), descarga a `cache/apks`, `ApkCheck.verify`, instalación y borrado del APK; capturas de la ficha en `cache/shots` (máx. 3 MB cada una, reducidas al ancho de la pantalla). |
| `MainActivity.kt` | Crea el estado y vuelve a leer todo al volver a la app (tras Ajustes o una instalación). |

`catalog.json`: `{"format": 1, "apps": [{id, name, package, versionCode, versionName, apk, notes, color}]}`; `apk` es la
dirección completa: `raw.githubusercontent.com` o, si el APK está en Git LFS (raw solo devuelve un puntero),
`media.githubusercontent.com/media/…`. `color` es `#RRGGBB`. Lo genera `tools/update_catalog.py` leyendo
cada APK (`aapt2 dump badging`, y su tamaño) y su `CHANGELOG.md` en las carpetas locales; `tools/icons.py` dibuja el icono de
fábrica de cada app en `icons/<id>.png` (necesita `pip install cairosvg`).

La ficha de cada app (opcional, campos que faltan o están mal se ignoran): `screenshots` (hasta 8 imágenes png/jpg/webp en
los hosts permitidos), `summary` (≤80), `description` (≤4000), `minSdk`, `updated` (`AAAA-MM-DD`) y `license` (SPDX).
`tools/app_page.py` los lee de la carpeta `fastlane/metadata/android/` de cada app, la misma que usa F-Droid: un solo
juego de capturas sirve para las dos tiendas. Solo cuentan los archivos confirmados en git; las capturas se ven en Store
cuando están en `main` del repo de la app.

`patches` (opcional, hasta 4): `[{from, url, size, sha256}]`; `from` es el SHA-256 del APK viejo, `sha256` el del nuevo y `url` un
`.parche` de `patches/`, más pequeño que el APK. Lo escribe `tools/parches.py`; uno mal escrito se ignora.

`video` (opcional): `store/preview.mp4` en `main` del repo de la app, hasta 12 MB. Store lo baja con `Net` a
`cache/videos` (solo el último) y lo reproduce con `VideoView` desde el archivo local: nunca le pasa una URL al
reproductor, así la regla de hosts permitidos sigue valiendo. Un `video` que no es `.mp4` en un host permitido se ignora.

Las capturas y el vídeo los genera cada app con el flujo reutilizable `.github/workflows/vista-previa.yml`
(Robolectric + GSAP en Chromium + ffmpeg); cómo activarlo en `tools/promo/README.md`.

Para «Acerca de esta app» también (todos opcionales): `tags` (≤5, ≤30 letras), `offeredBy` (≤60), `released`
(`AAAA-MM-DD`), `permissions` (los `uses-permission` del APK o del manifiesto), `abis` (del APK o de `abiFilters`; vacío =
funciona en cualquier procesador) y `safety` (`shared`, `collected`: listas de frases; `encrypted`: true/false, y sin él
la app no envía nada fuera del teléfono) y `rating` (`age`: 3, 10, 13 o 17; `reason`: una frase; la indica el
desarrollador y Store lo dice). Etiquetas, quién la ofrece, lanzamiento, clasificación y seguridad salen de
`tienda/ficha.json` en el repo de cada app; sin ficha, la tarjeta de seguridad dice que el desarrollador aún no lo indicó.

Reglas:
- Texto visible en `res/values/strings.xml` (español) y `values-en`.
- Colores siempre de `StoreColors`.
- Archivos de pantalla de unas 150 líneas como mucho; si crece, se divide.
- `ScreenshotsTest` usa un catálogo falso (`sampleCatalog`) y `FakeEngine`; nada sale a internet.

## Ajustes compartidos (módulo `familia/`)
`android/familia` trae los Ajustes que toda la familia copia de Stone: Temas y personalización (`LookPage`: vista previa,
tema, acento con «Mío», tamaño de letra, icono), Pantalla inmersiva, Idioma, Modo MCP, Opiniones y sugerencias (con
«Agitar para reportar» y captura) y «Sobre Store». El tema de la app lo envuelve con `FamiliaHost` y le pasa sus colores;
Ajustes pinta `FamiliaSettingsRows` y abre `FamiliaPageScreen`. Inicio (el repo de origen) ya no existe: este módulo
se mantiene aquí. Sus pruebas corren con `:app:testDebugUnitTest`.
