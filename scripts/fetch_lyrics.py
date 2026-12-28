#!/usr/bin/env python3
"""Fetch permitted Ayza lyrics at build time and bundle them as a local JS asset."""
import json
import os
import re
import sys
import time
import unicodedata
import urllib.parse
import urllib.request
import urllib.error

HTML_PATH = "app/src/main/assets/index.html"
OUTPUT_PATH = "app/src/main/assets/lyrics-data.js"
API = "https://lrclib.net/api/search"


def norm(value):
    value = unicodedata.normalize("NFKD", str(value or "")).encode("ascii", "ignore").decode().lower()
    return "".join(ch for ch in value if ch.isalnum())


def request_lyrics(title, artist):
    query = urllib.parse.urlencode({"track_name": title, "artist_name": artist})
    req = urllib.request.Request(
        API + "?" + query,
        headers={"User-Agent": "Ayza-Offline-Lyrics/1.0 (Android APK build)", "Accept": "application/json"},
    )
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=20) as response:
                rows = json.loads(response.read().decode("utf-8"))
            if not isinstance(rows, list):
                return None
            wanted_title, wanted_artist = norm(title), norm(artist)
            matches = []
            for row in rows:
                if not isinstance(row, dict) or not (row.get("syncedLyrics") or row.get("plainLyrics")):
                    continue
                found_title = norm(row.get("trackName"))
                found_artist = norm(row.get("artistName"))
                if found_title != wanted_title:
                    continue
                if wanted_artist not in found_artist and found_artist not in wanted_artist:
                    continue
                matches.append(row)
            if not matches:
                return None
            # Prefer time-synced lyrics when both are available.
            matches.sort(key=lambda row: bool(row.get("syncedLyrics")), reverse=True)
            row = matches[0]
            return {
                "trackName": row.get("trackName", title),
                "artistName": row.get("artistName", artist),
                "syncedLyrics": row.get("syncedLyrics") or "",
                "plainLyrics": row.get("plainLyrics") or "",
            }
        except urllib.error.HTTPError as exc:
            if exc.code == 404:
                return None
            if exc.code == 429 or 500 <= exc.code < 600:
                time.sleep(2 ** attempt)
                continue
            print(f"  API error {exc.code}: {title}", file=sys.stderr)
            return None
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as exc:
            if attempt == 3:
                print(f"  Request failed: {title}: {exc}", file=sys.stderr)
                return None
            time.sleep(2 ** attempt)
    return None


def main():
    with open(HTML_PATH, "r", encoding="utf-8") as file:
        html = file.read()
    match = re.search(r"const lagu=(\[\[.*?\]\])\.map", html, re.S)
    if not match:
        raise SystemExit("Tidak dapat membaca katalog lagu Ayza; proses dihentikan.")
    catalog = json.loads(match.group(1))
    bundled = {}
    for index, item in enumerate(catalog):
        title, artist = item[0].replace(" (Beda)", ""), item[1].split(" feat.")[0]
        lyric = request_lyrics(title, artist)
        if lyric:
            bundled[str(index)] = lyric
            kind = "LRC" if lyric["syncedLyrics"] else "teks"
            print(f"[OK] {index}: {title} ({kind})")
        else:
            print(f"[MISS] {index}: {title}")
        time.sleep(0.35)
    os.makedirs(os.path.dirname(OUTPUT_PATH), exist_ok=True)
    with open(OUTPUT_PATH, "w", encoding="utf-8") as file:
        file.write("window.AYZA_LYRICS=")
        json.dump(bundled, file, ensure_ascii=False, separators=(",", ":"))
        file.write(";\n")
    synced = sum(bool(row["syncedLyrics"]) for row in bundled.values())
    plain = len(bundled) - synced
    print(f"Offline lyrics bundled: {len(bundled)}/{len(catalog)} (synced: {synced}, plain: {plain})")


if __name__ == "__main__":
    main()
