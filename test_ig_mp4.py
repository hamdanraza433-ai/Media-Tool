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

# Search for any mp4 or video links
mp4_matches = set(re.findall(r'https:[^"\'\s<>\\]+?\.mp4[^"\'\s<>\\]*', html))
print(f"Direct mp4 matches found: {len(mp4_matches)}")
for m in list(mp4_matches)[:5]:
    # unescape
    clean = m.replace('\\/', '/').replace('\\u0026', '&')
    print("  MP4:", clean[:120])

# Search for json data scripts
scripts = re.findall(r'<script type="application/json"[^>]*>(.*?)</script>', html)
print(f"JSON scripts found: {len(scripts)}")
for i, s in enumerate(scripts):
    if 'video' in s or 'media' in s or 'dash' in s or 'browser_native' in s:
        print(f"  Script {i} contains keywords, len={len(s)}")
        # Check if mp4 in this script
        vids = re.findall(r'https:[^"\'\s\\]+?\.mp4[^"\'\s\\]*', s)
        if vids:
            print("    Found video inside script:", vids[0].replace('\\/', '/')[:100])
