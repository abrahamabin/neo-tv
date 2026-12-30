#!/usr/bin/env python3
"""Find new free IPTV playlist links and add them to extra-sources.json.

The script searches GitHub for public M3U playlists for the languages that use extra lists.
A playlist is added only when it has some channels from the main list and at least one new channel.
It runs every week in .github/workflows/find-sources.yml. To try it by hand:

    python3 tools/find_sources.py --dry-run
"""

import json
import os
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG_PATH = os.path.join(ROOT, "extra-sources.json")
TOKEN = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN") or ""
MAX_BYTES = 2_000_000
MAX_REPOS = 8
MAX_FILES_PER_REPO = 3
MAX_SOURCES_PER_LANGUAGE = 20
MIN_CHANNELS = 8
MIN_MATCHED = 5
MIN_MATCH_RATIO = 0.2

TARGETS = {
    "Malayalam": {
        "main": "https://iptv-org.github.io/iptv/languages/mal.m3u",
        "words": ["malayalam"],
        "codes": ["ml", "mal"],
    },
    "English Movies": {
        "main": "https://iptv-org.github.io/iptv/languages/eng.m3u",
        "words": ["english"],
        "codes": ["en", "eng"],
        "movies": True,
    },
    "Tamil": {
        "main": "https://iptv-org.github.io/iptv/languages/tam.m3u",
        "words": ["tamil"],
        "codes": ["ta", "tam"],
    },
    "Telugu": {
        "main": "https://iptv-org.github.io/iptv/languages/tel.m3u",
        "words": ["telugu"],
        "codes": ["te", "tel"],
    },
    "Hindi": {
        "main": "https://iptv-org.github.io/iptv/languages/hin.m3u",
        "words": ["hindi"],
        "codes": ["hi", "hin"],
    },
}
SKIP_REPOS = {"iptv-org/iptv", "abrahamabin/neo-tv"}

SYMBOL = re.compile(r"[\u2000-\u2BFF\uFE0F]")
SPACES = re.compile(r"\s+")
MOVIE_GROUP = re.compile(r"\b(?:movie|movies|cinema|film|films)\b", re.IGNORECASE)


def request(url, accept="application/json"):
    headers = {"User-Agent": "NeoTV-source-finder", "Accept": accept}
    # Send the token only to GitHub, never to other servers.
    host = urllib.parse.urlparse(url).hostname or ""
    if TOKEN and (host == "api.github.com" or host.endswith(".githubusercontent.com")):
        headers["Authorization"] = f"Bearer {TOKEN}"
    return urllib.request.Request(url, headers=headers)


def fetch(url, accept="application/json", timeout=30):
    with urllib.request.urlopen(request(url, accept), timeout=timeout) as response:
        data = response.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        raise ValueError("file is too large")
    return data.decode("utf-8", errors="ignore")


def api(url):
    time.sleep(0.2 if TOKEN else 1.0)
    return json.loads(fetch(url))


def plain_name(name):
    s = SYMBOL.sub(" ", unicodedata.normalize("NFKC", name))
    s = SPACES.sub(" ", s).strip()
    return s or name.strip()


def match_key(name):
    """Same channel key as channelMatchKey in Channel.kt, so names match the app."""
    s = plain_name(name).lower()
    s = re.sub(r"\[[^\]]*\]", " ", s)
    s = re.sub(r"\(\s*\d{3,4}\s*[pi]\b[^)]*\)", " ", s, flags=re.IGNORECASE)
    s = re.sub(r"\(\s*(?:hd|sd|fhd|uhd|4k)\s*\)", " ", s, flags=re.IGNORECASE)
    s = re.sub(
        r"\(\s*(?:united kingdom|canada|india|palakkad|mcv|uk|usa)\s*\)",
        " ",
        s,
        flags=re.IGNORECASE,
    )
    s = re.sub(
        r"\(\s*(?:hindi|tamil|telugu|malayalam|kannada|bengali|marathi|gujarati|punjabi"
        r"|assamese|bhojpuri|urdu|odia|nepali|maithili|english)\s*\)",
        " ",
        s,
        flags=re.IGNORECASE,
    )
    s = re.sub(r"[^a-z0-9]+", " ", s)
    s = SPACES.sub(" ", s.strip())
    return re.sub(r"\s+hd$", "", s, flags=re.IGNORECASE).strip()


def is_movie_group(group):
    return bool(MOVIE_GROUP.search(group or ""))


def parse_m3u(text):
    rows = []
    current = None
    for raw in text.splitlines():
        line = raw.strip().lstrip("\ufeff")
        if not line or line.startswith("#EXTM3U"):
            continue
        if line.startswith("#EXTINF"):
            comma = -1
            in_quotes = False
            for i, ch in enumerate(line):
                if ch == '"':
                    in_quotes = not in_quotes
                elif ch == "," and not in_quotes:
                    comma = i
                    break
            attrs_text = line[:comma] if comma >= 0 else line
            name = line[comma + 1:].strip() if comma >= 0 else ""
            attrs = dict(re.findall(r'([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"', attrs_text))
            current = {
                "name": name,
                "group": attrs.get("group-title", "").strip(),
                "language": attrs.get("tvg-language", "").strip(),
            }
            continue
        if line.startswith("#") or not current:
            continue
        if line.lower().startswith(("http://", "https://")):
            rows.append({**current, "url": line.split("|", 1)[0].strip()})
        current = None
    return rows


def path_has_target(path, target):
    lower = path.lower()
    if any(word in lower for word in target["words"]):
        return True
    tokens = set(re.split(r"[^a-z0-9]+", lower))
    return any(code in tokens for code in target["codes"])


def fetch_main_channels(language, target):
    text = fetch(target["main"], accept="*/*")
    rows = parse_m3u(text)
    if target.get("movies"):
        rows = [row for row in rows if is_movie_group(row["group"])]
    return rows, {match_key(row["name"]) for row in rows if match_key(row["name"])}


def find_playlist(repo, language, target, main_keys):
    """Returns a new source dict for [repo], or None when it has no good playlist for the target."""
    full_name = repo["full_name"]
    branch = repo.get("default_branch") or "main"
    repo_text = f"{full_name} {repo.get('description') or ''}".lower()
    repo_matches = any(word in repo_text for word in target["words"])
    try:
        tree = api(
            "https://api.github.com/repos/"
            f"{full_name}/git/trees/{urllib.parse.quote(branch, safe='')}?recursive=1"
        )
    except Exception as exc:
        print(f"  skip {full_name}: no file list ({exc})")
        return None
    blobs = [
        item
        for item in tree.get("tree", [])
        if item.get("type") == "blob"
        and item.get("path", "").lower().endswith((".m3u", ".m3u8"))
        and (item.get("size") or 0) <= MAX_BYTES
        and (repo_matches or path_has_target(item["path"], target))
    ]
    blobs.sort(key=lambda item: (not any(w in item["path"].lower() for w in target["words"]), item["path"]))
    for item in blobs[:MAX_FILES_PER_REPO]:
        path = item["path"]
        url = (
            f"https://raw.githubusercontent.com/{full_name}/"
            f"{urllib.parse.quote(branch, safe='')}/{urllib.parse.quote(path, safe='/')}"
        )
        try:
            rows = parse_m3u(fetch(url, accept="*/*"))
        except Exception as exc:
            print(f"  skip {full_name}/{path}: {exc}")
            continue
        if len(rows) < MIN_CHANNELS:
            continue
        language_filter = None
        if target.get("movies"):
            rows = [row for row in rows if is_movie_group(row["group"])]
        else:
            tagged = [row for row in rows if row["language"]]
            if tagged and len(tagged) * 3 >= len(rows):
                language_filter = language
                rows = [
                    row
                    for row in rows
                    if any(
                        part.strip().lower() == language_filter.lower()
                        for part in row["language"].split(";")
                    )
                ]
        if len(rows) < MIN_CHANNELS:
            continue
        keys = [match_key(row["name"]) for row in rows]
        keys = [key for key in keys if key]
        matched = sum(1 for key in keys if key in main_keys)
        new = sum(1 for key in keys if key not in main_keys)
        print(f"  {full_name}/{path}: {len(rows)} rows, {matched} known, {new} new")
        if matched >= MIN_MATCHED and new >= 1 and matched >= len(keys) * MIN_MATCH_RATIO:
            source = {"name": f"{full_name} ({os.path.basename(path)})", "url": url}
            if language_filter:
                source["language"] = language_filter
            if target.get("movies"):
                source["movieOnly"] = True
            return source
    return None


def search_repos(target):
    word = target["words"][0]
    repos = []
    seen = set()
    for terms in (f"{word} m3u", f"iptv {word}"):
        query = urllib.parse.quote_plus(f"{terms} in:name,description")
        url = f"https://api.github.com/search/repositories?q={query}&per_page={MAX_REPOS}"
        for repo in api(url).get("items", []):
            name = repo.get("full_name")
            if name and name not in seen:
                seen.add(name)
                repos.append(repo)
    return repos[:MAX_REPOS]


def main():
    dry_run = "--dry-run" in sys.argv
    only = None
    if "--language" in sys.argv:
        only = sys.argv[sys.argv.index("--language") + 1]
    with open(CATALOG_PATH, encoding="utf-8") as file:
        catalog = json.load(file)
    languages = catalog.setdefault("languages", {})
    existing_urls = {
        source["url"]
        for sources in languages.values()
        for source in sources
        if isinstance(source, dict) and source.get("url")
    }
    added = 0
    for language, target in TARGETS.items():
        if only and language != only:
            continue
        current = languages.setdefault(language, [])
        if len(current) >= MAX_SOURCES_PER_LANGUAGE:
            print(f"{language}: list is full")
            continue
        try:
            _, main_keys = fetch_main_channels(language, target)
            repos = search_repos(target)
        except urllib.error.HTTPError as exc:
            print(f"{language}: GitHub search failed (HTTP {exc.code}). Try again later.")
            continue
        except Exception as exc:
            print(f"{language}: could not load the main list ({exc})")
            continue
        print(f"{language}: {len(repos)} repos to check")
        for repo in repos:
            if repo.get("full_name") in SKIP_REPOS:
                continue
            try:
                source = find_playlist(repo, language, target, main_keys)
            except Exception as exc:
                print(f"  skip {repo.get('full_name')}: {exc}")
                continue
            if source and source["url"] not in existing_urls:
                print(f"{language}: add {source['name']} -> {source['url']}")
                existing_urls.add(source["url"])
                current.append(source)
                added += 1
                break
    if dry_run:
        print("Dry run: no file was changed.")
        return
    if added:
        with open(CATALOG_PATH, "w", encoding="utf-8") as file:
            json.dump(catalog, file, indent=2, ensure_ascii=False)
            file.write("\n")
        print(f"Added {added} source(s) to {CATALOG_PATH}.")
    else:
        print("No new source was added.")


if __name__ == "__main__":
    main()
