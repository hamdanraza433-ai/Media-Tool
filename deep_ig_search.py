import urllib.request
import re
import json

url = 'https://www.instagram.com/reel/C9mUjY_sZ6G/'
req = urllib.request.Request(url, headers={
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9'
})
with urllib.request.urlopen(req, timeout=10) as resp:
    html = resp.read().decode('utf-8', errors='ignore')

scripts = re.findall(r'<script type="application/json"[^>]*>(.*?)</script>', html)
print(f"Total json scripts: {len(scripts)}")

for i in [11, 17, 22, 26]:
    if i < len(scripts):
        s = scripts[i]
        try:
            data = json.loads(s)
            print(f"Script {i} parsed JSON successfully, type={type(data)}")
            # Recursively search for 'video_versions' or 'playable_url' or 'video_url'
            def search_dict(obj, path=""):
                if isinstance(obj, dict):
                    for k, v in obj.items():
                        new_path = f"{path}.{k}" if path else k
                        if k in ['video_versions', 'video_url', 'playable_url', 'browser_native_hd_url', 'xdt_shortcode_media', 'shortcode_media']:
                            print(f"  FOUND KEY: {new_path}")
                            if k == 'video_versions' and isinstance(v, list):
                                for item in v:
                                    print(f"    video_version: {item.get('width')}x{item.get('height')} -> {str(item.get('url'))[:90]}")
                            elif isinstance(v, str):
                                print(f"    value: {v[:90]}")
                        search_dict(v, new_path)
                elif isinstance(obj, list):
                    for idx, item in enumerate(obj):
                        search_dict(item, f"{path}[{idx}]")

            search_dict(data)
        except Exception as e:
            print(f"Script {i} JSON error: {e}")
