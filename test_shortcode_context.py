import urllib.request
import re
import json

shortcode = 'C9mUjY_sZ6G'
url = f'https://www.instagram.com/reel/{shortcode}/'

headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Sec-Fetch-Mode': 'navigate'
}

req = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(req, timeout=10) as resp:
    html = resp.read().decode('utf-8', errors='ignore')

# Check if shortcode is in html
print(f"Is shortcode '{shortcode}' in HTML?", shortcode in html)
if shortcode in html:
    # Print occurrences context
    for m in re.finditer(re.escape(shortcode), html):
        start = max(0, m.start() - 100)
        end = min(len(html), m.end() + 200)
        print("Occurrence context:\n", html[start:end])
        print("---")
