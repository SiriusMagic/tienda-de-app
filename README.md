# Tienda (la tienda de la familia)

Instala y actualiza las 38 apps de la familia, de Stone y Arka a Herramientas y la propia Tienda, desde sus repos de
GitHub, sin copiar APK a mano. En el teléfono se llama **Store**.

**Descargar:** [`android/Tienda-0.9.0.apk`](android/Tienda-0.9.0.apk) · Android 8.0 o posterior · `com.zirakusa.tienda`

## Las apps

La versión de cada una no se escribe aquí para que no envejezca: está en [`catalog.json`](catalog.json), que se
actualiza solo, y en la propia Tienda.

| App | Para qué sirve |
|---|---|
| **Música y video** | |
| [Stone](https://github.com/SiriusMagic/Stone) | Reproductor de música |
| [Stone Lite](https://github.com/SiriusMagic/Stone-lite) | Reproductor de música y video, más ligero |
| [Stone Video](https://github.com/SiriusMagic/Stone-v-deo-mcp) | Reproductor de video |
| [Grabadora](https://github.com/SiriusMagic/Grabadora-mcp) | Grabadora de sonido |
| **Asistente** | |
| [Arka](https://github.com/SiriusMagic/Gateway-Hub-MCP) | Un solo enlace para que una IA use las demás apps (antes Gateway Hub) |
| [Arka Servidor](https://github.com/SiriusMagic/Gateway-Hub-MCP/tree/main/servidor) | Un teléfono viejo ejecuta el modelo para Arka |
| **Comunicación** | |
| [Teléfono](https://github.com/SiriusMagic/Tel-fono.mcp) | Marcador y llamadas recientes |
| [SMS](https://github.com/SiriusMagic/SMS) | Mensajes de texto |
| [Walkie-Talkie](https://github.com/SiriusMagic/Walki-talkie-) | Chat y voz entre teléfonos cercanos, sin internet |
| **Día a día** | |
| [Reloj](https://github.com/SiriusMagic/Reloj-mcp) | Alarmas, reloj mundial, temporizador y cronómetro |
| [Calendario](https://github.com/SiriusMagic/Calendario-mcp) | Eventos y calendario |
| [Notas](https://github.com/SiriusMagic/Notas.mcp) | Notas y tareas |
| [Clima](https://github.com/SiriusMagic/Clima-mcp) | El tiempo de tus lugares |
| [Calculadora](https://github.com/SiriusMagic/Calculadora.mcp) | Calculadora con historial |
| **Fotos y archivos** | |
| [Cámara](https://github.com/SiriusMagic/C-mara-mcp) | Fotos y video |
| [Galería](https://github.com/SiriusMagic/Galer-a-mcp) | Galería local y privada (Luma) |
| [Búsqueda de Galería](https://github.com/SiriusMagic/Galer-a-mcp/tree/main/android/busqueda) | Complemento de Galería: buscar fotos por lo que se ve |
| [Filem](https://github.com/SiriusMagic/Filem.mcp) | Administrador de archivos; envía carpetas a otro teléfono con Stone Drop |
| [QR](https://github.com/SiriusMagic/Qr-mcp) | Lee y crea códigos QR y de barras |
| **Taller y medición** | |
| [Herramientas](https://github.com/SiriusMagic/Nivel-burbuja-mcp) | Nivel, metro, doblado de tubo EMT y calculadoras de obra (antes Nivel) |
| [Brújula](https://github.com/SiriusMagic/Br-jula-mcp...) | Rumbo, alineación en 3D, contador de giros y geología (rumbo y buzamiento) |
| [Redes](https://github.com/SiriusMagic/Analizador-de-redes-mcp) | Analizador de redes y prueba de velocidad |
| **Otros proyectos** | |
| [Neobanco](neobanco/README.md) | Banca digital (prototipo) |
| [Ahorro Familiar](https://github.com/SiriusMagic/Ahorro-familiar) | Caja de ahorro familiar |
| [Trophy Truck](https://github.com/SiriusMagic/Trophy-truck-dashboard) | Panel de control para una camioneta de competición |
| **La tienda** | |
| Store (este repo) | Instala y actualiza todas las anteriores |

## Qué hace (0.9.0)

- **Lista de apps:** cada una con su icono, su versión instalada y la nueva, y el botón **Instalar**, **Actualizar** o
  **Abrir**. **Actualizar todo** va una tras otra, y la Tienda se deja para el final. Desliza hacia abajo para recargar.
- **Actualizaciones pequeñas:** si el catálogo tiene un parche para tu versión, baja solo lo que cambió (por ejemplo, 4,2 MB
  en vez de 91 para Arka 2.2.0 → 2.3.0). El APK que sale es idéntico al publicado; si no, se baja entero.
- **Ficha de cada app:** vídeo de vista previa y capturas a pantalla completa (si la app los publica), novedades y
  «Acerca de esta app», con permisos en palabras, tamaño, Android requerido, compatibilidad con tu teléfono y seguridad
  de los datos.
- **Fallos claros:** cada problema muestra su mensaje y su número, por ejemplo «Error 1309» cuando GitHub no tiene el APK.
- **Ajustes:** descargar solo con Wi‑Fi, mostrar u ocultar las apps no instaladas, buscar novedades al abrir, tema,
  tamaño de letra, pantalla inmersiva e idioma.
- **18 idiomas:** español, inglés y 16 más; esos 16 son traducciones generadas, pendientes de revisión por hablantes nativos.
- Sin anuncios, cuentas ni estadísticas. No tiene Modo MCP a propósito.

## Primeros pasos

1. **Instálala a mano una vez:** descarga [`android/Tienda-0.9.0.apk`](android/Tienda-0.9.0.apk) en el teléfono y ábrelo.
2. La primera vez que pulses Instalar, la Tienda te lleva a Ajustes: **permite «Instalar apps desconocidas»**.
3. Desde ahí se actualiza sola la lista, y cada app (también la Tienda) con un toque.

### Si Android dice que no puede actualizar

La familia cambió de clave de firma. Android no deja actualizar encima de una app firmada con la clave anterior: hay que
**desinstalarla una vez** e instalar la nueva, y al hacerlo se borran los datos que esa app guardaba en el teléfono.
Antes de desinstalar, exporta lo que quieras conservar. Las que la Tienda marca como **«Externa»** tienen otra firma; las
**«Verificada»** se actualizan sin perder nada.

## Seguridad

- Solo descarga por https de `raw.githubusercontent.com` y `media.githubusercontent.com` (los APK en Git LFS), también
  en cada redirección.
- Antes de instalar comprueba que el APK es esa app, en la versión del catálogo, y que lleva **exactamente la misma firma
  que la Tienda**. Si no coincide, no se instala y lo explica. El APK descargado se borra siempre.
- Nunca instala sin que toques un botón.

Firma de la familia (SHA-256), la misma que se ve en Ajustes:

```
63:C0:40:4F:75:B7:5B:3A:D9:5E:B7:31:F1:2F:11:9C:D6:24:EA:EF:77:BF:64:56:45:D9:AC:F0:9D:F9:86:CD
```

## El catálogo se actualiza solo

[`catalog.json`](catalog.json) dice qué versión hay de cada app. El flujo
[`catalog.yml`](.github/workflows/catalog.yml) está programado cada 10 minutos: lee cada repo y solo anuncia un APK que de
verdad se descarga. GitHub puede retrasar esas vueltas, a veces horas: para no esperar, usa **Run workflow** en la pestaña
Actions.

Si una app sigue en la versión anterior, mira el registro del flujo: cuando GitHub limita las peticiones, esa app sale como
«omitida» y basta con volver a lanzarlo.

A mano, con las carpetas de las apps junto a esta:

```bash
python3 tools/update_catalog.py          # lee los APK y CHANGELOG de las carpetas locales
python3 tools/update_catalog.py --check  # además comprueba que cada APK ya está en GitHub
```

Las capturas y el vídeo de cada ficha los genera el flujo `vista-previa.yml`; cómo activarlo en una app está en
[`tools/promo/README.md`](tools/promo/README.md).

## Compilar y probar

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Cómo está hecha por dentro: [`ARQUITECTURA.md`](ARQUITECTURA.md). Cambios por versión: [`CHANGELOG.md`](CHANGELOG.md).

Este repo se llamaba `Contactos-mcp`; la app prueba el nombre nuevo y después el viejo. El código de Contactos vive ahora
en Teléfono y queda en el historial de git.
