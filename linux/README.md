# Linux-synk

Konstbakgrund kan exportera aktuellt konstverk till en mapp på telefonen så att samma bild kan användas som skrivbordsbakgrund på Linux.

## På telefonen

1. Öppna **Inställningar → Linux-synk** och slå på **Dela dagens verk med Linux**.
2. Aktuellt verk exporteras automatiskt varje gång bakgrunden byts. Du kan också trycka på **Exportera aktuellt verk nu**.
3. Appen skriver två filer:

   - `current.jpg` – originalbilden nedskalad till högst ca 3200 px (eller förhandsvisningen om originalet inte kan hämtas)
   - `current.json` – titel, konstnär, datum, källa, licens och länkar

   Fysisk sökväg på telefonen:
   `/sdcard/Android/data/com.example.konstbakgrund/files/Pictures/Konstbakgrund/`

## På datorn

Kräver Python 3.10+ och en skrivbordsmiljö som stöds (GNOME, Cinnamon, MATE, KDE Plasma, XFCE, Sway) eller `feh`/`nitrogen`.

### Alternativ 1: via ADB

Anslut telefonen med USB-felsökning och kör:

```bash
linux/konstbakgrund-sync.py --adb --once
```

För löpande synk var 30:e sekund:

```bash
linux/konstbakgrund-sync.py --adb --interval 30
```

### Alternativ 2: via synkad mapp

Om du t.ex. använder Syncthing eller Nextcloud för att spegla telefonens mapp till datorn:

```bash
linux/konstbakgrund-sync.py --source-dir ~/Syncthing/Konstbakgrund
```

### Autostart med systemd (användarinstans)

Skapa `~/.config/systemd/user/konstbakgrund-sync.service` (justera sökvägen till skriptets plats):

```ini
[Unit]
Description=Konstbakgrund Linux-synk
After=graphical-session.target

[Service]
ExecStart=%h/StudioProjects/Konstbakgrund-opencode/linux/konstbakgrund-sync.py --adb --interval 30
Restart=on-failure

[Install]
WantedBy=default.target
```

Aktivera med:

```bash
systemctl --user daemon-reload
systemctl --user enable --now konstbakgrund-sync.service
```

Skriptet sparar senaste bilden i `~/.local/share/konstbakgrund/wallpaper.jpg` och uppdaterar bakgrunden när exporten ändrats.
