import urllib.request
import json

ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_'

def shortcode_to_id(code):
    media_id = 0
    for letter in code:
        media_id = (media_id * 64) + ALPHABET.index(letter)
    return str(media_id)

shortcodes = ['C9mUjY_sZ6G', 'C_u12345678', 'DAyF5s-M_1E']

for sc in shortcodes:
    try:
        mid = shortcode_to_id(sc)
        print(f"Shortcode {sc} -> Media ID: {mid}")
        url = f'https://www.instagram.com/api/v1/media/{mid}/info/'
        req = urllib.request.Request(url, headers={
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
            'X-IG-App-ID': '936619743392459',
            'Accept': '*/*',
            'Sec-Fetch-Site': 'same-origin',
            'Referer': f'https://www.instagram.com/p/{sc}/'
        })
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode())
            items = data.get('items', [])
            print(f"  Success! items={len(items)}")
            if items:
                it = items[0]
                print("   title:", it.get('caption', {}).get('text', '')[:60] if it.get('caption') else 'No caption')
                vids = it.get('video_versions', [])
                print(f"   video_versions={len(vids)}")
                for v in vids[:2]:
                    print(f"     {v.get('width')}x{v.get('height')}: {v.get('url')[:80]}")
                imgs = it.get('image_versions2', {}).get('candidates', [])
                print(f"   image candidates={len(imgs)}")
                for img in imgs[:1]:
                    print(f"     img: {img.get('url')[:80]}")
    except Exception as e:
        print(f"  Error for {sc}: {e}")
