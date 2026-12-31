#!/usr/bin/env python3
"""Parches de actualización: lo que cambia entre la versión anterior de una app y la del catálogo.

Uso (después de tools/update_catalog.py, antes de subir catalog.json):
    python3 tools/parches.py                 # las apps cuya versión cambió respecto al catalog.json ya subido (HEAD)
    python3 tools/parches.py sms:1.0.2 …     # además, un parche desde esa versión de esa app

Baja los dos APK, hace el parche con el motor (android/motor), lo aplica y solo lo anuncia si sale el APK idéntico, byte por
byte. Queda en patches/ y en el campo `patches` de catalog.json. Si algo falla, la app sigue sin parche: Tienda baja el APK
entero, como siempre. Necesita `cargo` y `gh` (con GH_TOKEN) para encontrar el APK viejo en el historial de su repo.
"""
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request

sys.dont_write_bytecode = True
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG = os.path.join(ROOT, "catalog.json")
PATCHES = os.path.join(ROOT, "patches")
RAW = "https://raw.githubusercontent.com/"
MEDIA = "https://media.githubusercontent.com/media/"
OWN = f"{RAW}SiriusMagic/tienda-de-app/main/patches/"
WORTH = 0.6          # si el parche no ahorra al menos esto, no compensa
MAX_APK = 200 << 20  # por encima, comparar pide demasiada memoria
KEEP = 4             # los que lee Tienda (CatalogParser.MAX_PATCHES)


def engine():
    motor = os.path.join(ROOT, "android", "motor")
    subprocess.run(["cargo", "build", "--release", "--locked", "--features", "crear"], cwd=motor, check=True)
    return os.path.join(os.environ.get("CARGO_TARGET_DIR", os.path.join(motor, "target")), "release", "parche")


def sha256(path):
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def download(url, path):
    """Guarda la URL si de verdad es un APK (un ZIP), no un puntero de Git LFS ni un 404."""
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "tienda-catalogo"}), timeout=300) as r:
            data = r.read(MAX_APK + 1)
    except urllib.error.HTTPError:
        return False
    if len(data) > MAX_APK or data[:2] != b"PK":
        return False
    with open(path, "wb") as f:
        f.write(data)
    return True


def split(url):
    """(repo, ruta) de la dirección de un APK en `main`."""
    owner, repo, _main, path = re.sub(f"^({re.escape(MEDIA)}|{re.escape(RAW)})", "", url).split("/", 3)
    return f"{owner}/{repo}", path


def old_apk(url, path):
    """El APK de una versión anterior: sigue en main, o en el último commit de su repo que lo tenía."""
    repo, name = split(url)
    listed = subprocess.run(["gh", "api", "-X", "GET", f"repos/{repo}/commits", "-f", f"path={name}", "-f", "sha=main", "-f", "per_page=5", "--jq", ".[].sha"],
                            capture_output=True, text=True, check=True).stdout.split()
    return any(download(f"{base}{repo}/{ref}/{name}", path) for ref in ["main"] + listed for base in (MEDIA, RAW))


def patch(tool, app, old_version, old_url):
    """Hace, comprueba y guarda un parche; devuelve su entrada del catálogo, o None."""
    with tempfile.TemporaryDirectory() as tmp:
        old, new, made, again = (os.path.join(tmp, n) for n in ("viejo.apk", "nuevo.apk", "p", "rehecho.apk"))
        if not download(app["apk"], new) or not old_apk(old_url, old):
            print(f"{app['name']}: no se pudo bajar {old_version} o {app['versionName']}")
            return None
        subprocess.run([tool, "crea", old, new, made], check=True)
        subprocess.run([tool, "aplica", old, made, again], check=True)
        whole, size = os.path.getsize(new), os.path.getsize(made)
        if sha256(again) != sha256(new):
            print(f"{app['name']}: el APK rehecho no es idéntico; sin parche")
            return None
        if size > whole * WORTH:
            print(f"{app['name']}: el parche ({size}) no compensa ({whole})")
            return None
        name = f"{app['id']}-{old_version}-{app['versionName']}.parche"
        os.makedirs(PATCHES, exist_ok=True)
        with open(made, "rb") as a, open(os.path.join(PATCHES, name), "wb") as b:
            b.write(a.read())
        print(f"{app['name']} {old_version} → {app['versionName']}: {whole} → {size} bytes (-{100 - 100 * size // whole} %)")
        return {"from": sha256(old), "url": OWN + name, "size": size, "sha256": sha256(new)}


def main():
    with open(CATALOG, encoding="utf-8") as f:
        catalog = json.load(f)
    apps = {a["id"]: a for a in catalog["apps"]}
    head = subprocess.run(["git", "show", "HEAD:catalog.json"], cwd=ROOT, capture_output=True, text=True, check=True).stdout
    jobs = []
    for old in json.loads(head)["apps"]:
        new = apps.get(old["id"])
        if new and new["versionCode"] > old["versionCode"]:
            jobs.append((new, old["versionName"], old["apk"]))
    for asked in sys.argv[1:]:
        app_id, version = asked.split(":")
        app = apps[app_id]
        jobs.append((app, version, app["apk"].replace(app["versionName"], version)))
    if not jobs:
        print("Ninguna versión nueva: sin parches que hacer.")
    tool = engine() if jobs else None
    for app, version, url in jobs:
        try:
            made = patch(tool, app, version, url)
        except Exception as e:  # un parche que falla no para a los demás
            print(f"{app['name']}: sin parche ({e})")
            continue
        if made:
            app["patches"] = ([made] + [p for p in app.get("patches", []) if p["from"] != made["from"]])[:KEEP]
    used = {p["url"].rsplit("/", 1)[1] for a in catalog["apps"] for p in a.get("patches", [])}
    for name in os.listdir(PATCHES) if os.path.isdir(PATCHES) else []:
        if name not in used:
            os.remove(os.path.join(PATCHES, name))
    with open(CATALOG, "w", encoding="utf-8") as f:
        f.write(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
