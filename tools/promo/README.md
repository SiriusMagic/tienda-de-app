# Vista previa (capturas y vídeo) para Tienda

Cada app puede tener en `main`:

- `store/screenshots/*.png`: capturas que la ficha de Tienda muestra en fila (hasta 8).
- `store/preview.mp4`: vídeo corto (hasta 12 MB) que la ficha muestra primero, con «Ver el vídeo».

No se dibujan a mano: salen de las **pruebas de capturas de Robolectric** de la app (Roborazzi), así siempre muestran la
versión real. `render.cjs` elige las capturas, las anima con **GSAP** en Chromium (Playwright) fotograma a fotograma y
**ffmpeg** hace el MP4 (720×1280, 30 fps, H.264). Es el mismo enfoque de HyperFrames o Remotion (una página web que se
graba como vídeo) sin depender de sus licencias ni de React.

## Activarlo en una app

1. `store/promo.json` con el guion:

   ```json
   {
     "name": "Nivel",
     "tagline": "Frase corta",
     "color": "#C6F135",
     "icon": "tienda:nivel",
     "beta": "Versión de prueba",
     "outro": "Disponible en Tienda",
     "shotsDir": "android/app/build/screenshots",
     "shots": [{ "file": "nivel-level.png", "caption": "Texto encima de la captura" }]
   }
   ```

   `icon` puede ser `tienda:<id>` (el icono del catálogo) o una ruta dentro del repo. `beta` es opcional.

2. `.github/workflows/vista-previa.yml` en el repo de la app:

   ```yaml
   name: vista-previa
   on:
     workflow_dispatch:
     push:
       branches: [main]
       paths: ["android/*.apk", "store/promo.json"]
   permissions:
     contents: write
   jobs:
     promo:
       uses: SiriusMagic/tienda-de-app/.github/workflows/vista-previa.yml@main
   ```

   Si el proyecto Gradle no está en `android/` o la prueba no se llama `ScreenshotsTest`, pasa `with: gradle-dir` y
   `screenshots-task`.

## A mano

```bash
cd tools/promo && npm install --no-save gsap@3   # Playwright y ffmpeg ya instalados
node render.cjs /ruta/al/repo/de/la/app            # tras correr sus pruebas de capturas
```
