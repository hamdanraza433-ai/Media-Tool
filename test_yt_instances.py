import urllib.request
import json

instances = [
    'https://pipedapi.kavin.rocks',
    'https://api.piped.private.coffee',
    'https://piped-api.lunar.icu',
    'https://api.piped.projectsegfau.lt',
    'https://invidious.nerdvpn.de',
    'https://inv.tux.pizza',
    'https://invidious.protokolla.fi'
]

video_id = 'jNQXAC9IVRw'

for inst in instances:
    try:
        if 'invidious' in inst or 'inv.' in inst:
            url = f"{inst}/api/v1/videos/{video_id}"
        else:
            url = f"{inst}/streams/{video_id}"
        req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
        with urllib.request.urlopen(req, timeout=6) as resp:
            data = json.loads(resp.read().decode())
            print(f"SUCCESS with {inst}!")
            if 'formatStreams' in data:
                print("  Invidious formatStreams:", len(data['formatStreams']))
                for f in data['formatStreams'][:2]:
                    print("   ", f.get('resolution'), f.get('container'), f.get('url')[:60])
            elif 'videoStreams' in data:
                print("  Piped videoStreams:", len(data['videoStreams']))
                for f in data['videoStreams'][:2]:
                    print("   ", f.get('quality'), f.get('mimeType'), f.get('url')[:60])
            break
    except Exception as e:
        print(f"{inst} failed: {e}")
