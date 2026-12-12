import urllib.request
import re
import json

url = 'https://www.instagram.com/reel/C9mUjY_sZ6G/'
headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
}

req = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(req, timeout=10) as resp:
    html = resp.read().decode('utf-8', errors='ignore')

scripts = re.findall(r'<script type="application/json" data-sjs>(.*?)</script>', html)
print(f"data-sjs scripts found: {len(scripts)}")
for i, s in enumerate(scripts):
    if 'video_versions' in s or 'playable_url' in s or 'xdt_shortcode_media' in s or 'shortcode_media' in s or 'browser_native_hd_url' in s:
        print(f"  Script {i} MATCHES! len={len(s)}")
        # Look for video URLs
        urls = re.findall(r'"(https:[^"]+?\.mp4[^"]*)"', s)
        for u in urls:
            clean = u.replace('\\/', '/').replace('\\u0026', '&')
            print("     Video URL:", clean[:100])
