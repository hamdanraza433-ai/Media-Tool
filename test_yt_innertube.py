import urllib.request
import json

video_id = 'jNQXAC9IVRw'

# Test ANDROID client
android_payload = {
    "videoId": video_id,
    "context": {
        "client": {
            "clientName": "ANDROID",
            "clientVersion": "19.09.37",
            "androidSdkVersion": 30,
            "hl": "en",
            "gl": "US"
        }
    },
    "params": "2AMB"
}

req = urllib.request.Request(
    'https://www.youtube.com/youtubei/v1/player',
    data=json.dumps(android_payload).encode('utf-8'),
    headers={
        'Content-Type': 'application/json',
        'User-Agent': 'com.google.android.youtube/19.09.37(Linux; U; Android 11) gzip',
        'X-YouTube-Client-Name': '3',
        'X-YouTube-Client-Version': '19.09.37',
        'Origin': 'https://www.youtube.com'
    }
)

try:
    with urllib.request.urlopen(req, timeout=10) as resp:
        data = json.loads(resp.read().decode('utf-8'))
        playability = data.get('playabilityStatus', {})
        print("Android client status:", playability.get('status'))
        streaming = data.get('streamingData', {})
        formats = streaming.get('formats', [])
        adaptive = streaming.get('adaptiveFormats', [])
        print(f"  Combined formats: {len(formats)}, Adaptive: {len(adaptive)}")
        for f in formats[:3]:
            print(f"    {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}: url={bool(f.get('url'))}")
        for a in adaptive[:3]:
            print(f"    {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}: url={bool(a.get('url'))}")
except Exception as e:
    print("Android client error:", e)

# Test IOS client
ios_payload = {
    "videoId": video_id,
    "context": {
        "client": {
            "clientName": "IOS",
            "clientVersion": "19.29.1",
            "deviceMake": "Apple",
            "deviceModel": "iPhone14,5",
            "hl": "en",
            "gl": "US"
        }
    }
}

req_ios = urllib.request.Request(
    'https://www.youtube.com/youtubei/v1/player',
    data=json.dumps(ios_payload).encode('utf-8'),
    headers={
        'Content-Type': 'application/json',
        'User-Agent': 'com.google.ios.youtube/19.29.1 (iPhone14,5; U; CPU iOS 17_5_1 like Mac OS X)',
        'X-YouTube-Client-Name': '5',
        'X-YouTube-Client-Version': '19.29.1',
        'Origin': 'https://www.youtube.com'
    }
)

try:
    with urllib.request.urlopen(req_ios, timeout=10) as resp:
        data = json.loads(resp.read().decode('utf-8'))
        playability = data.get('playabilityStatus', {})
        print("IOS client status:", playability.get('status'))
        streaming = data.get('streamingData', {})
        formats = streaming.get('formats', [])
        adaptive = streaming.get('adaptiveFormats', [])
        print(f"  Combined formats: {len(formats)}, Adaptive: {len(adaptive)}")
        for f in formats[:3]:
            print(f"    {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}: url={bool(f.get('url'))}")
        for a in adaptive[:3]:
            print(f"    {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}: url={bool(a.get('url'))}")
except Exception as e:
    print("IOS client error:", e)
