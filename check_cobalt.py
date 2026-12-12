import urllib.request
import json

req = urllib.request.Request(
    'https://api.cobalt.tools/',
    data=json.dumps({'url': 'https://www.youtube.com/watch?v=dQw4w9WgXcQ'}).encode('utf-8'),
    headers={
        'Accept': 'application/json',
        'Content-Type': 'application/json'
    }
)
try:
    with urllib.request.urlopen(req) as resp:
        print("Resp:", resp.read().decode())
except urllib.error.HTTPError as e:
    print("Code:", e.code)
    print("Body:", e.read().decode())
except Exception as e:
    print("Err:", e)
