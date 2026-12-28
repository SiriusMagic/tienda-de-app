#!/usr/bin/env python3
"""Regenera catalog.json (raíz del repo) a partir de las carpetas locales de la familia.

Uso (después de cada versión de cualquier app):
    python3 tools/update_catalog.py            # escribe catalog.json
    python3 tools/update_catalog.py --check    # además comprueba que cada APK ya está en GitHub (HEAD)

Para cada app busca el APK que existe en su carpeta (`android/<Prefijo>-<versión>.apk`), lee el paquete, versionCode y
versionName del propio APK con `aapt2 dump badging` (si no hay aapt2, del `build.gradle.kts` confirmado en git) y toma
las novedades de la sección de esa versión en su CHANGELOG.md. También el tamaño del APK, su categoría y su icono de
fábrica, que dibuja en `icons/<id>.png` (tools/icons.py), y la ficha de tools/app_page.py: capturas y descripción de su
carpeta fastlane (la misma de F-Droid), Android mínimo, fecha del APK y licencia. Nunca escribe en los otros repos.

Una app en pausa (su carpeta no está en este entorno) conserva su entrada del catalog.json anterior y su
icono: Tienda la sigue ofreciendo en su última versión publicada. Una app sin carpeta y sin entrada previa es un error.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request

import app_page  # tools/app_page.py: capturas, descripción, Android, fechas, licencia, permisos y seguridad de los datos
import icons  # tools/icons.py: el icono de fábrica de cada app como PNG (pip install cairosvg)
from app_page import under  # «android/» o «» si el proyecto Android está en la raíz del repo (Stone Lite)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.dirname(ROOT)  # las carpetas de la familia viven junto a esta
BASE = "https://raw.githubusercontent.com/SiriusMagic/"  # el mismo que Sources.BASE en la app
# Las APK que Git LFS guarda: raw.githubusercontent.com solo devuelve el puntero, así que van por aquí (AllowedHost.MEDIA).
LFS_BASE = "https://media.githubusercontent.com/media/SiriusMagic/"

# id, nombre, carpeta local, repo en GitHub, carpeta del APK ("" = la raíz del repo), nombre del APK (con {v}), paquete, color
APPS = [
    ("stone", "Stone", "Stone", "Stone", "android-native", "Stone-{v}-optimized.apk", "com.zirakusa.stone.kotlin.preview", "#8E7CF0"),
    ("stone-lite", "Stone Lite", "stone-lite", "Stone-lite", "", "StoneLite-{v}.apk", "com.zirakusa.stonelite", "#6FA8DC"),
    ("stone-video", "Stone Video", "stone-v-deo-mcp", "Stone-v-deo-mcp", "android-native", "StoneVideo-{v}.apk", "com.zirakusa.stone.video", "#E85D9A"),
    ("gateway-hub", "Arka", "gateway-hub-mcp", "Gateway-Hub-MCP", "arka2/android", "Arka-{v}.apk", "com.zirakusa.gatewayhub", "#E8B931"),
    ("arka-servidor", "Arka Servidor", "gateway-hub-mcp", "Gateway-Hub-MCP", "servidor", "Arka-Servidor-{v}.apk", "com.zirakusa.arkaservidor", "#8CC9A1"),
    ("telefono", "Teléfono", "tel-fono.mcp", "Tel-fono.mcp", "android", "Telefono-{v}.apk", "com.zirakusa.telefono", "#4CE08A"),
    ("sms", "SMS", "sms", "SMS", "android", "SMS-{v}.apk", "com.zirakusa.sms", "#4FC3F7"),
    ("reloj", "Reloj", "reloj-mcp", "Reloj-mcp", "android", "Reloj-{v}.apk", "com.zirakusa.reloj", "#FF9A1F"),
    ("calendario", "Calendario", "calendario-mcp", "Calendario-mcp", "android", "Calendario-{v}.apk", "com.zirakusa.calendario", "#EB4D3D"),
    ("notas", "Notas", "notas.mcp", "Notas.mcp", "android", "Notas-{v}.apk", "com.zirakusa.notas", "#F5C518"),
    ("clima", "Clima", "clima-mcp", "Clima-mcp", "android", "Clima-{v}.apk", "com.zirakusa.clima", "#2F80ED"),
    ("camara", "Cámara", "c-mara-mcp", "C-mara-mcp", "android", "Camara-{v}.apk", "com.zirakusa.camara", "#9E9E9E"),
    ("qr", "QR", "qr-mcp", "Qr-mcp", "android", "QR-{v}.apk", "com.zirakusa.qr", "#26A69A"),
    ("redes", "Redes", "analizador-de-redes-mcp", "Analizador-de-redes-mcp", "android", "Redes-{v}.apk", "com.zirakusa.redes", "#2E9E5B"),
    ("brujula", "Brújula", "br-jula-mcp...", "Br-jula-mcp...", "android", "Brujula-{v}.apk", "com.zirakusa.brujula", "#FF3B30"),
    ("nivel", "Herramientas", "nivel-burbuja-mcp", "Nivel-burbuja-mcp", "android", "Herramientas-{v}.apk", "com.zirakusa.nivel", "#C6F135"),
    ("calculadora", "Calculadora", "calculadora.mcp", "Calculadora.mcp", "android", "Calculadora-{v}.apk", "com.zirakusa.calculadora", "#FFB300"),
    ("filem", "Filem", "filem.mcp", "Filem.mcp", "android", "Filem-{v}.apk", "com.zirakusa.filem", "#7FD49B"),
    ("luma", "Galería", "galer-a-mcp", "Galer-a-mcp", "android", "Luma-{v}.apk", "app.luma.gallery", "#B388FF"),
    ("luma-busqueda", "Búsqueda de Galería", "galer-a-mcp", "Galer-a-mcp", "android/busqueda", "Luma-Busqueda-{v}.apk", "app.luma.busqueda", "#9CCBE0"),
    ("grabadora", "Grabadora", "grabadora-mcp", "Grabadora-mcp", "android", "Grabadora-{v}.apk", "com.zirakusa.grabadora", "#E53935"),
    # Neobanco: repo privado; aquí solo están su APK y sus textos (carpeta neobanco/).
    ("neobanco", "Neobanco", os.path.basename(ROOT), "tienda-de-app", "neobanco", "Neobanco-{v}.apk", "com.zirakusa.neobanco", "#7C3AED"),
    ("ahorro-familiar", "Ahorro Familiar", "Ahorro-familiar", "Ahorro-familiar", "android-native", "AhorroFamiliar-{v}.apk", "com.zirakusa.ahorrofamiliar", "#10B981"),
    ("trophy-truck", "Trophy Truck", "Trophy-truck-dashboard", "Trophy-truck-dashboard", "android-native", "TrophyTruck-{v}.apk", "com.zirakusa.trophytruck", "#FF6B00"),
    ("walkie", "Walkie-Talkie", "walki-talkie-", "Walki-talkie-", "android", "Walkie-{v}.apk", "com.zirakusa.walkie", "#00BFA5"),
    # Gigas: su repo es privado, así que aquí solo están los APK, su version.txt, su README y su CHANGELOG (carpeta gigas/).
    ("gigas", "Gigas", os.path.basename(ROOT), "tienda-de-app", "gigas/cliente", "Gigas-{v}.apk", "com.zirakusa.gigas", "#075BEA"),
    ("gigas-vendedor", "Gigas Vendedor", os.path.basename(ROOT), "tienda-de-app", "gigas/vendedor", "Gigas-Vendedor-{v}.apk", "com.zirakusa.gigas.vendedor", "#091B38"),
    # Las apps Stone de prueba: sus repos son privados, así que aquí solo están los APK y sus textos (carpeta stone/).
    ("stone-bench", "Stone Bench", os.path.basename(ROOT), "tienda-de-app", "stone/bench", "Stone-Bench-{v}.apk", "com.zirakusa.stone.bench", "#4DB6AC"),
    ("stone-drop", "Stone Drop", os.path.basename(ROOT), "tienda-de-app", "stone/drop", "Stone-Drop-{v}.apk", "com.zirakusa.stone.drop", "#1F62A8"),
    ("stone-focus", "Stone Focus", os.path.basename(ROOT), "tienda-de-app", "stone/focus", "Stone-Focus-{v}.apk", "com.zirakusa.focus", "#A4D233"),
    ("stone-seismic", "Stone Seismic", os.path.basename(ROOT), "tienda-de-app", "stone/seismic", "Stone-Seismic-{v}.apk", "com.zirakusa.seismic", "#EF6C3B"),
    ("stone-geo", "Stone Geo", os.path.basename(ROOT), "tienda-de-app", "stone/geo", "Stone-Geo-{v}.apk", "com.zirakusa.stonegeo", "#B07D4B"),
    ("stone-phys", "Stone Phys", os.path.basename(ROOT), "tienda-de-app", "stone/phys", "Stone-Phys-{v}.apk", "com.zirakusa.stone.phys", "#5C6BC0"),
    ("stone-sim", "Stone Sim", os.path.basename(ROOT), "tienda-de-app", "stone/sim", "Stone-Sim-{v}.apk", "com.zirakusa.stonesim", "#26C6DA"),
    ("stone-sonar", "Stone Sonar", os.path.basename(ROOT), "tienda-de-app", "stone/sonar", "Stone-Sonar-{v}.apk", "com.zirakusa.sonar", "#00ACC1"),
    ("stone-wind", "Stone Wind", os.path.basename(ROOT), "tienda-de-app", "stone/wind", "Stone-Wind-{v}.apk", "com.stone.wind", "#EC7063"),
    ("stone-enjambre", "Stone Enjambre", "Stone", "Stone", "enjambre", "Stone-Enjambre-{v}.apk", "com.zirakusa.stone.enjambre", "#FF9D45"),
    # Tienda: este repo, en GitHub `tienda-de-app` (antes Contactos-mcp; la app prueba los dos nombres).
    ("tienda", "Store", os.path.basename(ROOT), "tienda-de-app", "android", "Tienda-{v}.apk", "com.zirakusa.tienda", "#3DDC97"),
]


# La categoría que se ve en Store bajo el nombre.
CATEGORIES = {
    "stone": "Música", "stone-lite": "Música", "stone-video": "Video", "gateway-hub": "Asistente", "arka-servidor": "Asistente", "telefono": "Comunicación", "sms": "Comunicación",
    "reloj": "Herramientas", "calendario": "Productividad", "notas": "Productividad", "clima": "El tiempo", "camara": "Fotografía",
    "qr": "Herramientas", "redes": "Herramientas", "brujula": "Herramientas", "nivel": "Herramientas",
    "calculadora": "Herramientas", "filem": "Archivos", "luma": "Fotografía", "luma-busqueda": "Fotografía", "grabadora": "Audio",
    "neobanco": "Finanzas", "ahorro-familiar": "Finanzas", "trophy-truck": "Negocios", "walkie": "Comunicación",
    "tienda": "Tienda", "gigas": "Herramientas", "gigas-vendedor": "Negocios",
    "stone-bench": "Herramientas",
    "stone-drop": "Archivos",
    "stone-focus": "Herramientas",
    "stone-seismic": "Herramientas",
    "stone-geo": "Herramientas",
    "stone-phys": "Herramientas",
    "stone-sim": "Herramientas",
    "stone-sonar": "Herramientas",
    "stone-wind": "Fotografía",
    "stone-enjambre": "Música",
}
ICONS = os.path.join(ROOT, "icons")
STORE_REPO = "tienda-de-app"


def aapt2():
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "/opt/android-sdk"
    tools = os.path.join(sdk, "build-tools")
    if not os.path.isdir(tools):
        return None
    for v in sorted(os.listdir(tools), reverse=True):
        path = os.path.join(tools, v, "aapt2")
        if os.access(path, os.X_OK):
            return path
    return None


def badging(tool, apk):
    out = subprocess.run([tool, "dump", "badging", apk], capture_output=True, text=True, check=True).stdout
    m = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", out)
    if not m:
        raise SystemExit(f"No se pudo leer {apk}")
    return m.group(1), int(m.group(2)), m.group(3)


HOSTED = {"neobanco", "gigas", "gigas-vendedor"} | {f"stone-{x}" for x in ("bench", "drop", "focus", "seismic", "geo", "phys", "sim", "sonar", "wind")}  # apps de repos privados: sin código aquí; la versión está en version.txt
OWN_README = {"arka-servidor", "luma-busqueda", "stone-enjambre"} | HOSTED
GRADLES = ("build.gradle.kts", "build.gradle")  # Kotlin, y Groovy (Arka 2, con React Native)


def gradle_version(text):
    """Paquete, versionCode y versionName de un build.gradle: `clave = valor` (Kotlin) o `clave valor` (Groovy)."""
    def value(pattern):
        return re.search(r"^\s*" + pattern, text, re.M).group(1)
    return (value(r'applicationId(?:\s*=\s*|\s+)"([^"]+)"'), int(value(r"versionCode(?:\s*=\s*|\s+)(\d+)")),
            value(r'versionName(?:\s*=\s*|\s+)"([^"]+)"'))


def from_gradle(folder, module):
    for name in GRADLES:
        r = subprocess.run(["git", "-C", folder, "show", f"HEAD:{under(module)}app/{name}"], capture_output=True, text=True)
        if r.returncode == 0:
            return gradle_version(r.stdout)
    raise SystemExit(f"{folder}/{module}: no hay build.gradle en git")


def apk_url(repo, apk_dir, file_name, folder=None):
    """La dirección pública del APK. GitHub guarda algunos en LFS: raw devuelve entonces solo el puntero de 132 bytes,
    así que se mira lo que sirve raw (no el repo local, que puede ir por delante) y, si es puntero, se usa media.
    Si aún no está subido, decide la regla de LFS del repo local ([folder]): un APK en LFS nunca va por raw."""
    rel = f"{under(apk_dir)}{file_name}"
    raw = f"{BASE}{repo}/main/{rel}"
    try:
        with urllib.request.urlopen(urllib.request.Request(raw, headers={"Range": "bytes=0-63"}), timeout=30) as r:
            head = r.read(64)
    except urllib.error.HTTPError:
        if folder and in_lfs(folder, rel):
            return f"{LFS_BASE}{repo}/main/{rel}"
        return raw  # no existe aún: el --check lo dirá
    if head.startswith(b"version https://git-lfs.github.com/spec/"):
        return f"{LFS_BASE}{repo}/main/{rel}"
    return raw


def in_lfs(folder, rel):
    """True si el repo local guarda [rel] con Git LFS (según su .gitattributes)."""
    out = subprocess.run(["git", "-C", folder, "check-attr", "filter", "--", rel], capture_output=True, text=True)
    return out.returncode == 0 and out.stdout.strip().endswith(": filter: lfs")


def find_apk(folder, apk_dir, pattern):
    regex = re.compile("^" + re.escape(pattern).replace(re.escape("{v}"), r"([0-9][0-9.]*)") + "$")
    found = []
    for f in os.listdir(os.path.join(folder, apk_dir)):
        m = regex.match(f)
        if m:
            found.append((m.group(1), f))
    if not found:
        raise SystemExit(f"{folder}/{apk_dir}: no hay ningún APK «{pattern}»")
    # Se guardan las dos últimas versiones (la nueva y la anterior): se anuncia la más alta.
    found.sort(key=lambda vf: tuple(int(x) for x in vf[0].split(".") if x.isdigit()), reverse=True)
    return found[0]


def notes(folder, version):
    """Las novedades de esa versión en el CHANGELOG: los títulos en negrita, o la primera frase."""
    path = os.path.join(folder, "CHANGELOG.md")
    if not os.path.exists(path):
        return ""
    return notes_from_text(open(path, encoding="utf-8").read(), version)


def notes_from_text(text, version):
    lines = text.splitlines()
    section, inside = [], False
    for line in lines:
        if line.startswith("#"):
            if inside:
                break
            inside = re.search(r"(^|[^0-9.])" + re.escape(version) + r"([^0-9.]|$)", line) is not None
            continue
        if inside:
            section.append(line)
    body = " ".join(s.strip() for s in section)
    # Los títulos en negrita al principio de cada punto («- **Conectar todas** …»); si no hay, cualquier negrita.
    heads = [m.group(1) for s in section for m in [re.match(r"\s*-\s+\*\*([^*]+)\*\*", s)] if m]
    bold = [b.strip().rstrip(":").strip() for b in (heads or re.findall(r"\*\*([^*]+)\*\*", body))]
    if bold:
        seen = []
        for b in bold:
            if b not in seen:
                seen.append(b)
        out = ", ".join(seen[:4])
    else:
        first = body.lstrip("- ").replace("`", "")
        out = re.split(r"(?<=[.!?])\s", first, maxsplit=1)[0]
    out = out.replace("`", "")
    return out if len(out) <= 160 else out[:157].rstrip() + "…"


DEVELOPER = "Zirakusa"  # el nombre del paquete de la familia (com.zirakusa.*); cambiarlo aquí cambia la ficha


def facts(tool, apk):
    """Real facts from the APK: the lowest Android it runs on, and the permissions it asks for (no guesses)."""
    out = subprocess.run([tool, "dump", "badging", apk], capture_output=True, text=True, check=True).stdout
    sdk = re.search(r"minSdkVersion:'(\d+)'", out)
    perms = re.findall(r"uses-permission: name='([^']+)'", out)
    return (int(sdk.group(1)) if sdk else 0), sorted(set(perms))


def about(folder):
    """The first paragraph of the app's own README (after its title), as the app's description; empty if none."""
    path = os.path.join(folder, "README.md")
    if not os.path.exists(path):
        return ""
    return about_from_text(open(path, encoding="utf-8").read())


def about_from_text(text):
    lines = text.splitlines()
    para = []
    for line in lines:
        text = line.strip()
        if not text or text.startswith("#"):
            if para:
                break
            continue
        if text.startswith(("|", "- ", "* ", "```", ">")):
            break
        para.append(text)
    text = re.sub(r"[`*_]|\[([^\]]+)\]\([^)]+\)", lambda m: m.group(1) if m.group(0).startswith("[") else "", " ".join(para))
    return text.strip()[:600]


def screenshots(folder, repo):
    """Real screenshots the app keeps in store/screenshots/ (PNG or JPG), as raw URLs. None yet means none shown."""
    folder_shots = os.path.join(folder, "store", "screenshots")
    if not os.path.isdir(folder_shots):
        return []
    names = sorted(n for n in os.listdir(folder_shots) if n.lower().endswith((".png", ".jpg")))[:8]
    return [f"{BASE}{repo}/main/store/screenshots/{n}" for n in names]


# ---------------------------------------------------------------------------------------------------------------------
# Modo remoto (`--remote`): lo que corre solo en GitHub Actions cada 10 minutos. No necesita las carpetas locales: lee
# cada app de su repo público (raw) y solo publica un APK que de verdad se descarga. Si algo falla en una app, se queda
# su entrada anterior del catalog.json: nunca se publica un APK que no baja o cuya firma no cuadra con el catálogo.
# ---------------------------------------------------------------------------------------------------------------------

def fetch(url):
    """El texto de una dirección pública, o None si no existe (404); otros fallos suben como excepción."""
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "tienda-catalogo"}), timeout=60) as r:
            return r.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        raise


def remote_size(url):
    """El tamaño que sirve la dirección del APK (0 si no responde 200)."""
    try:
        with urllib.request.urlopen(urllib.request.Request(url, method="HEAD", headers={"User-Agent": "tienda-catalogo"}), timeout=60) as r:
            return int(r.headers.get("Content-Length") or 0) if r.status == 200 else 0
    except urllib.error.HTTPError:
        return 0


def remote_screenshots(repo):
    """Las capturas de store/screenshots/ en el repo (si las hay), como direcciones raw."""
    try:
        with urllib.request.urlopen(urllib.request.Request(
                f"https://api.github.com/repos/SiriusMagic/{repo}/contents/store/screenshots?ref=main",
                headers={"User-Agent": "tienda-catalogo", "Accept": "application/vnd.github+json"}), timeout=60) as r:
            items = json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return []
        raise
    names = sorted(i["name"] for i in items if i.get("name", "").lower().endswith((".png", ".jpg")))[:8]
    return [f"{BASE}{repo}/main/store/screenshots/{n}" for n in names]


def remote_video(repo):
    """El vídeo de vista previa store/preview.mp4 del repo, si existe y pesa menos de 12 MB (lo que Tienda acepta)."""
    url = f"{BASE}{repo}/main/store/preview.mp4"
    size = remote_size(url)
    return url if 0 < size <= 12 * 1024 * 1024 else None


def remote_app(entry, previous, tool):
    """Una app desde GitHub. Devuelve su entrada del catálogo, o None (y el motivo) si no se puede publicar ahora."""
    app_id, name, _local, repo, apk_dir, pattern, package, color = entry
    sources = ["version.txt"] if app_id in HOSTED else [f"app/{g}" for g in GRADLES] + list(GRADLES)  # el complemento de Luma es un módulo, sin «app/»
    gradle = next(filter(None, (fetch(f"{BASE}{repo}/main/{under(apk_dir)}{g}") for g in sources)), None)
    if gradle is None:
        return None, f"no hay {sources[0]} en main"
    pkg, code, vname = gradle_version(gradle)
    if pkg != package:
        return None, f"el paquete es {pkg}, se esperaba {package}"
    file_name = pattern.format(v=vname)
    url = apk_url(repo, apk_dir, file_name)
    size = remote_size(url)
    if size == 0:
        return None, f"{file_name} todavía no descarga (¿falta subirlo a main?)"
    # La misma versión y el mismo archivo que ya anuncia el catálogo: no hace falta descargarlo otra vez.
    if previous and (previous.get("versionCode"), previous.get("versionName"), previous.get("apk"), previous.get("size")) \
            == (code, vname, url, size):
        return previous, ""
    # Lo que dice el propio APK manda: versión, paquete, SDK mínimo y permisos (aapt2 sobre el archivo descargado).
    if tool is None:
        return None, "sin aapt2: no se puede leer el APK"
    with tempfile.TemporaryDirectory() as tmp:
        apk = os.path.join(tmp, file_name)
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "tienda-catalogo"}), timeout=300) as r, open(apk, "wb") as f:
            shutil.copyfileobj(r, f)
        real_pkg, real_code, real_name = badging(tool, apk)
        if (real_pkg, real_code, real_name) != (package, code, vname):
            return None, f"el APK dice {real_pkg} {real_code} {real_name}, el gradle {package} {code} {vname}"
        min_sdk, permissions = facts(tool, apk)
    changelog = fetch(f"{BASE}{repo}/main/{under(apk_dir)}CHANGELOG.md") or fetch(f"{BASE}{repo}/main/CHANGELOG.md") or ""
    # Dos apps en un repo: el README de la raíz habla de la principal, y la otra tiene el suyo en su carpeta.
    own = f"{BASE}{repo}/main/{under(apk_dir)}README.md"
    readme = (fetch(own) if app_id in OWN_README else None) or fetch(f"{BASE}{repo}/main/README.md") or fetch(own) or ""
    return {
        "id": app_id, "name": name, "package": pkg, "versionCode": code, "versionName": vname,
        "apk": url, "notes": notes_from_text(changelog, vname), "color": color,
        "size": size, "category": CATEGORIES[app_id],
        "icon": f"{BASE}{STORE_REPO}/main/icons/{app_id}.png",
        "developer": DEVELOPER, "minSdk": min_sdk, "permissions": permissions,
        "about": about_from_text(readme)[:600], "screenshots": [] if app_id in HOSTED else remote_screenshots(repo),
        **({"video": v} if app_id not in HOSTED and (v := remote_video(repo)) else {}),
    }, ""


def main_remote():
    tool = aapt2()
    catalog_path = os.path.join(ROOT, "catalog.json")
    previous = {}
    if os.path.exists(catalog_path):
        previous = {a["id"]: a for a in json.load(open(catalog_path, encoding="utf-8")).get("apps", [])}
    apps, kept = [], []
    for entry in APPS:
        app_id = entry[0]
        try:
            app, why = remote_app(entry, previous.get(app_id), tool)
        except Exception as e:  # una app rota no tumba el catálogo: se queda la anterior
            app, why = None, f"error: {e}"
        if app is None:
            if app_id in previous:
                apps.append(previous[app_id])
                kept.append(f"{entry[1]}: {why} (se queda {previous[app_id]['versionName']})")
            else:
                kept.append(f"{entry[1]}: {why} (no está en el catálogo)")
            continue
        apps.append(app)
    text = json.dumps({"format": 1, "apps": apps}, ensure_ascii=False, indent=2) + "\n"
    old = open(catalog_path, encoding="utf-8").read() if os.path.exists(catalog_path) else ""
    with open(catalog_path, "w", encoding="utf-8") as f:
        f.write(text)
    for line in kept:
        print("omitida:", line)
    print("changed" if text != old else "unchanged")
    if not apps:
        raise SystemExit("ninguna app se pudo leer")


def main():
    if "--remote" in sys.argv:
        return main_remote()
    check = "--check" in sys.argv
    tool = aapt2()
    apps = []
    previous = {}
    catalog_path = os.path.join(ROOT, "catalog.json")
    if os.path.exists(catalog_path):
        previous = {a["id"]: a for a in json.load(open(catalog_path, encoding="utf-8")).get("apps", [])}
    for app_id, name, local, repo, apk_dir, pattern, package, color in APPS:
        if app_id in HOSTED:  # sin código no hay icono ni ficha que leer: la entrada la pone el modo remoto
            if app_id in previous:
                apps.append(previous[app_id])
            continue
        folder = os.path.join(HOME, local)
        if not os.path.isdir(folder):
            old = previous.get(app_id)
            if old is None or old.get("package") != package:
                raise SystemExit(f"{local}: no está en este entorno y no hay una entrada anterior de «{name}» en catalog.json")
            print(f"{name}: en pausa (sin carpeta {local}); se mantiene {old['versionName']} del catálogo anterior")
            apps.append(old)
            continue
        version, file_name = find_apk(folder, apk_dir, pattern)
        apk_path = os.path.join(folder, apk_dir, file_name)
        badging_text = subprocess.run([tool, "dump", "badging", apk_path], capture_output=True, text=True).stdout if tool else ""
        pkg, code, vname = badging(tool, apk_path) if tool else from_gradle(folder, apk_dir)
        if pkg != package or vname != version:
            raise SystemExit(f"{file_name}: es {pkg} {vname}, se esperaba {package} {version}")
        url = apk_url(repo, apk_dir, file_name, folder)
        if check:
            try:
                status = urllib.request.urlopen(urllib.request.Request(url, method="HEAD"), timeout=30).status
            except urllib.error.HTTPError as e:
                status = e.code
            print(f"{status} {url}" + ("" if status == 200 else "   <- todavía no está en GitHub (¿falta subirlo?)"))
        os.makedirs(ICONS, exist_ok=True)
        png = icons.render(folder, apk_dir)
        icon_path = os.path.join(ICONS, f"{app_id}.png")
        if not os.path.exists(icon_path) or open(icon_path, "rb").read() != png:
            with open(icon_path, "wb") as f:
                f.write(png)
        min_sdk, permissions = facts(tool, apk_path) if tool else (0, [])
        apps.append({
            "id": app_id, "name": name, "package": pkg, "versionCode": code, "versionName": vname,
            "apk": url, "notes": notes(folder, vname), "color": color,
            "size": os.path.getsize(apk_path), "category": CATEGORIES[app_id],
            "icon": f"{BASE}{STORE_REPO}/main/icons/{app_id}.png",
            **app_page.page(folder, BASE, repo, apk_dir, file_name, badging_text),
        })
    catalog = {"format": 1, "apps": apps}
    with open(os.path.join(ROOT, "catalog.json"), "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, indent=2)
        f.write("\n")
    for a in apps:
        print(f"{a['name']:<12} {a['versionName']:<8} ({a['versionCode']})  {a['notes'][:70]}")


if __name__ == "__main__":
    main()
