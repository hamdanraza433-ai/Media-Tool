import urllib.request
import json

video_id = 'jNQXAC9IVRw'

# Test updated IOS client
ios_payload = {
    "videoId": video_id,
    "context": {
        "client": {
            "clientName": "IOS",
            "clientVersion": "21.26.4",
            "deviceMake": "Apple",
            "deviceModel": "iPhone16,2",
            "userAgent": "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            "osName": "iPhone",
            "osVersion": "18.3.2.22D82",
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
        'User-Agent': 'com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)',
        'X-YouTube-Client-Name': '5',
        'X-YouTube-Client-Version': '21.26.4',
        'Origin': 'https://www.youtube.com'
    }
)

try:
    with urllib.request.urlopen(req_ios, timeout=10) as resp:
        data = json.loads(resp.read().decode('utf-8'))
        playability = data.get('playabilityStatus', {})
        print("Updated IOS client status:", playability.get('status'))
        streaming = data.get('streamingData', {})
        formats = streaming.get('formats', [])
        adaptive = streaming.get('adaptiveFormats', [])
        print(f"  Combined: {len(formats)}, Adaptive: {len(adaptive)}")
        for f in formats[:3]:
            print(f"    {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}: url={bool(f.get('url'))}")
            if f.get('url'):
                print("      DIRECT URL:", f['url'][:80])
        for a in adaptive[:3]:
            print(f"    {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}: url={bool(a.get('url'))}")
except Exception as e:
    print("Updated IOS client error:", e)

# Test updated ANDROID client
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

try:
    with urllib.request.urlopen(req_android, timeout=10) as resp:
        data = json.loads(resp.read().decode('utf-8'))
        playability = data.get('playabilityStatus', {})
        print("Updated ANDROID client status:", playability.get('status'))
        streaming = data.get('streamingData', {})
        formats = streaming.get('formats', [])
        adaptive = streaming.get('adaptiveFormats', [])
        print(f"  Combined: {len(formats)}, Adaptive: {len(adaptive)}")
        for f in formats[:3]:
            print(f"    {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}: url={bool(f.get('url'))}")
            if f.get('url'):
                print("      DIRECT URL:", f['url'][:80])
        for a in adaptive[:3]:
            print(f"    {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}: url={bool(a.get('url'))}")
except Exception as e:
    print("Updated ANDROID client error:", e)
