import urllib.request
import json

video_id = 'dQw4w9WgXcQ'

android_payload = {
    "videoId": video_id,
    "context": {
        "client": {
            "clientName": "ANDROID",
            "clientVersion": "21.26.364",
            "androidSdkVersion": 30,
            "userAgent": "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            "osName": "Android",
            "osVersion": "11",
            "hl": "en",
            "gl": "US"
        }
    }
}

req_android = urllib.request.Request(
    'https://www.youtube.com/youtubei/v1/player',
    data=json.dumps(android_payload).encode('utf-8'),
    headers={
        'Content-Type': 'application/json',
        'User-Agent': 'com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip',
        'X-YouTube-Client-Name': '3',
        'X-YouTube-Client-Version': '21.26.364',
        'Origin': 'https://www.youtube.com'
    }
)

with urllib.request.urlopen(req_android, timeout=10) as resp:
    data = json.loads(resp.read().decode('utf-8'))
    print("Status:", data.get('playabilityStatus', {}).get('status'))
    details = data.get('videoDetails', {})
    print("Title:", details.get('title'))
    print("Author:", details.get('author'))
    print("LengthSeconds:", details.get('lengthSeconds'))
    streaming = data.get('streamingData', {})
    formats = streaming.get('formats', [])
    adaptive = streaming.get('adaptiveFormats', [])
    print(f"Formats count: {len(formats)}, Adaptive: {len(adaptive)}")
    for f in formats:
        print(f"  COMBINED: itag={f.get('itag')}, {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}, url={bool(f.get('url'))}")
    direct_adaptive = [a for a in adaptive if a.get('url')]
    print(f"Direct adaptive streams: {len(direct_adaptive)}")
    for a in direct_adaptive:
        print(f"  ADAPTIVE: itag={a.get('itag')}, {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}")
