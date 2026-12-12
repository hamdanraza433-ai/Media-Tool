import urllib.request
import json
import math

def compute_syndication_token(tweet_id):
    d = (float(tweet_id) / 1e15) * math.pi
    int_part = int(d)
    frac_part = d - int_part
    digits = "0123456789abcdefghijklmnopqrstuvwxyz"
    sb = []
    if int_part == 0:
        sb.append('0')
    else:
        n = int_part
        temp = []
        while n > 0:
            temp.append(digits[n % 36])
            n //= 36
        sb.extend(reversed(temp))
    for _ in range(16):
        frac_part *= 36.0
        digit = int(frac_part)
        frac_part -= digit
        if 0 <= digit <= 35:
            sb.append(digits[digit])
    res = ''.join(sb).replace('0', '').replace('.', '')
    return res

tweet_id = '1799801934988775624'
tok = compute_syndication_token(int(tweet_id))
print("Computed token:", tok)

# Test syndication API
url = f"https://cdn.syndication.twimg.com/tweet-result?id={tweet_id}&lang=en&token={tok}"
req = urllib.request.Request(url, headers={
    'Origin': 'https://platform.twitter.com',
    'Referer': 'https://platform.twitter.com/'
})

try:
    with urllib.request.urlopen(req, timeout=8) as resp:
        data = json.loads(resp.read().decode())
        print("Syndication success! text:", data.get('text')[:60])
        media = data.get('mediaDetails', [])
        print(f"Media details: {len(media)}")
        for m in media:
            print("  type:", m.get('type'))
            vinfo = m.get('video_info', {})
            variants = vinfo.get('variants', [])
            print(f"  variants: {len(variants)}")
            for v in variants:
                if v.get('content_type') == 'video/mp4':
                    print("    MP4:", v.get('bitrate'), v.get('url')[:80])
except Exception as e:
    print("Syndication error:", e)

# Also test fxtwitter API
url_fx = f"https://api.fxtwitter.com/status/{tweet_id}"
req_fx = urllib.request.Request(url_fx, headers={'User-Agent': 'Mozilla/5.0'})
try:
    with urllib.request.urlopen(req_fx, timeout=8) as resp:
        data = json.loads(resp.read().decode())
        tweet = data.get('tweet', {})
        print("FxTwitter success! text:", tweet.get('text')[:60])
        media = tweet.get('media', {})
        if 'videos' in media:
            print(f"  Videos in fxtwitter: {len(media['videos'])}")
            for v in media['videos']:
                print("    video url:", v.get('url')[:80])
except Exception as e:
    print("FxTwitter error:", e)
