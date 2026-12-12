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

print(f"HTML len: {len(html)}")

# Find all script tags
scripts = re.findall(r'<script\b[^>]*>(.*?)</script>', html, re.DOTALL)
print(f"Total scripts: {len(scripts)}")

for idx, s in enumerate(scripts):
    if 'RelayPrefetchedStreamCache' in s or 'xig_polaris_media' in s or 'xdt_shortcode_media' in s:
        print(f"Script {idx} has RelayPrefetchedStreamCache! len={len(s)}")
        try:
            data = json.loads(s)
            # Find xig_polaris_media or xdt_shortcode_media recursively
            def find_media(obj):
                if isinstance(obj, dict):
                    if 'xig_polaris_media' in obj:
                        return obj['xig_polaris_media']
                    if 'xdt_shortcode_media' in obj:
                        return obj['xdt_shortcode_media']
                    for v in obj.values():
                        res = find_media(v)
                        if res: return res
                elif isinstance(obj, list):
                    for it in obj:
                        res = find_media(it)
                        if res: return res
                return None
            m = find_media(data)
            if m:
                print("  FOUND MEDIA OBJECT! Keys:", list(m.keys()))
                product = m.get('if_not_gated_logged_out') or m
                print("  product keys:", list(product.keys()))
                vids = product.get('video_versions')
                if vids:
                    print(f"  SUCCESS! Found {len(vids)} video versions:")
                    for v in vids:
                        print(f"    {v.get('width')}x{v.get('height')}: {v.get('url')[:80]}")
                imgs = product.get('image_versions2', {}).get('candidates')
                if imgs:
                    print(f"  SUCCESS! Found {len(imgs)} images:")
                    for im in imgs[:2]:
                        print(f"    {im.get('width')}x{im.get('height')}: {im.get('url')[:80]}")
        except Exception as e:
            print(f"  Parse error for script {idx}: {e}")
