import urllib.request
import re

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

print("len:", len(html))
for m in re.finditer(r'xdt_shortcode_media|xig_polaris_media|video_versions|RelayPrefetchedStreamCache', html):
    print("Found token:", m.group(0), "at", m.start())
    print(html[m.start()-50:m.start()+150])
    print("---")
