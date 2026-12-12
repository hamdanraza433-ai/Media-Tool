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

scripts = re.findall(r'<script type="application/json"[^>]*>(.*?)</script>', html)
for i in [11, 17, 22, 26]:
    if i < len(scripts):
        s = scripts[i]
        # Search for any https:// links
        links = re.findall(r'https:\\/\\/[^"\'\s]+', s)
        print(f"Script {i}: found {len(links)} links")
        for l in links[:5]:
            clean = l.replace('\\/', '/')
            print("   link:", clean[:100])
