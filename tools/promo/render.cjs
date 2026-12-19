// Vista previa para Tienda: copia las capturas elegidas a store/screenshots/ y graba store/preview.mp4.
//
//   node render.cjs <carpeta del repo de la app>
//
// Lee <repo>/store/promo.json:
//   { "name", "tagline", "color" (#RRGGBB), "icon" (opcional: ruta en el repo o «tienda:<id>»), "beta" (opcional, texto de la etiqueta),
//     "outro", "shotsDir" (donde las pruebas de Robolectric dejan los PNG), "shots": [{ "file", "caption" }] }
// Necesita Playwright con Chromium, gsap (npm) y ffmpeg. Las capturas salen de las pruebas, nunca se dibujan a mano.
"use strict";
const fs = require("fs");
const path = require("path");
const { spawn } = require("child_process");
const { chromium } = require("playwright");

const FPS = 30;
const MAX_BYTES = 12 * 1024 * 1024; // lo que Tienda acepta
const MAX_SHOTS = 8;
const COLOR = /^#[0-9a-fA-F]{6}$/;

function fail(msg) { console.error(`promo: ${msg}`); process.exit(1); }

function inside(root, rel) {
  const full = path.resolve(root, rel);
  if (!full.startsWith(path.resolve(root) + path.sep)) fail(`ruta fuera del repo: ${rel}`);
  return full;
}

function config(repo) {
  const file = path.join(repo, "store", "promo.json");
  if (!fs.existsSync(file)) fail(`falta ${file}`);
  const c = JSON.parse(fs.readFileSync(file, "utf8"));
  for (const k of ["name", "tagline", "outro", "shotsDir"]) if (typeof c[k] !== "string" || !c[k]) fail(`falta «${k}»`);
  if (!COLOR.test(c.color || "")) fail("«color» debe ser #RRGGBB");
  if (!Array.isArray(c.shots) || c.shots.length === 0) fail("«shots» vacío");
  if (c.shots.length > MAX_SHOTS) fail(`como mucho ${MAX_SHOTS} capturas`);
  return c;
}

function gsapFile() {
  for (const base of [process.cwd(), __dirname]) {
    try { return require.resolve("gsap/dist/gsap.min.js", { paths: [base] }); } catch (_) { /* siguiente */ }
  }
  fail("no encuentro gsap: npm install gsap");
}

/** Copia las capturas a store/screenshots/1-….png (la carpeta es de esta herramienta: lo viejo se borra). */
function copyShots(repo, c, work) {
  const out = path.join(repo, "store", "screenshots");
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  return c.shots.map((s, n) => {
    if (typeof s.file !== "string" || !s.file.endsWith(".png")) fail(`captura mala: ${JSON.stringify(s)}`);
    const from = inside(repo, path.join(c.shotsDir, s.file));
    if (!fs.existsSync(from)) fail(`no está la captura ${from}: ¿corrieron las pruebas de capturas?`);
    const name = `${n + 1}-${path.basename(s.file)}`;
    fs.copyFileSync(from, path.join(out, name));
    fs.copyFileSync(from, path.join(work, name));
    return { src: name, caption: String(s.caption || "") };
  });
}

async function record(work, promo, video) {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 720, height: 1280 }, deviceScaleFactor: 1 });
  page.on("pageerror", e => console.error(`promo: error en la página: ${e.message}`));
  await page.addInitScript(p => { window.PROMO = p; }, promo);
  await page.goto("file://" + path.join(work, "page.html"));
  await page.waitForFunction(() => typeof window.promoSeek === "function" && [...document.images].every(i => i.complete), null, { timeout: 30000 });
  const length = await page.evaluate(() => window.promoLength);
  const frames = Math.ceil(length * FPS);
  console.log(`promo: ${length.toFixed(1)} s, ${frames} fotogramas`);
  const ff = spawn("ffmpeg", ["-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", String(FPS), "-i", "-",
    "-c:v", "libx264", "-preset", "slow", "-crf", "30", "-pix_fmt", "yuv420p", "-movflags", "+faststart", "-an", video],
  { stdio: ["pipe", "inherit", "inherit"] });
  const done = new Promise((ok, ko) => ff.on("close", code => (code === 0 ? ok() : ko(new Error(`ffmpeg ${code}`)))));
  for (let i = 0; i < frames; i++) {
    await page.evaluate(t => { window.promoSeek(t); }, i / FPS);
    const jpg = await page.screenshot({ type: "jpeg", quality: 88 });
    if (i % 150 === 0) console.log(`promo: fotograma ${i}/${frames}`);
    if (!ff.stdin.write(jpg)) await new Promise(r => ff.stdin.once("drain", r));
  }
  ff.stdin.end();
  await done;
  await browser.close();
  return { frames, seconds: length };
}

async function main() {
  const repo = path.resolve(process.argv[2] || ".");
  const c = config(repo);
  const work = fs.mkdtempSync(path.join(require("os").tmpdir(), "promo-"));
  fs.copyFileSync(path.join(__dirname, "page.html"), path.join(work, "page.html"));
  fs.copyFileSync(gsapFile(), path.join(work, "gsap.min.js"));
  const shots = copyShots(repo, c, work);
  let icon = null;
  if (typeof c.icon === "string" && c.icon) {
    // «tienda:<id>» usa el icono del catálogo (icons/<id>.png de Tienda); otra cosa es una ruta dentro del repo.
    const store = /^tienda:([a-z0-9-]{1,40})$/.exec(c.icon);
    const from = store ? path.join(__dirname, "..", "..", "icons", `${store[1]}.png`) : inside(repo, c.icon);
    if (!fs.existsSync(from)) fail(`no está el icono ${from}`);
    icon = "icon" + path.extname(from);
    fs.copyFileSync(from, path.join(work, icon));
  }
  const promo = { name: c.name, tagline: c.tagline, color: c.color, icon, beta: c.beta || "", outro: c.outro, shots };
  const video = path.join(repo, "store", "preview.mp4");
  const { frames, seconds } = await record(work, promo, video);
  fs.rmSync(work, { recursive: true, force: true });
  const size = fs.statSync(video).size;
  if (size > MAX_BYTES) { fs.rmSync(video); fail(`el vídeo pesa ${size} bytes, más de 12 MB: usa menos capturas`); }
  console.log(`promo: ${shots.length} capturas, ${frames} fotogramas (${seconds.toFixed(1)} s), ${(size / 1048576).toFixed(2)} MB`);
}

main().catch(e => fail(e.stack || String(e)));
