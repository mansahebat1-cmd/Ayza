#!/usr/bin/env python3
import json
import pathlib
import time
import urllib.parse
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[1]
CATALOG = ROOT / "app/src/main/assets/catalog.json"
OUT = ROOT / "app/src/main/assets/artwork"
OUT.mkdir(parents=True, exist_ok=True)

def request(url):
    req = urllib.request.Request(url, headers={"User-Agent": "AyzaAndroid/3.0 (artwork metadata)"})
    with urllib.request.urlopen(req, timeout=18) as response:
        return response.read()

tracks = json.loads(CATALOG.read_text(encoding="utf-8"))
for track in tracks:
    target = OUT / f"{track['index']}.jpg"
    if target.exists() and target.stat().st_size > 1000:
        continue
    query = urllib.parse.quote(f"{track['artist']} {track['title']}")
    url = f"https://itunes.apple.com/search?term={query}&entity=song&limit=5&country=ID"
    try:
        payload = json.loads(request(url).decode("utf-8"))
        results = payload.get("results", [])
        artist = track["artist"].split(" feat.")[0].casefold()
        title = track["title"].replace(" (Beda)", "").casefold()
        ranked = sorted(results, key=lambda row: (
            0 if title in str(row.get("trackName", "")).casefold() else 1,
            0 if artist in str(row.get("artistName", "")).casefold() else 1
        ))
        artwork = next((row.get("artworkUrl100") for row in ranked if row.get("artworkUrl100")), None)
        if artwork:
            image = request(artwork.replace("100x100bb", "600x600bb"))
            if image[:3] == b"\xff\xd8\xff":
                target.write_bytes(image)
                print(f"artwork {track['index']}: ok")
            else:
                print(f"artwork {track['index']}: invalid image")
        else:
            print(f"artwork {track['index']}: not found")
    except Exception as error:
        print(f"artwork {track['index']}: skipped ({type(error).__name__})")
    time.sleep(0.12)
