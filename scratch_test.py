import urllib.request
import urllib.parse
import json

test_url = 'https://www.instagram.com/reel/C9mUjY_sZ6G/'

# Test 1: saveig.app / snapinsta API
try:
    data = urllib.parse.urlencode({
        'q': test_url,
        't': 'media',
        'lang': 'en'
    }).encode()
    req = urllib.request.Request(
        'https://v3.fdownloader.net/api/ajaxSearch',
        data=data,
        headers={
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
            'Referer': 'https://fdownloader.net/en',
            'Origin': 'https://fdownloader.net',
            'X-Requested-With': 'XMLHttpRequest'
        }
    )
    with urllib.request.urlopen(req, timeout=10) as r:
        res = json.loads(r.read().decode())
        print("fdownloader status:", res.get('status'), "data len:", len(res.get('data', '')))
        # check if mp4 inside data
        import re
        mp4s = re.findall(r'href=[\"\'](https:[^\"\']+?\.mp4[^\"\']*)[\"\']', res.get('data', ''))
        print("  found mp4s:", len(mp4s))
        if mp4s:
            print("  mp4:", mp4s[0][:100])
except Exception as e:
    print("fdownloader error:", e)
