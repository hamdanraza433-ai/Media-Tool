import urllib.request
import json

cobalt_instances = [
    'https://api.cobalt.tools',
    'https://cobalt-api.kwiatekm.tokyo',
    'https://api.wuk.sh'
]

test_urls = [
    'https://www.instagram.com/reel/C9mUjY_sZ6G/',
    'https://www.youtube.com/watch?v=dQw4w9WgXcQ'
]

for inst in cobalt_instances:
    for target in test_urls:
        try:
            req = urllib.request.Request(
                f'{inst}/',
                data=json.dumps({'url': target}).encode('utf-8'),
                headers={
                    'Accept': 'application/json',
                    'Content-Type': 'application/json',
                    'User-Agent': 'MediaFlow-Downloader/1.0'
                }
            )
            with urllib.request.urlopen(req, timeout=10) as resp:
                data = json.loads(resp.read().decode('utf-8'))
                print(f"Cobalt {inst} for {target[:30]}: status={data.get('status')}")
                if 'url' in data:
                    print(f"  Direct download url: {data['url'][:80]}")
                if 'picker' in data:
                    print(f"  Picker items: {len(data['picker'])}")
        except Exception as e:
            print(f"Cobalt {inst} for {target[:30]} error: {e}")
