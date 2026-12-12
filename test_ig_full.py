import urllib.request
import re
import json

def extract_instagram(url):
    headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
        'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
        'Accept-Language': 'en-US,en;q=0.9',
        'Sec-Fetch-Mode': 'navigate'
    }
    req = urllib.request.Request(url, headers=headers)
    with urllib.request.urlopen(req, timeout=12) as r:
        html = r.read().decode('utf-8', errors='ignore')

    print(f"Loaded HTML len: {len(html)}")

    # 1. Search for video_versions directly via regex or JSON parsing
    # Look for RelayPrefetchedStreamCache blocks
    results = []
    
    # Method A: Look for "video_versions":\[\{...\}\]
    for m in re.finditer(r'"video_versions"\s*:\s*(\[\s*\{.+?\}\s*\])', html):
        try:
            vids = json.loads(m.group(1))
            for v in vids:
                u = v.get('url')
                if u:
                    results.append({
                        'width': v.get('width'),
                        'height': v.get('height'),
                        'url': u
                    })
        except Exception as e:
            pass

    # Method B: Search for xig_polaris_media JSON block
    match_polaris = re.search(r'"xig_polaris_media"\s*:\s*(\{.+?\}),\s*"__isXIGPolarisMedia"', html)
    if match_polaris:
        try:
            data = json.loads(match_polaris.group(1))
            user = data.get('user', {}).get('username') or data.get('owner', {}).get('username')
            caption = data.get('caption', {}).get('text')
            print(f"Polaris user: {user}, caption: {caption[:50] if caption else None}")
        except Exception as e:
            print("Polaris JSON parse err:", e)

    # Method C: Search for image_versions2
    images = []
    for m in re.finditer(r'"image_versions2"\s*:\s*\{\s*"candidates"\s*:\s*(\[\s*\{.+?\}\s*\])', html):
        try:
            cands = json.loads(m.group(1))
            for c in cands:
                u = c.get('url')
                if u:
                    images.append({
                        'width': c.get('width'),
                        'height': c.get('height'),
                        'url': u
                    })
        except Exception:
            pass

    print(f"Found {len(results)} video versions, {len(images)} image versions")
    if results:
        for v in results[:3]:
            print(f"  VIDEO: {v['width']}x{v['height']} -> {v['url'][:90]}")
    if images:
        for im in images[:2]:
            print(f"  IMAGE: {im['width']}x{im['height']} -> {im['url'][:90]}")

extract_instagram('https://www.instagram.com/p/aye83DjauH/')
extract_instagram('https://www.instagram.com/reel/aye83DjauH/')
