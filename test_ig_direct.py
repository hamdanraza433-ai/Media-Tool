import urllib.request
import re
import json

shortcodes = ['C9mUjY_sZ6G', 'C_u12345678', 'DA5xxxx']

# Test 1: Desktop page with sec-fetch headers
url = 'https://www.instagram.com/reel/C9mUjY_sZ6G/'
headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Sec-Fetch-Dest': 'document',
    'Sec-Fetch-Mode': 'navigate',
    'Sec-Fetch-Site': 'none',
    'Sec-Fetch-User': '?1',
    'Upgrade-Insecure-Requests': '1'
}

req = urllib.request.Request(url, headers=headers)
try:
    with urllib.request.urlopen(req, timeout=10) as resp:
        html = resp.read().decode('utf-8', errors='ignore')
        print(f"Direct IG page: len={len(html)}")
        # Check for video_versions or display_url or video_url
        for m in re.finditer(r'"video_url"\s*:\s*"([^"]+)"', html):
            print("  Found video_url:", m.group(1)[:100])
            break
        for m in re.finditer(r'"playback_url"\s*:\s*"([^"]+)"', html):
            print("  Found playback_url:", m.group(1)[:100])
            break
        # Also check for og:video in meta tags
        og_vid = re.search(r'<meta\s+(?:property|name)="og:video(?::secure_url)?"\s+content="([^"]+)"', html)
        if og_vid:
            print("  Found og:video:", og_vid.group(1)[:100])
except Exception as e:
    print("Direct IG page error:", e)
