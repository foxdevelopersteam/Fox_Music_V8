#!/usr/bin/env python3
"""Copy the .m4a library into app assets, sanitize names, write tracks.json."""
import argparse, json, re, shutil, sys
from pathlib import Path

try:
    from mutagen.mp4 import MP4
except ImportError:  # metadata falls back to filenames
    MP4 = None


def natural_key(s):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r"(\d+)", s)]


def title_from_stem(stem):
    s = re.sub(r"^\s*(track[\s_-]*)?\d{1,3}\s*[-_.)]\s*", "", stem, flags=re.I)
    s = re.sub(r"[_]+", " ", s)
    s = re.sub(r"\s+", " ", s).strip(" -")
    return s or stem


def read_tags(path):
    if MP4 is None:
        return {}
    try:
        f = MP4(str(path))
        tags = f.tags or {}

        def get(key):
            v = tags.get(key)
            return str(v[0]).strip() if v else ""

        return {
            "title": get("\xa9nam"),
            "artist": get("\xa9ART") or get("aART"),
            "album": get("\xa9alb"),
            "durationMs": int(f.info.length * 1000),
        }
    except Exception as e:  # unreadable tags -> filename fallback
        print(f"  tag read failed for {path.name}: {e}")
        return {}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--source", required=True, help="folder holding the .m4a files")
    ap.add_argument("--dest", default="app/src/main/assets")
    ap.add_argument("--expect", type=int, default=91)
    a = ap.parse_args()

    src = Path(a.source)
    files = sorted((p for p in src.rglob("*") if p.is_file() and p.suffix.lower() == ".m4a"),
                   key=lambda p: natural_key(p.name))
    if not files:
        print(f"::error::No .m4a files found in {src}")
        sys.exit(1)
    if len(files) != a.expect:
        print(f"::warning::Expected {a.expect} tracks but found {len(files)}")

    dest = Path(a.dest)
    music = dest / "music"
    if music.exists():
        shutil.rmtree(music)
    music.mkdir(parents=True)

    tracks = []
    for i, p in enumerate(files, 1):
        tid = f"track_{i:03d}"
        shutil.copy2(p, music / f"{tid}.m4a")
        tags = read_tags(p)
        title = tags.get("title") or ""
        artist = tags.get("artist") or ""
        if not title:
            title = title_from_stem(p.stem)
            if not artist and " - " in title:
                artist, title = [x.strip() for x in title.split(" - ", 1)]
        tracks.append({
            "id": tid,
            "file": f"{tid}.m4a",
            "title": title,
            "artist": artist or "Fox Music",
            "album": tags.get("album") or "Fox Music Library",
            "durationMs": tags.get("durationMs", 0),
            "order": i,
            "originalName": p.name,
        })

    (dest / "tracks.json").write_text(
        json.dumps({"tracks": tracks}, ensure_ascii=False, indent=2), encoding="utf-8")
    total = sum(f.stat().st_size for f in files) / 1e6
    print(f"Bundled {len(tracks)} tracks ({total:.0f} MB) -> {music}")


if __name__ == "__main__":
    main()
