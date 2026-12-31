#!/usr/bin/env python3
"""Fetch matching, licensed lyric records for Ayza's native offline player."""
import json
import time
import urllib.error
import urllib.parse
import urllib.request

CATALOG_PATH = "app/src/main/assets/catalog.json"
OUTPUT_PATH = "app/src/main/assets/lyrics-data.json"
API = "https://lrclib.net/api/search"


def fetch(title, artist):
    query = urllib.parse.urlencode({"track_name": title, "artist_name": artist})
    request = urllib.request.Request(
        API + "?" + query,
        headers={"User-Agent": "Ayza-Native-Lyrics/3.0", "Accept": "application/json"},
    )
    for attempt in range(3):
        try:
            with urllib.request.urlopen(request, timeout=15) as response:
                rows = json.loads(response.read().decode("utf-8"))
            if not isinstance(rows, list):
                return None
            wanted_title = title.casefold().strip()
            wanted_artist = artist.split(" feat.")[0].casefold().strip()
            matches = []
            for row in rows:
                if not isinstance(row, dict):
                    continue
                lyrics = row.get("syncedLyrics") or row.get("plainLyrics")
                if not lyrics:
                    continue
                found_title = str(row.get("trackName") or "").casefold().strip()
                found_artist = str(row.get("artistName") or "").casefold().strip()
                if found_title == wanted_title and (wanted_artist in found_artist or found_artist in wanted_artist):
                    matches.append(row)
            if not matches:
                return None
            matches.sort(key=lambda row: bool(row.get("syncedLyrics")), reverse=True)
            row = matches[0]
            return {
                "title": row.get("trackName", title),
                "artist": row.get("artistName", artist),
                "syncedLyrics": row.get("syncedLyrics") or "",
                "plainLyrics": row.get("plainLyrics") or "",
            }
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return None
            if error.code != 429 and not 500 <= error.code < 600:
                return None
            time.sleep(2 ** attempt)
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
            if attempt == 2:
                return None
            time.sleep(2 ** attempt)
    return None


def main():
    with open(CATALOG_PATH, "r", encoding="utf-8") as source:
        catalog = json.load(source)
    output = {}
    for track in catalog:
        result = fetch(track["title"].replace(" (Beda)", ""), track["artist"])
        if result:
            output[str(track["index"])] = result
            print("[LYRICS]", track["index"], track["title"])
        else:
            print("[NO LYRICS]", track["index"], track["title"])
        time.sleep(0.2)
    with open(OUTPUT_PATH, "w", encoding="utf-8") as target:
        json.dump(output, target, ensure_ascii=False, separators=(",", ":"))
    print("Native offline lyric records:", len(output), "/", len(catalog))


if __name__ == "__main__":
    main()
