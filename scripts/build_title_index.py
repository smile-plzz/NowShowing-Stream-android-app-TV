#!/usr/bin/env python3
"""Builds app/src/main/assets/catalog/titles.json, the offline index behind Discover.

Data comes from Wikidata (CC0). The index holds only what filtering needs: IMDb id, title, type, year,
genres, original languages, countries and a popularity number (how many Wikipedia language editions cover
the title). Posters, plots and ratings still come from OMDb at runtime.

Usage: python scripts/build_title_index.py [output.json]
"""
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import defaultdict
from datetime import date

ENDPOINT = "https://query.wikidata.org/sparql"
AGENT = "catalog-index-builder/1.0"
BATCH = 150
MAX_YEAR = date.today().year

FILM = "wd:Q11424 wd:Q202866 wd:Q24862 wd:Q93204 wd:Q29168811"
SERIES = "wd:Q5398426 wd:Q1259759 wd:Q581714 wd:Q63952888 wd:Q117467246"

# Order is the display order in the app. A title gets every genre whose pattern matches a Wikidata genre label.
GENRES = [
    ("Action", r"action|martial arts|superhero|swashbuckler"),
    ("Adventure", r"adventure|swashbuckler|quest"),
    ("Animation", r"animat|anime|cartoon"),
    ("Comedy", r"comedy|sitcom|satir|parody"),
    ("Crime", r"crime|gangster|heist|mafia|police|detective|noir"),
    ("Documentary", r"documentar|docudrama"),
    ("Drama", r"drama|melodrama|tragedy"),
    ("Family", r"family|children"),
    ("Fantasy", r"fantas|fairy tale|supernatural"),
    ("History", r"histor|period|epic|biograph|costume"),
    ("Horror", r"horror|slasher|zombie|vampire"),
    ("Music", r"music"),
    ("Mystery", r"myster|detective|whodunit"),
    ("Romance", r"roman(ce|tic)|love story"),
    ("Science fiction", r"science fiction|sci-fi|cyberpunk|dystop|space opera|post-apocalyp"),
    ("Sport", r"sport|boxing"),
    ("Thriller", r"thriller|suspense|spy"),
    ("War", r"\bwar\b"),
    ("Western", r"western"),
]
# Animated films and series are marked by what they are, and often not by genre.
ANIMATED = {"Q202866", "Q29168811", "Q581714", "Q63952888", "Q117467246"}

LANGUAGE_NAMES = {
    "American English": "English", "British English": "English", "Australian English": "English",
    "Standard Chinese": "Mandarin", "Putonghua": "Mandarin", "Standard Mandarin": "Mandarin", "Mandarin Chinese": "Mandarin",
    "Yue Chinese": "Cantonese", "Brazilian Portuguese": "Portuguese", "Modern Greek": "Greek", "Bengali": "Bangla",
}
EXCLUDE = re.compile(r"porn|erotic|hentai", re.I)


def query(sparql):
    body = urllib.parse.urlencode({"query": sparql}).encode()
    request = urllib.request.Request(ENDPOINT, body, {"Accept": "application/sparql-results+json", "User-Agent": AGENT})
    for attempt in range(6):
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                rows = json.load(response)["results"]["bindings"]
                return [{k: v["value"] for k, v in row.items()} for row in rows]
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as error:
            wait = 5 * (attempt + 1)
            print(f"  retry in {wait}s: {error}", file=sys.stderr)
            time.sleep(wait)
    raise SystemExit("Wikidata did not answer; try again later.")


def candidates(classes, kind, all_time, recent):
    """Widely covered titles of any year, plus recent ones that have not had time to be covered widely."""
    found = {}
    date_property = "wdt:P577" if kind == "movie" else "wdt:P580"
    queries = [
        f"SELECT ?t ?c ?imdb ?links WHERE {{ VALUES ?c {{ {classes} }} ?t wdt:P31 ?c; wdt:P345 ?imdb; "
        f"wikibase:sitelinks ?links. FILTER(?links >= {all_time}) }}",
        f"SELECT ?t ?c ?imdb ?links WHERE {{ VALUES ?c {{ {classes} }} ?t wdt:P31 ?c; wdt:P345 ?imdb; "
        f"wikibase:sitelinks ?links; {date_property} ?d. "
        f"FILTER(?links >= {recent} && ?d >= \"{MAX_YEAR - 2}-01-01T00:00:00Z\"^^xsd:dateTime) }}",
    ]
    for sparql in queries:
        for row in query(sparql):
            if re.fullmatch(r"tt[0-9]{7,10}", row["imdb"]):
                entry = found.setdefault(row["t"].rsplit("/", 1)[1], [row["imdb"], int(row["links"]), kind, False])
                entry[3] = entry[3] or row["c"].rsplit("/", 1)[1] in ANIMATED
    return found


def details(ids):
    info = defaultdict(lambda: defaultdict(set))
    for start in range(0, len(ids), BATCH):
        values = " ".join(f"wd:{i}" for i in ids[start:start + BATCH])
        rows = query(
            f"SELECT ?t ?label ?shared ?date ?genre ?language ?country WHERE {{ VALUES ?t {{ {values} }} "
            "{ ?t rdfs:label ?label. FILTER(LANG(?label) = 'en') } "
            # Names spelled the same in every language are often stored once, under "mul".
            "UNION { ?t rdfs:label ?shared. FILTER(LANG(?shared) = 'mul') } "
            "UNION { ?t wdt:P577|wdt:P580 ?date } "
            "UNION { ?t wdt:P136/rdfs:label ?genre. FILTER(LANG(?genre) = 'en') } "
            "UNION { ?t wdt:P364/rdfs:label ?language. FILTER(LANG(?language) = 'en') } "
            "UNION { ?t wdt:P495/rdfs:label ?country. FILTER(LANG(?country) = 'en') } }"
        )
        for row in rows:
            entry = info[row["t"].rsplit("/", 1)[1]]
            for key, value in row.items():
                if key != "t":
                    entry[key].add(value)
        print(f"  details {min(start + BATCH, len(ids))}/{len(ids)}", file=sys.stderr)
        time.sleep(1)
    return info


def main():
    output = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/catalog/titles.json"
    found = candidates(FILM, "movie", all_time=32, recent=12)
    for key, value in candidates(SERIES, "series", all_time=18, recent=10).items():
        found.setdefault(key, value)
    print(f"{len(found)} candidates", file=sys.stderr)
    info = details(sorted(found))

    rows, seen = [], set()
    for item, (imdb, links, kind, animated) in found.items():
        entry = info.get(item)
        if not entry or imdb in seen or any(EXCLUDE.search(g) for g in entry["genre"]):
            continue
        years = [int(d[:4]) for d in entry["date"] if re.match(r"[12][0-9]{3}-", d)]
        genres = [i for i, (_, pattern) in enumerate(GENRES)
                  if any(re.search(pattern, g, re.I) for g in entry["genre"]) or (animated and GENRES[i][0] == "Animation")]
        names = entry["label"] or entry["shared"]
        if not names or not years or not genres or min(years) > MAX_YEAR:
            continue
        seen.add(imdb)
        languages = sorted({LANGUAGE_NAMES.get(name, name) for name in
                            (re.sub(r" language$", "", label) for label in entry["language"])})
        countries = sorted(entry["country"])
        rows.append([imdb, min(names), 1 if kind == "series" else 0, min(years), genres,
                     languages, countries, links])
    rows.sort(key=lambda r: (-r[7], r[0]))

    lines = ",\n".join(json.dumps(r, ensure_ascii=False, separators=(",", ":")) for r in rows)
    genres = json.dumps([name for name, _ in GENRES], separators=(",", ":"))
    with open(output, "w", encoding="utf-8", newline="\n") as file:
        file.write(f'{{"version":1,"built":"{date.today()}","source":"Wikidata (CC0)","genres":{genres},"titles":[\n{lines}\n]}}\n')
    print(f"Wrote {len(rows)} titles to {output}", file=sys.stderr)


if __name__ == "__main__":
    main()
