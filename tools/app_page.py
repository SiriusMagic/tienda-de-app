"""La ficha de cada app en Store (como la de Google Play), leída de la carpeta local de la app. La usa update_catalog.py.

Capturas, resumen y descripción salen de la carpeta fastlane de la app (fastlane/metadata/android/…), la misma que lee
F-Droid: un solo juego de imágenes sirve para los dos. Solo cuentan los archivos confirmados en git (los que GitHub
sirve desde `main`). También el Android mínimo, la fecha del APK y la licencia.

Para «Acerca de esta app»: los permisos (del APK o del manifiesto), los procesadores (ABIs, del APK o de abiFilters),
la fecha de lanzamiento (el primer commit del repositorio) y, de tienda/ficha.json en la app, las etiquetas, quién la
ofrece, la clasificación por edad y «Seguridad de los datos» (qué comparte, qué recopila, si va cifrado). Esa ficha la escribe el desarrollador:
Store la muestra con una nota que lo dice. Lo que no encuentra no se escribe, y Store simplemente no muestra esa parte.
"""
import json
import os
import re
import subprocess

FASTLANE = "fastlane/metadata/android"
PICTURES = (".png", ".jpg", ".jpeg", ".webp")
MAX_SCREENSHOTS = 8
# El texto que identifica cada licencia en su archivo LICENSE, y su nombre SPDX.
LICENSES = [
    ("Apache License", "Apache-2.0"), ("MIT License", "MIT"), ("Mozilla Public License Version 2.0", "MPL-2.0"),
    ("GNU AFFERO GENERAL PUBLIC LICENSE", "AGPL-3.0-or-later"), ("GNU GENERAL PUBLIC LICENSE", "GPL-3.0-or-later"),
]


def under(apk_dir):
    """La carpeta del proyecto Android dentro del repo, con «/» al final; vacía si el proyecto está en la raíz."""
    return f"{apk_dir}/" if apk_dir else ""


def git(folder, *args):
    return subprocess.run(["git", "-C", folder, *args], capture_output=True, text=True).stdout


def read(folder, rel, limit):
    path = os.path.join(folder, rel)
    if not os.path.isfile(path):
        return ""
    return open(path, encoding="utf-8").read().strip()[:limit]


def text(folder, name, limit):
    """es-ES primero (Store está en español), si no en-US."""
    for lang in ("es-ES", "en-US"):
        value = read(folder, f"{FASTLANE}/{lang}/{name}", limit)
        if value:
            return value
    return ""


def screenshots(folder, base, repo):
    """Las capturas de teléfono confirmadas en git, en orden (1-…, 2-…), como direcciones públicas de GitHub."""
    for lang in ("en-US", "es-ES"):
        rel = f"{FASTLANE}/{lang}/images/phoneScreenshots"
        files = [f for f in git(folder, "ls-files", rel).splitlines() if f.lower().endswith(PICTURES)]
        if files:
            files.sort(key=lambda f: [int(p) if p.isdigit() else p for p in re.split(r"(\d+)", os.path.basename(f))])
            return [f"{base}{repo}/main/{f}" for f in files[:MAX_SCREENSHOTS]]
    return []


def video(folder, base, repo):
    """store/preview.mp4 confirmado en git (hasta 12 MB), como dirección pública; None si no hay."""
    rel = "store/preview.mp4"
    if rel in git(folder, "ls-files", rel).splitlines() and os.path.getsize(os.path.join(folder, rel)) <= 12 * 1024 * 1024:
        return f"{base}{repo}/main/{rel}"
    return None


def min_sdk(folder, apk_dir, badging_text):
    m = re.search(r"sdkVersion:'(\d+)'", badging_text or "")
    if not m:
        m = re.search(r"minSdk\s*=\s*(\d+)", git(folder, "show", f"HEAD:{under(apk_dir)}app/build.gradle.kts"))
    return int(m.group(1)) if m else 0


def license_of(folder):
    for name in ("LICENSE", "LICENSE.md", "LICENSE.txt", "COPYING"):
        head = read(folder, name, 400)
        if head:
            return next((spdx for words, spdx in LICENSES if words.lower() in head.lower()), "")
    return ""


FICHA = "tienda/ficha.json"
ABIS = ("arm64-v8a", "armeabi-v7a", "armeabi", "x86", "x86_64", "riscv64")


def ficha(folder):
    """tienda/ficha.json confirmada en git; {} si no hay o no es JSON válido (se avisa)."""
    raw = git(folder, "show", f"HEAD:{FICHA}")
    if not raw.strip():
        return {}
    try:
        data = json.loads(raw)
    except ValueError as e:
        print(f"{folder}/{FICHA}: no es JSON válido ({e}); se ignora")
        return {}
    return data if isinstance(data, dict) else {}


def words(value, most, length):
    """Una lista de textos cortos, sin vacíos ni repetidos (lo demás se descarta, como hace Store)."""
    out = []
    for v in value if isinstance(value, list) else []:
        if isinstance(v, str) and v.strip() and len(v.strip()) <= length and v.strip() not in out:
            out.append(v.strip())
    return out[:most]


def safety(data):
    s = data.get("seguridad")
    if not isinstance(s, dict):
        return None
    cifrado = s.get("cifrado")
    return {"shared": words(s.get("comparte"), 8, 120), "collected": words(s.get("recopila"), 8, 120),
            **({"encrypted": cifrado} if isinstance(cifrado, bool) else {})}


def rating(data):
    """«clasificacion»: {"edad": 3|10|13|17, "motivo": "…"}; la indica el desarrollador (Store lo dice)."""
    c = data.get("clasificacion")
    if not isinstance(c, dict) or c.get("edad") not in (3, 10, 13, 17) or isinstance(c.get("edad"), bool):
        return None
    motivo = c.get("motivo") if isinstance(c.get("motivo"), str) else ""
    return {"age": c["edad"], **({"reason": motivo.strip()[:120]} if motivo.strip() else {})}


def permissions(folder, apk_dir, badging_text):
    """Los permisos que pide la app (uses-permission), del APK si se pudo leer, si no del manifiesto."""
    found = re.findall(r"uses-permission(?:-sdk-23)?: name='([^']+)'", badging_text or "")
    if not found:
        manifest = git(folder, "show", f"HEAD:{under(apk_dir)}app/src/main/AndroidManifest.xml")
        for tag in re.findall(r"<uses-permission(?:-sdk-23)?\b[^>]*>", manifest):
            m = re.search(r'android:name="([^"]+)"', tag)
            if m and 'tools:node="remove"' not in tag:
                found.append(m.group(1))
    return list(dict.fromkeys(found))[:60]


def abis(folder, apk_dir, badging_text):
    """Los procesadores para los que trae código nativo; vacío si no trae (funciona en cualquiera)."""
    m = re.search(r"native-code: (.+)", badging_text or "")
    text = m.group(1) if m else ""
    if not text:
        gradle = git(folder, "show", f"HEAD:{under(apk_dir)}app/build.gradle.kts")
        text = " ".join(re.findall(r"abiFilters[^\n]*", gradle))
    return [a for a in ABIS if re.search(rf"['\"]{re.escape(a)}['\"]", text)]


def first_commit(folder):
    """La fecha del primer commit; nada en una copia recortada (--depth), donde ese commit no está."""
    if git(folder, "rev-parse", "--is-shallow-repository").strip() == "true":
        return ""
    return git(folder, "log", "--reverse", "--format=%cs").split("\n", 1)[0].strip()


def page(folder, base, repo, apk_dir, apk_file, badging_text=""):
    """Los campos opcionales de la ficha para catalog.json; los vacíos no se escriben."""
    fields = {
        "screenshots": screenshots(folder, base, repo),
        "video": video(folder, base, repo),
        "summary": text(folder, "short_description.txt", 80),
        "description": text(folder, "full_description.txt", 4000),
        "minSdk": min_sdk(folder, apk_dir, badging_text),
        "updated": git(folder, "log", "-1", "--format=%cs", "--", f"{under(apk_dir)}{apk_file}").strip(),
        "license": license_of(folder),
    }
    data = ficha(folder)
    released = data.get("lanzamiento") if isinstance(data.get("lanzamiento"), str) else ""
    fields.update({
        "tags": words(data.get("etiquetas"), 5, 30),
        "offeredBy": (data.get("ofrecidaPor") or "").strip()[:60] if isinstance(data.get("ofrecidaPor"), str) else "",
        "released": released or first_commit(folder),
        "permissions": permissions(folder, apk_dir, badging_text),
        "abis": abis(folder, apk_dir, badging_text),
        "safety": safety(data),
        "rating": rating(data),
    })
    return {k: v for k, v in fields.items() if v}
