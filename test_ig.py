import urllib.request
import re
import json

# How does Instagram embed or GraphQL work for public posts?
# 1. Instagram GraphQL public query:
# query_hash or doc_id for shortcode_media:
# https://www.instagram.com/graphql/query/?query_hash=b3055c2e470540da2d261dfd3a3ae10d&variables={"shortcode":"C9mUjY_sZ6G"}
#
# 2. Instagram API v1 web info:
# https://i.instagram.com/api/v1/users/web_profile_info/
# https://www.instagram.com/api/v1/media/{media_id}/info/
#
# Let's test the graphql query hash:
url = 'https://www.instagram.com/graphql/query/?query_hash=b3055c2e470540da2d261dfd3a3ae10d&variables=%7B%22shortcode%22%3A%22C9mUjY_sZ6G%22%7D'
req = urllib.request.Request(url, headers={
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
    'Accept': 'application/json',
    'X-IG-App-ID': '936619743392459'
})
try:
    with urllib.request.urlopen(req, timeout=10) as resp:
        data = json.loads(resp.read().decode())
        media = data.get('data', {}).get('shortcode_media', {})
        print("GraphQL query_hash response:")
        print("  is_video:", media.get('is_video'))
        print("  video_url:", media.get('video_url'))
        print("  display_url:", media.get('display_url'))
except Exception as e:
    print("GraphQL query_hash error:", e)
