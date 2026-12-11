"""La ficha de cada app en Store (como la de Google Play), leída de la carpeta local de la app. La usa update_catalog.py.

Capturas, resumen y descripción salen de la carpeta fastlane de la app (fastlane/metadata/android/…), la misma que lee
F-Droid: un solo juego de imágenes sirve para los dos. Solo cuentan los archivos confirmados en git (los que GitHub
sirve desde `main`). También el Android mínimo, la fecha del APK y la licencia. Lo que no encuentra no se escribe, y
Store simplemente no muestra esa parte.
"""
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


def min_sdk(folder, apk_dir, badging_text):
    m = re.search(r"sdkVersion:'(\d+)'", badging_text or "")
    if not m:
        m = re.search(r"minSdk\s*=\s*(\d+)", git(folder, "show", f"HEAD:{apk_dir}/app/build.gradle.kts"))
    return int(m.group(1)) if m else 0


def license_of(folder):
    for name in ("LICENSE", "LICENSE.md", "LICENSE.txt", "COPYING"):
        head = read(folder, name, 400)
        if head:
            return next((spdx for words, spdx in LICENSES if words.lower() in head.lower()), "")
    return ""


def page(folder, base, repo, apk_dir, apk_file, badging_text=""):
    """Los campos opcionales de la ficha para catalog.json; los vacíos no se escriben."""
    fields = {
        "screenshots": screenshots(folder, base, repo),
        "summary": text(folder, "short_description.txt", 80),
        "description": text(folder, "full_description.txt", 4000),
        "minSdk": min_sdk(folder, apk_dir, badging_text),
        "updated": git(folder, "log", "-1", "--format=%cs", "--", f"{apk_dir}/{apk_file}").strip(),
        "license": license_of(folder),
    }
    return {k: v for k, v in fields.items() if v}
