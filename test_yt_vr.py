import urllib.request
import json

video_id = 'jNQXAC9IVRw'

# Test ANDROID_VR client (famous for returning direct 720p/1080p/360p without signature)
vr_payload = {
    "videoId": video_id,
    "context": {
        "client": {
            "clientName": "ANDROID_VR",
            "clientVersion": "1.65.10",
            "deviceMake": "Oculus",
            "deviceModel": "Quest 3",
            "androidSdkVersion": 32,
            "userAgent": "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            "osName": "Android",
            "osVersion": "12L",
            "hl": "en",
            "gl": "US"
        }
    }
}

req_vr = urllib.request.Request(
    'https://www.youtube.com/youtubei/v1/player',
    data=json.dumps(vr_payload).encode('utf-8'),
    headers={
        'Content-Type': 'application/json',
        'User-Agent': 'com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip',
        'X-YouTube-Client-Name': '28',
        'X-YouTube-Client-Version': '1.65.10',
        'Origin': 'https://www.youtube.com'
    }
)

try:
    with urllib.request.urlopen(req_vr, timeout=10) as resp:
        data = json.loads(resp.read().decode('utf-8'))
        playability = data.get('playabilityStatus', {})
        print("ANDROID_VR client status:", playability.get('status'))
        streaming = data.get('streamingData', {})
        formats = streaming.get('formats', [])
        adaptive = streaming.get('adaptiveFormats', [])
        print(f"  Combined: {len(formats)}, Adaptive: {len(adaptive)}")
        for f in formats:
            print(f"    COMBINED {f.get('qualityLabel')} - {f.get('mimeType', '')[:30]}: url={bool(f.get('url'))}")
            if f.get('url'):
                print("      URL:", f['url'][:80])
        for a in adaptive:
            if a.get('url'):
                print(f"    ADAPTIVE {a.get('qualityLabel', a.get('audioQuality'))} - {a.get('mimeType', '')[:30]}: url=True")
except Exception as e:
    print("ANDROID_VR client error:", e)
