# Tienda (la tienda de la familia): reglas para agentes

- Lee `ARQUITECTURA.md` y abre solo los archivos que necesites.
- Pruebas: `cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` (debe pasar todo).
  Nunca desactives ni saltes una prueba. Lint sin avisos nuevos. Las pruebas no usan internet (`FakeEngine`).
- Cada versión: sube `versionCode` y `versionName`, copia el APK a `android/Tienda-<versión>.apk` (borra el anterior)
  y anótalo en `CHANGELOG.md`. El catálogo se actualiza solo: `.github/workflows/catalog.yml` corre cada 10 minutos (o al recibir `apk-publicado`) y ejecuta
  `python3 tools/update_catalog.py --remote`, que lee cada app de su repo en GitHub y solo anuncia un APK que de verdad
  descarga (si no, se queda la versión anterior). No hace falta tocar `catalog.json` a mano; «Run workflow» lo fuerza.
- Parches: `tools/parches.py` (también lo corre el workflow) hace `patches/<app>-<vieja>-<nueva>.parche` con el motor en Rust
  `android/motor` y lo apunta en `catalog.json` solo si el APK rehecho es idéntico. La zlib de `motor/zlib` va sin cambios y
  dentro del motor: con otra (la del teléfono, miniz, zlib-rs) el APK no saldría igual. Un parche nunca decide nada: el
  resultado pasa por el SHA-256 y por `ApkCheck.verify`, y cualquier fallo acaba en la descarga entera.
- A mano (opcional, con las carpetas locales): `python3 tools/update_catalog.py` (lee los repos locales; con `--check`
  comprueba que cada APK ya está en GitHub) y sube `catalog.json` e `icons/`. Los iconos los dibuja `tools/icons.py` y
  necesita `pip install cairosvg pillow`; el modo remoto no los regenera, solo usa los que ya están en `icons/`.
  `CatalogTest` valida el catálogo.
- Reglas puras (catálogo, versiones y estado de cada fila, direcciones permitidas, orden de «Actualizar todo», firma)
  en `data/`, sin Android y con pruebas. Las pantallas solo pintan y avisan. Todo lo de Android vive en `Platform`,
  `Installer`, `Net` y `AndroidEngine`.
- Internet: solo `Net`, solo https y solo `raw.githubusercontent.com` y `media.githubusercontent.com/media/` (este último
  solo para los APK que Git LFS guarda; `AllowedHost`, también en cada redirección). Nunca otra dirección, aunque venga en
  el catálogo. La dirección base es una sola constante (`Sources.BASE`).
- Firma obligatoria: antes de instalar, `ApkCheck.verify` (mismo paquete, mismo versionCode y exactamente la misma firma
  que Tienda). **Nunca** se instala algo con otra firma, ni se añade una forma de saltarse la comprobación.
- Tienda nunca instala sola: siempre tras un toque del usuario («Instalar», «Actualizar», «Actualizar todo»), con el
  instalador de Android. El APK descargado se borra siempre. Tienda se actualiza la última.
- «Desinstalar» solo abre el diálogo de Android tras un toque (la persona confirma ahí); nunca para Store misma.
- Privacidad: sin anuncios ni estadísticas; solo guarda el último catálogo (fuera de copias). No envía nada.
- Prohibido: `eval`, motores de scripts, `QUERY_ALL_PACKAGES`, SQL concatenado.
- Firma: la de depuración del entorno, igual que el resto de la familia.
- Tienda no tiene Modo MCP a propósito.
