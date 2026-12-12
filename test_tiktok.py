import urllib.request
import urllib.parse
import json

test_urls = [
    'https://www.tiktok.com/@tiktok/video/7106594312292453678',
    'https://www.tiktok.com/@scout2015/video/6718335390845095173'
]

for url in test_urls:
    try:
        encoded = urllib.parse.quote(url)
        api_url = f"https://www.tikwm.com/api/?url={encoded}&hd=1"
        req = urllib.request.Request(api_url, headers={
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
            'Referer': 'https://www.tikwm.com/'
        })
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode())
            print(f"TikTok status for {url}: code={data.get('code')}")
            if data.get('code') == 0:
                d = data.get('data', {})
                print("  Title:", d.get('title')[:60])
                print("  Author:", d.get('author', {}).get('nickname'))
                print("  Duration:", d.get('duration'))
                print("  HD video:", d.get('hdplay')[:80] if d.get('hdplay') else None)
                print("  Play video:", d.get('play')[:80] if d.get('play') else None)
                print("  Music/Audio:", d.get('music')[:80] if d.get('music') else None)
    except Exception as e:
        print("TikTok error:", e)
