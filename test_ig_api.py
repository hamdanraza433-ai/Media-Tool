import urllib.request
import json

media_id = '3415507760357416582'
headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'X-IG-App-ID': '936619743392459',
    'Accept': '*/*',
    'Sec-Fetch-Site': 'same-origin'
}

for host in ['www.instagram.com', 'i.instagram.com']:
    url = f'https://{host}/api/v1/media/{media_id}/info/'
    req = urllib.request.Request(url, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=8) as resp:
            data = json.loads(resp.read().decode())
            print(f"{host} status: {resp.status}, items: {len(data.get('items', []))}")
            if data.get('items'):
                item = data['items'][0]
                print("  video_versions:", len(item.get('video_versions', [])))
                for v in item.get('video_versions', []):
                    print("    video url:", v.get('url')[:100])
    except Exception as e:
        print(f"{host} error: {e}")
