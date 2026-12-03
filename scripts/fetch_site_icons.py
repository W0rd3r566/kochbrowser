#!/usr/bin/env python3
"""Download published site favicons, normalize to PNG without redrawing."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.request import Request, urlopen
from io import BytesIO
from PIL import Image
import json

SOURCES = {
    "google": ["https://www.gstatic.com/images/branding/searchlogo/ico/favicon.ico", "https://www.google.com/favicon.ico"],
    "github": ["https://github.githubassets.com/assets/apple-touch-icon-180x180-a80b8e11abe2.png", "https://github.githubassets.com/favicons/favicon.png", "https://github.com/favicon.ico"],
    "youtube": ["https://www.youtube.com/s/desktop/cb518cf3/img/favicon_144x144.png", "https://www.youtube.com/favicon.ico"],
    "telegram": ["https://telegram.org/img/apple-touch-icon.png", "https://telegram.org/img/favicon.ico"],
    "reddit": ["https://reddit.com/apple-touch-icon-precomposed.png", "https://reddit.com/favicon.ico"],
    "duckduckgo": ["https://duckduckgo.com/favicon.ico"],
    "brave": ["https://brave.com/static-assets/images/cropped-brave_appicon_release-192x192.png", "https://brave.com/favicon.ico"],
    "wikipedia": ["https://www.wikipedia.org/static/apple-touch/wikipedia.png", "https://www.wikipedia.org/static/favicon/wikipedia.ico"],
    "chatgpt": ["https://chatgpt.com/unauth-mweb/images/chatgpt-icon-512x512.png", "https://chatgpt.com/unauth-mweb/apple-touch-icon.png"],
}
DOMAINS = {key: key + ".com" for key in SOURCES}
DOMAINS.update(telegram="telegram.org", wikipedia="wikipedia.org")
OUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/site-icons"
OUT.mkdir(parents=True, exist_ok=True)
Image.MAX_IMAGE_PIXELS = 4_000_000

def download(item):
    key, urls = item
    for url in urls + ["https://icons.duckduckgo.com/ip3/" + DOMAINS[key] + ".ico",
                       "https://www.google.com/s2/favicons?domain=" + DOMAINS[key] + "&sz=128"]:
        try:
            request = Request(url, headers={"User-Agent": "Mozilla/5.0 (compatible; KochBrowserBuild/1.0)", "Accept": "image/png,image/webp,image/x-icon,image/*"})
            with urlopen(request, timeout=12) as response:
                data = response.read(2_000_001)
                if len(data) > 2_000_000: raise ValueError("too large")
                final_url = response.geturl()
            with Image.open(BytesIO(data)) as original:
                image = original.convert("RGBA")
                if min(image.size) < 16: raise ValueError("too small")
                image.thumbnail((192,192), Image.Resampling.LANCZOS)
                if not image.getbbox(): raise ValueError("empty")
                image.save(OUT / (key+".png"), optimize=True)
            print(key, image.size, final_url, flush=True)
            return key, {"source": final_url, "width": image.width, "height": image.height}
        except Exception as exc:
            print(key, url, str(exc)[:160], flush=True)
    print("WARNING: no valid published icon retrieved for "+key, flush=True)
    return key, {"source": None}

if __name__ == "__main__":
    with ThreadPoolExecutor(max_workers=9) as pool:
        results = dict(pool.map(download, SOURCES.items()))
    (OUT / "sources.json").write_text(json.dumps(results, indent=2))
    print("Site icons:", sum(bool(v["source"]) for v in results.values()), "/", len(results), flush=True)
