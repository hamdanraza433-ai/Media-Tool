import urllib.request
import re
import json

url = 'https://www.instagram.com/p/aye83DjauH/'
headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Sec-Fetch-Mode': 'navigate'
}
req = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(req, timeout=10) as r:
    html = r.read().decode('utf-8', errors='ignore')

# Match video_versions
v_match = re.search(r'"video_versions"\s*:\s*\[\s*\{[^}]*"url"\s*:\s*"([^"]+)"', html)
if v_match:
    raw_vurl = v_match.group(1)
    clean_vurl = raw_vurl.replace('\\/', '/').replace('\\u0026', '&')
    print("Clean video URL:", clean_vurl[:120])
    
    # Try downloading with Referer
    dl_req = urllib.request.Request(clean_vurl, headers={
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
        'Referer': 'https://www.instagram.com/'
    })
    try:
        with urllib.request.urlopen(dl_req, timeout=10) as resp:
            data = resp.read(1024)
            print("Download HTTP Status:", resp.status)
            print("Content-Length:", resp.headers.get('Content-Length'))
            print("Content-Type:", resp.headers.get('Content-Type'))
            if b'ftyp' in data:
                print(">>> SUCCESS! CONFIRMED VALID MP4 VIDEO BYTES! <<<")
    except Exception as e:
        print("Download error:", e)
