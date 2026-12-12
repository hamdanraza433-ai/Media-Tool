import urllib.request
import re
import json

url = 'https://www.instagram.com/reel/C9mUjY_sZ6G/'
req = urllib.request.Request(url, headers={
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9'
})
with urllib.request.urlopen(req, timeout=10) as resp:
    html = resp.read().decode('utf-8', errors='ignore')

# Search for any cdninstagram or fbcdn URLs in the whole html
cdn_urls = re.findall(r'https:[^"\'\s<>\\]+?(?:cdninstagram\.com|fbcdn\.net)[^"\'\s<>\\]*', html)
print(f"Total CDN URLs in HTML: {len(cdn_urls)}")
for u in cdn_urls[:10]:
    clean = u.replace('\\/', '/').replace('\\u0026', '&')
    print(" ", clean[:100])
