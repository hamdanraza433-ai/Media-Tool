import urllib.request
import urllib.parse
import json

shortcode = 'C9mUjY_sZ6G'

# Test yt-dlp doc_ids for Instagram:
# Polar/Clips query doc_ids:
doc_ids = [
    '8845758582119845',
    '10015901848480474',
    '25531498899829322',
    '7360216654060862',
    '17849889814144410'
]

for doc_id in doc_ids:
    try:
        url = 'https://www.instagram.com/graphql/query'
        variables = json.dumps({"shortcode": shortcode, "child_comment_count": 0, "fetch_comment_count": 0, "parent_comment_count": 0, "has_threaded_comments": False})
        data = urllib.parse.urlencode({
            'doc_id': doc_id,
            'variables': variables,
            'lsd': 'AVqbxe3J_YA'
        }).encode('utf-8')
        
        req = urllib.request.Request(url, data=data, headers={
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
            'X-IG-App-ID': '936619743392459',
            'X-FB-LSD': 'AVqbxe3J_YA',
            'X-ASBD-ID': '129477',
            'Content-Type': 'application/x-www-form-urlencoded',
            'Accept': '*/*',
            'Origin': 'https://www.instagram.com',
            'Referer': f'https://www.instagram.com/reel/{shortcode}/'
        })
        with urllib.request.urlopen(req, timeout=10) as resp:
            res_str = resp.read().decode('utf-8')
            print(f"Doc ID {doc_id} -> status: {resp.status}, len: {len(res_str)}")
            res_json = json.loads(res_str)
            print(f"  keys: {list(res_json.keys())}")
            # check data
            data_obj = res_json.get('data', {})
            media = data_obj.get('xdt_shortcode_media') or data_obj.get('shortcode_media')
            if media:
                print(f"  SUCCESS! is_video={media.get('is_video')}, video_url={str(media.get('video_url'))[:80]}")
    except Exception as e:
        print(f"Doc ID {doc_id} error: {e}")
