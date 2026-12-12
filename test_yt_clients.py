import urllib.request
import json

video_id = 'jNQXAC9IVRw'
api_key = 'REPLACE_WITH_YOUTUBE_API_KEY'

clients = [
    {
        'name': 'TVHTML5_SIMPLY_EMBEDDED_PLAYER',
        'context': {
            'client': {
                'clientName': 'TVHTML5_SIMPLY_EMBEDDED_PLAYER',
                'clientVersion': '2.0',
                'hl': 'en',
                'gl': 'US'
            },
            'thirdParty': {
                'embedUrl': 'https://www.youtube.com'
            }
        },
        'headers': {
            'Origin': 'https://www.youtube.com',
            'Referer': 'https://www.youtube.com'
        }
    },
    {
        'name': 'ANDROID with key',
        'context': {
            'client': {
                'clientName': 'ANDROID',
                'clientVersion': '19.29.35',
                'androidSdkVersion': 34,
                'hl': 'en',
                'gl': 'US'
            }
        },
        'headers': {
            'User-Agent': 'com.google.android.youtube/19.29.35 (Linux; U; Android 14) gzip'
        }
    },
    {
        'name': 'WEB with key',
        'context': {
            'client': {
                'clientName': 'WEB',
                'clientVersion': '2.20240901.01.00',
                'hl': 'en',
                'gl': 'US'
            }
        },
        'headers': {
            'Origin': 'https://www.youtube.com',
            'Referer': 'https://www.youtube.com'
        }
    },
    {
        'name': 'WEB_EMBEDDED_PLAYER',
        'context': {
            'client': {
                'clientName': 'WEB_EMBEDDED_PLAYER',
                'clientVersion': '1.20240901.01.00',
                'hl': 'en',
                'gl': 'US'
            },
            'thirdParty': {
                'embedUrl': 'https://www.google.com'
            }
        },
        'headers': {
            'Origin': 'https://www.youtube.com'
        }
    }
]

for c in clients:
    try:
        url = f'https://www.youtube.com/youtubei/v1/player?key={api_key}'
        payload = {'videoId': video_id, 'context': c['context']}
        headers = {'Content-Type': 'application/json', **c['headers']}
        req = urllib.request.Request(url, data=json.dumps(payload).encode(), headers=headers)
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode())
            status = data.get('playabilityStatus', {}).get('status')
            formats = data.get('streamingData', {}).get('formats', [])
            adaptive = data.get('streamingData', {}).get('adaptiveFormats', [])
            has_url = any('url' in f for f in formats + adaptive)
            print(f"Client {c['name']} -> status: {status}, formats: {len(formats)}, adaptive: {len(adaptive)}, has direct url: {has_url}")
            for f in formats[:2]:
                if 'url' in f:
                    print("   format url:", f['url'][:80])
    except Exception as e:
        print(f"Client {c['name']} error: {e}")
