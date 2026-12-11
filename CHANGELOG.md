# Sin publicar (rama store-capturas)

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

