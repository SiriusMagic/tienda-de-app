# Tienda 0.9.0: actualizar bajando solo lo que cambia

- **Actualizaciones pequeñas:** si el catálogo tiene un parche para la versión que está en el teléfono, Tienda baja solo lo
  que cambió y rehace el APK nuevo con el instalado. Medido con versiones ya publicadas: Arka 2.2.0 → 2.3.0 baja 4,2 MB en
  vez de 91; Stone 1.9.1 → 2.0.0, 1,4 en vez de 8,7; Galería 1.3.0 → 1.4.0, 0,7 en vez de 7,3.
- **Igual de seguro:** el APK rehecho tiene que ser idéntico, byte por byte (SHA-256), al publicado, y después pasa la misma
  comprobación de paquete, versión y firma que siempre. Si algo no cuadra, se baja el APK entero.
- **Motor en Rust** (`android/motor`), con la zlib oficial dentro y unos 20 MB de memoria aunque la app sea grande. Los
  parches los hace `tools/parches.py`, que solo anuncia los que salen idénticos.
- El progreso dice lo que de verdad se baja.

# Tienda 0.8.0: vídeo de vista previa

- **Vídeo en la ficha:** si la app tiene `store/preview.mp4` en `main` (hasta 12 MB), la ficha muestra primero un
  recuadro «Ver el vídeo» delante de las capturas. Tienda lo descarga por la misma red segura de siempre (solo
  `raw.githubusercontent.com`), lo guarda en caché (un solo vídeo) y lo reproduce desde el archivo local, en bucle.
  Sin conexión, avisa de que no se pudo cargar.
- **Catálogo:** `tools/update_catalog.py` y `tools/app_page.py` añaden el campo `video` cuando la app lo tiene.

# Tienda 0.7.3

- **Idiomas:** se añaden checo, sueco, turco y chino simplificado con el paquete de Stone (traducciones generadas,
  pendientes de revisión por hablantes nativos).

# Tienda 0.7.2

- **Idiomas:** se añaden ruso, polaco, japonés y neerlandés con el paquete de Stone (traducciones generadas, pendientes de
  revisión por hablantes nativos).

# Tienda 0.7.1

- **Idiomas:** se añaden alemán, francés, italiano y portugués con el paquete de Stone (las traducciones de Store
  son generadas y pueden necesitar revisión de hablantes nativos).

# Tienda 0.7.0

- **Idiomas:** Store se traduce a más idiomas con el paquete de Stone (afrikáans, amárico, árabe y búlgaro en esta
  versión). Los demás idiomas quedan en español e inglés hasta la siguiente tanda.
- **Aviso «Externa»:** una app instalada con otra firma se marca como «Externa» en vez de «Verificada».


# Tienda 0.6.1: códigos de error

- **Códigos de error:** cada fallo muestra su número (por ejemplo «Error 1309») junto al mensaje. Un APK que GitHub no tiene (404 o un archivo de Git LFS sin contenido) ya no se confunde con un problema de conexión: sale como «Error 1309». Con la red, el código incluye el HTTP recibido.

# Tienda 0.6.0: ficha como Google Play y licenci
- **Ficha de cada app como en Google Play**: al tocar una app se ven sus **capturas** en fila (un toque las abre en
  **pantalla completa**, deslizando entre ellas), las novedades, **«Acerca de esta app»** con «Ver más» e
  **«Información de la app»**: versión, actualización, tamaño de descarga, Android requerido y licencia.
- Las capturas y textos salen de la carpeta `fastlane` de cada app, la misma que usa F-Droid (`tools/app_page.py`).
  Cada parte que el catálogo no trae simplemente no se muestra, así que el catálogo actual sigue igual.
- **«Acerca de esta app →»** abre una página completa, como en Google Play: el resumen en letra grande, la descripción
  entera, etiquetas, **«Información de la app»** (versión, actualización, tamaño, SO requerido, ofrecido por, fecha de
  lanzamiento, licencia y **permisos** en palabras con «Ver más»), **«Compatibilidad para este dispositivo»** (según el
  Android y el procesador del teléfono) y **«Seguridad de los datos»** (qué envía a otros servicios, qué recopila y si
  va cifrado). Se cierra con la flecha o con el gesto de atrás.
- Permisos y procesadores salen del APK o del manifiesto; etiquetas, lanzamiento y seguridad de los datos, de
  `tienda/ficha.json` en cada app (la escribe el desarrollador y Store lo dice). Sin reseñas ni valoraciones.
- La página se parece más a Google Play: se titula «Detalles», separa los apartados con líneas, dice «Android 8.0 y
  versiones posteriores», y **«Compatibilidad para dispositivos activos»** muestra el modelo del teléfono
  («Infinix X6873 (este dispositivo)») con Compatibilidad, Versión, Tamaño de descarga y SO requerido; la (i) explica qué
  se compara. **Clasificación por edad** (Todos, +10, Adolescentes, +17) con «Más información», si la app la indica.
  No hay «Descargas»: Store no tiene servidor y GitHub no cuenta las descargas de estos APK.

# Tienda 0.5.2

- **Descargas con barra de segmentos:** bajo el nombre de la app, una barra que se va llenando con el avance real de la
  descarga y un pulso por delante; al comprobar la firma e instalar, solo late. Sustituye al anillo alrededor del icono.
- Sin herramienta MCP: Tienda no tiene Modo MCP a propósito.

# Tienda 0.5.1 (Store)

- **Arreglo: «Store no se instaló: el archivo no es un APK válido».** La dirección de Store 0.5.0 en el catálogo
  apuntaba a una copia que GitHub sirve solo como «puntero» de 132 bytes (Git LFS), no al APK. El catálogo ya apunta
  al archivo real, y Store, si vuelve a recibir un puntero, prueba sola la otra dirección de GitHub
  (media.githubusercontent.com) antes de rendirse.
- `tools/update_catalog.py` ya no escribe esa dirección cuando el APK aún no está subido: mira si el repo lo guarda en LFS.
- Store no tiene Modo MCP a propósito.

# Tienda 0.5.0 (Store)

- **Ficha de cada app, como una tienda:** al tocar una app se ven sus capturas (si la app las publica), la versión, el
  tamaño, el SO requerido (la versión mínima de Android), el desarrollador, «Acerca de esta app» (la primera frase del
  README de la app), las novedades y los permisos que pide.
- **Solo datos reales:** nada de descargas, valoraciones ni opiniones: Tienda no tiene estadísticas ni servidor de
  opiniones, así que esos apartados no aparecen. Cada dato sale del APK, del repositorio o del catálogo.
- El catálogo (`catalog.json`) guarda la versión mínima y los permisos, leídos del APK con `aapt2`, y las capturas que
  cada app tenga en `store/screenshots/`. Las capturas solo se descargan de GitHub, como los iconos.

# Tienda 0.4.1 (Store)

- **Apps en Git LFS**: Teléfono, SMS, Reloj, Redes, Nivel y Galería guardan su APK en Git LFS. Tienda ahora también
  descarga de `media.githubusercontent.com` (solo esa ruta `/media/`, por https), y `catalog.json` apunta ahí esos APK.
  Antes no se podían instalar: `raw` solo devuelve el puntero de LFS, no el APK.

# Tienda 0.4.0 (Store)

- **Ajustes de Stone, compartidos por toda la familia** (módulo `familia`, el mismo código en todas las apps): Ajustes
  suma **Personalización** (Temas y personalización, **Pantalla inmersiva**, Idioma), **Ayuda y
  acerca de Store** (**Opiniones y sugerencias**, **Sobre Store**).
- **Temas y personalización** en su propia página, como en Stone: vista previa en vivo, tema, color de acento con la
  paleta y el mezclador **«Mío»** (cualquier color), **tamaño de letra**, icono de la app y «Restablecer personalización».
- **Nueva: Pantalla inmersiva**: oculta las barras del sistema en toda la app (apagada de fábrica). Android las muestra
  un instante al deslizar desde el borde.
- **Nuevo: Idioma** dentro de la app (Español o English); se abre de nuevo en el elegido.
- **Nueva: Opiniones y sugerencias** (de Stone): reportar error (con categoría), sugerir función o enviar opinión, hasta
  4 capturas y, si quieres, versión, Android y pantalla. Nada se envía solo: eliges la app para compartirlo.
- **Nuevo: Agitar para reportar** (encendido de fábrica, se apaga en Opiniones y sugerencias): una sacudida deliberada
  abre «Reportar error» con la captura de lo que estabas viendo ya adjunta (queda en la memoria temporal de la app).
- **Nueva: Sobre Store**: icono, versión, Calificarnos (GitHub), Política de privacidad, Términos de servicio y Licencias
  de código abierto.
- «Acerca de» pasa a **Sobre Store**; la huella de la firma (SHA‑256) sigue a la vista en Ajustes. Store no tiene Modo MCP.

