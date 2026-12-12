import urllib.request
import re
import json

shortcode = 'aye83DjauH'
url = f'https://www.instagram.com/p/{shortcode}/'

headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Sec-Fetch-Mode': 'navigate'
}

req = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(req, timeout=10) as resp:
    html = resp.read().decode('utf-8', errors='ignore')

# Match the json object containing xig_polaris_media
match = re.search(r'\{"data":\{"xig_polaris_media":\{.+?\}\}\}', html)
if not match:
    # Try finding starting at {"data":{"xig_polaris_media":
    idx = html.find('{"data":{"xig_polaris_media":')
    if idx != -1:
        # Find balanced braces
        depth = 0
        end = -1
        for i in range(idx, len(html)):
            if html[i] == '{': depth += 1
            elif html[i] == '}':
                depth -= 1
                if depth == 0:
                    end = i + 1
                    break
        raw_json = html[idx:end]
        print(f"Extracted json len: {len(raw_json)}")
        data = json.loads(raw_json)
        media = data['data']['xig_polaris_media']
        product = media.get('if_not_gated_logged_out', media)
        print("Username:", product.get('user', {}).get('username'))
        print("Caption:", product.get('caption', {}).get('text') if product.get('caption') else None)
        vids = product.get('video_versions', [])
        print(f"Video versions found: {len(vids)}")
        for v in vids:
            print(f"  {v.get('width')}x{v.get('height')}: {v.get('url')[:100]}")
        imgs = product.get('image_versions2', {}).get('candidates', [])
        print(f"Image candidates found: {len(imgs)}")
        for im in imgs[:2]:
            print(f"  {im.get('width')}x{im.get('height')}: {im.get('url')[:100]}")
