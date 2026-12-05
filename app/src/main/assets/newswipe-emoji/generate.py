#!/usr/bin/env python3
"""Build a flat catalog from pinned Unicode Emoji and CLDR data (Unicode-3.0)."""
import hashlib
import pathlib
import re
import urllib.request
import xml.etree.ElementTree as ET

OUT = pathlib.Path(__file__).resolve().parent
EMOJI = "https://www.unicode.org/Public/emoji/16.0/emoji-test.txt"
CLDR = "https://raw.githubusercontent.com/unicode-org/cldr/release-46/"
sources = []

def fetch(url):
    with urllib.request.urlopen(url, timeout=45) as r:
        data = r.read()
    sources.append(f"{hashlib.sha256(data).hexdigest()}  {url}")
    return data

def clean(s):
    return " ".join(s.split()).replace("|", " ")

def annotations(lang):
    out = {}
    for kind in ("annotations", "annotationsDerived"):
        root = ET.fromstring(fetch(CLDR + f"common/{kind}/{lang}.xml"))
        for elem in root.iter("annotation"):
            glyph = elem.get("cp", "").replace("\ufe0f", "")
            text = clean(elem.text or "")
            if glyph and text and text != "↑↑↑":
                out.setdefault(glyph, []).append(text)
    return out

en, ko = annotations("en"), annotations("ko")
groups = {"Smileys & Emotion": "smileys", "People & Body": "people",
          "Animals & Nature": "nature", "Food & Drink": "food",
          "Travel & Places": "travel", "Activities": "activities",
          "Objects": "objects", "Symbols": "symbols", "Flags": "flags"}
skin = {0x1f3fb, 0x1f3fc, 0x1f3fd, 0x1f3fe, 0x1f3ff}
group = None
rows = []
seen = set()
for line in fetch(EMOJI).decode("utf-8").splitlines():
    if line.startswith("# group: "):
        group = groups.get(line[9:].strip())
    if not group or "; fully-qualified" not in line:
        continue
    left, right = line.split(";", 1)
    glyph = "".join(chr(int(c, 16)) for c in left.split())
    if glyph in seen:
        raise ValueError("duplicate sequence")
    seen.add(glyph)
    name = re.split(r" E\d+(?:\.\d+)? ", right.split("#", 1)[1], maxsplit=1)[-1].strip()
    key = glyph.replace("\ufe0f", "")
    base = "".join(c for c in key if ord(c) not in skin)
    def words(mapping):
        return " | ".join(dict.fromkeys(mapping.get(key, []) + mapping.get(base, [])))
    # A missing Korean annotation falls back to the official English name, not invented metadata.
    rows.append("\t".join((group, glyph, clean(name) + " | " + words(en), words(ko) or clean(name))))
assert len(rows) > 3500
catalog = ("# emoji=16.0; cldr=46; schema=1\n" + "\n".join(rows) + "\n").encode("utf-8")
(OUT / "catalog.tsv").write_bytes(catalog)
license_data = fetch(CLDR + "LICENSE")
(OUT / "UNICODE-LICENSE.txt").write_bytes(license_data)
(OUT / "SOURCES.txt").write_text("Unicode Emoji 16.0 test data: Copyright 2024 Unicode, Inc.; Unicode-3.0.\n"
    "CLDR release-46 tag: 5cb9bb78b8beba93aaffbd8b84073ea3b21faf46; Unicode-3.0.\n"
    "One absent Korean annotation (Sark flag) uses the official English name.\n"
    + "\n".join(sources) + "\n" +
    f"{hashlib.sha256(catalog).hexdigest()}  catalog.tsv ({len(rows)} sequences, {len(catalog)} bytes)\n",
    encoding="utf-8", newline="\n")
print(len(rows), len(catalog), hashlib.sha256(catalog).hexdigest())
