import urllib.request
import json

video_id = 'jNQXAC9IVRw'
api_key = 'REPLACE_WITH_YOUTUBE_API_KEY'

test_clients = [
    {
        'name': 'TVHTML5',
        'client': {
            'clientName': 'TVHTML5',
            'clientVersion': '7.20230405.08.01',
            'theme': 'CLASSIC'
        }
    },
    {
        'name': 'ANDROID_TESTSUITE',
        'client': {
            'clientName': 'ANDROID_TESTSUITE',
            'clientVersion': '1.9',
            'androidSdkVersion': 30
        }
    },
    {
        'name': 'MEDIA_CONNECT',
        'client': {
            'clientName': 'MEDIA_CONNECT',
            'clientVersion': '2.0'
        }
    },
    {
        'name': 'MWEB',
        'client': {
            'clientName': 'MWEB',
            'clientVersion': '2.20240901.01.00'
        }
    }
]

for tc in test_clients:
    try:
        url = f'https://www.youtube.com/youtubei/v1/player?key={api_key}'
        payload = {
            'videoId': video_id,
            'context': {
                'client': {
                    **tc['client'],
                    'hl': 'en',
                    'gl': 'US'
                }
            }
        }
        req = urllib.request.Request(
            url,
            data=json.dumps(payload).encode('utf-8'),
            headers={
                'Content-Type': 'application/json',
                'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
                'Origin': 'https://www.youtube.com',
                'Referer': 'https://www.youtube.com'
            }
        )
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode('utf-8'))
            status = data.get('playabilityStatus', {}).get('status')
            formats = data.get('streamingData', {}).get('formats', [])
            adaptive = data.get('streamingData', {}).get('adaptiveFormats', [])
            direct_urls = [f.get('url') for f in formats + adaptive if f.get('url')]
            print(f"Client {tc['name']}: status={status}, formats={len(formats)}, adaptive={len(adaptive)}, direct_urls={len(direct_urls)}")
            if direct_urls:
                print(f"  FOUND DIRECT URL: {direct_urls[0][:80]}")
    except Exception as e:
        print(f"Client {tc['name']} error: {e}")
