import urllib.request
import re
import json

url = 'https://www.instagram.com/p/aye83DjauH/'
headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Sec-Fetch-Mode': 'navigate'
}
req = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(req, timeout=10) as r:
    html = r.read().decode('utf-8', errors='ignore')

# 1. Title/caption
title = "Instagram Media"
caption_m = re.search(r'"caption"\s*:\s*\{[^}]*"text"\s*:\s*"([^"]+)"', html)
if caption_m:
    title = caption_m.group(1).encode('utf-8').decode('unicode_escape')
print("Extracted title:", title)

# 2. Author
author = "Instagram Creator"
owner_m = re.search(r'"user"\s*:\s*\{[^}]*"username"\s*:\s*"([^"]+)"', html)
if owner_m:
    author = owner_m.group(1)
print("Extracted author:", author)

# 3. Images (image_versions2 or display_url)
imgs = []
for m in re.finditer(r'"display_url"\s*:\s*"([^"]+)"', html):
    raw = m.group(1).replace('\\/', '/').replace('\\u0026', '&')
    if raw not in imgs:
        imgs.append(raw)
print("Extracted display_url images:", len(imgs))
for img in imgs[:3]:
    print("  IMG:", img[:100])
