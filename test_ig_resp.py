import urllib.request

url = 'https://www.instagram.com/api/v1/media/3415507760357416582/info/'
req = urllib.request.Request(url, headers={
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'X-IG-App-ID': '936619743392459',
    'Accept': '*/*'
})
try:
    with urllib.request.urlopen(req, timeout=10) as resp:
        print("Status:", resp.status)
        print("Headers:", resp.headers)
        body = resp.read().decode('utf-8', errors='ignore')
        print("Body[:300]:", body[:300])
except urllib.error.HTTPError as e:
    print("HTTPError:", e.code)
    print("Headers:", e.headers)
    print("Body[:300]:", e.read().decode('utf-8', errors='ignore')[:300])
except Exception as e:
    print("Error:", e)
