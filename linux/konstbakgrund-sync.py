#!/usr/bin/env python3
"""Synkar Konstbakgrunds aktuella konstverk till skrivbordsbakgrunden på Linux.

Exempel:
  ./konstbakgrund-sync.py --adb --once
  ./konstbakgrund-sync.py --source-dir ~/Syncthing/Konstbakgrund --interval 60
"""

from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

PACKAGE = "com.example.konstbakgrund"
REMOTE_DIR = f"/sdcard/Android/data/{PACKAGE}/files/Pictures/Konstbakgrund"
DEFAULT_STATE = Path(os.environ.get("XDG_DATA_HOME", Path.home() / ".local" / "share")) / "konstbakgrund"
DEFAULT_SOURCE = DEFAULT_STATE / "inbox"


def run(cmd: list[str], timeout: int = 20) -> subprocess.CompletedProcess[str]:
    return subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)


def atomic_write_bytes(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name(path.name + ".tmp")
    tmp.write_bytes(data)
    tmp.replace(path)


def fetch_via_adb(cache_dir: Path) -> bool:
    if not shutil.which("adb"):
        print("adb hittades inte i PATH.", file=sys.stderr)
        return False
    cache_dir.mkdir(parents=True, exist_ok=True)
    for name in ("current.jpg", "current.json"):
        try:
            proc = subprocess.run(
                ["adb", "exec-out", "cat", f"{REMOTE_DIR}/{name}"],
                capture_output=True,
                timeout=30,
            )
        except Exception as exc:  # noqa: BLE001
            print(f"Kunde inte läsa {name} via adb: {exc}", file=sys.stderr)
            return False
        if proc.returncode != 0 or not proc.stdout:
            err = proc.stderr.decode("utf-8", errors="replace").strip()
            print(
                f"Kunde inte hämta {name} via adb. Är telefonen ansluten och USB-felsökning på? {err}",
                file=sys.stderr,
            )
            return False
        atomic_write_bytes(cache_dir / name, proc.stdout)
    return True


def load_source(args: argparse.Namespace) -> Path | None:
    if args.adb:
        inbox = DEFAULT_STATE / "inbox"
        return inbox if fetch_via_adb(inbox) else None
    return Path(args.source_dir).expanduser()


def gsettings_has_schema(schema: str) -> bool:
    if not shutil.which("gsettings"):
        return False
    try:
        proc = run(["gsettings", "list-schemas"])
    except Exception:  # noqa: BLE001
        return False
    return proc.returncode == 0 and schema in proc.stdout.splitlines()


def set_gnome_like(uri: str) -> bool:
    succeeded = False
    for schema in ("org.gnome.desktop.background", "org.cinnamon.desktop.background"):
        if not gsettings_has_schema(schema):
            continue
        for key in ("picture-uri", "picture-uri-dark"):
            proc = run(["gsettings", "set", schema, key, uri])
            if proc.returncode == 0:
                succeeded = True
        run(["gsettings", "set", schema, "picture-options", "zoom"])
    if gsettings_has_schema("org.mate.background"):
        if run(["gsettings", "set", "org.mate.background", "picture-filename", uri.replace("file://", "")]).returncode == 0:
            succeeded = True
    if gsettings_has_schema("org.gnome.desktop.screensaver"):
        run(["gsettings", "set", "org.gnome.desktop.screensaver", "picture-uri", uri])
    return succeeded


def set_kde(uri: str) -> bool:
    tool = shutil.which("qdbus6") or shutil.which("qdbus")
    if not tool:
        return False
    script = (
        'var desktops = desktops();'
        'for (var i = 0; i < desktops.length; i++) {'
        'var d = desktops[i];'
        'd.wallpaperPlugin = "org.kde.image";'
        'd.currentConfigGroup = Array("Wallpaper", "org.kde.image", "General");'
        f'd.writeConfig("Image", "{uri}");'
        '}'
    )
    proc = run([tool, "org.kde.plasmashell", "/PlasmaShell", "org.kde.PlasmaShell.evaluateScript", script])
    return proc.returncode == 0


def set_xfce(image: Path) -> bool:
    if not shutil.which("xfconf-query"):
        return False
    listing = run(["xfconf-query", "-c", "xfce4-desktop", "-l"])
    if listing.returncode != 0:
        return False
    changed = False
    for prop in listing.stdout.splitlines():
        prop = prop.strip()
        if prop.endswith("/last-image"):
            proc = run(["xfconf-query", "-c", "xfce4-desktop", "-p", prop, "-s", str(image)])
            if proc.returncode == 0:
                changed = True
    if shutil.which("xfdesktop"):
        run(["xfdesktop", "--reload"])
    return changed


def set_sway(image: Path) -> bool:
    if not shutil.which("swaymsg") or not os.environ.get("SWAYSOCK"):
        return False
    return run(["swaymsg", "output", "*", "bg", str(image), "fill"]).returncode == 0


def set_fallback(image: Path) -> bool:
    if shutil.which("feh"):
        return run(["feh", "--bg-fill", str(image)]).returncode == 0
    if shutil.which("nitrogen"):
        return run(["nitrogen", "--set-zoom-fill", "--save", str(image)]).returncode == 0
    return False


def apply_wallpaper(image: Path) -> list[str]:
    uri = image.resolve().as_uri()
    desktop = os.environ.get("XDG_CURRENT_DESKTOP", "").upper()
    applied: list[str] = []

    def try_setter(name: str, function) -> None:  # type: ignore[no-untyped-def]
        try:
            if function():
                applied.append(name)
        except Exception as exc:  # noqa: BLE001
            print(f"{name} misslyckades: {exc}", file=sys.stderr)

    if "KDE" in desktop:
        try_setter("KDE Plasma", lambda: set_kde(uri))
    if "XFCE" in desktop:
        try_setter("XFCE", lambda: set_xfce(image))
    if "SWAY" in desktop:
        try_setter("Sway", lambda: set_sway(image))
    if any(name in desktop for name in ("GNOME", "CINNAMON", "MATE", "UNITY", "BUDGIE")):
        try_setter("GNOME/Cinnamon/MATE", lambda: set_gnome_like(uri))

    if not applied:
        try_setter("GNOME/Cinnamon/MATE", lambda: set_gnome_like(uri))
    if not applied:
        try_setter("KDE Plasma", lambda: set_kde(uri))
    if not applied:
        try_setter("XFCE", lambda: set_xfce(image))
    if not applied:
        try_setter("Sway", lambda: set_sway(image))
    if not applied:
        try_setter("feh/nitrogen", lambda: set_fallback(image))
    return applied


def sync_once(source: Path, state_dir: Path, force: bool = False) -> bool:
    json_path = source / "current.json"
    image_path = source / "current.jpg"
    if not json_path.exists() or not image_path.exists():
        print(
            f"Hittade ingen export i {source}. Aktivera Linux-synk i appen och tryck "
            "”Exportera aktuellt verk nu” eller kör med --adb.",
            file=sys.stderr,
        )
        return False
    try:
        metadata = json.loads(json_path.read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001
        print(f"Kunde inte läsa {json_path}: {exc}", file=sys.stderr)
        return False

    stat = image_path.stat()
    signature = f"{metadata.get('exportedAt', '')}:{stat.st_size}:{int(stat.st_mtime)}"
    state_dir.mkdir(parents=True, exist_ok=True)
    signature_file = state_dir / "last_sync"
    if not force and signature_file.exists() and signature_file.read_text(encoding="utf-8").strip() == signature:
        return True

    state_dir.mkdir(parents=True, exist_ok=True)
    target = state_dir / "wallpaper.jpg"
    tmp = state_dir / "wallpaper.jpg.tmp"
    shutil.copyfile(image_path, tmp)
    tmp.replace(target)
    atomic_write_bytes(state_dir / "current.json", json_path.read_bytes())

    applied = apply_wallpaper(target)
    title = metadata.get("title") or "Konstverk"
    artist = metadata.get("artist") or ""
    if applied:
        print(f"Bakgrund uppdaterad via {', '.join(applied)}: {title}" + (f" – {artist}" if artist else ""))
        signature_file.write_text(signature, encoding="utf-8")
        return True
    print(
        "Bilden sparades men ingen skrivbordsmiljö kunde uppdateras automatiskt. "
        f"Sätt {target} som bakgrund manuellt (stöds: GNOME, Cinnamon, MATE, KDE, XFCE, Sway, feh, nitrogen).",
        file=sys.stderr,
    )
    return False


def main() -> int:
    parser = argparse.ArgumentParser(description="Synka Konstbakgrund till Linux-skrivbordet")
    parser.add_argument(
        "--source-dir",
        default=str(DEFAULT_SOURCE),
        help="Mapp med current.jpg/current.json (t.ex. en Syncthing-mapp). Standard: ~/.local/share/konstbakgrund/inbox",
    )
    parser.add_argument("--adb", action="store_true", help="Hämta current.jpg/current.json från ansluten Android-enhet via adb")
    parser.add_argument("--state-dir", default=str(DEFAULT_STATE), help="Lokal mapp för aktiv bakgrund och metadata")
    parser.add_argument("--once", action="store_true", help="Kör en gång och avsluta")
    parser.add_argument("--force", action="store_true", help="Sätt bakgrunden även om exporten inte ändrats")
    parser.add_argument("--interval", type=int, default=30, help="Sekunder mellan kontroller (standard 30)")
    args = parser.parse_args()

    state_dir = Path(args.state_dir).expanduser()
    if args.once:
        source = load_source(args)
        if source is None:
            return 1
        return 0 if sync_once(source, state_dir, args.force) else 1

    while True:
        source = load_source(args)
        if source is not None:
            try:
                sync_once(source, state_dir, args.force)
            except Exception as exc:  # noqa: BLE001
                print(f"Fel vid synk: {exc}", file=sys.stderr)
        time.sleep(max(1, args.interval))


if __name__ == "__main__":
    raise SystemExit(main())
