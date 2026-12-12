import urllib.request
import re

urls = [
    'https://www.facebook.com/reel/1048866579679808',
    'https://www.facebook.com/watch/?v=10153231379946729'
]

for url in urls:
    req = urllib.request.Request(url, headers={
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
        'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
        'Accept-Language': 'en-US,en;q=0.9',
        'Sec-Fetch-Mode': 'navigate'
    })
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            html = resp.read().decode('utf-8', errors='ignore')
            print(f"URL: {url} -> status: {resp.status}, len: {len(html)}")
            # Check for hd_src, sd_src, browser_native_sd_url, playable_url
            for k in ['playable_url', 'playable_url_quality_hd', 'browser_native_hd_url', 'browser_native_sd_url', 'sd_src', 'hd_src']:
                m = re.search(r'"' + k + r'"\s*:\s*"([^"]+)"', html)
                if m:
                    print(f"   Found key {k}: {m.group(1)[:80]}")
    except Exception as e:
        print(f"URL: {url} -> Error: {e}")
