const id = '463440424141459456';

function getToken(id) {
  return ((Number(id) / 1e15) * Math.PI)
    .toString(36)
    .replace(/(0+|\.)/g, '');
}

const token = getToken(id);
console.log('Calculated token:', token);

const url = `https://cdn.syndication.twimg.com/tweet-result?id=${id}&lang=en&token=${token}`;

fetch(url, {
  headers: {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
    'Origin': 'https://platform.twitter.com',
    'Referer': 'https://platform.twitter.com/'
  }
}).then(res => {
  console.log('HTTP status:', res.status);
  return res.text();
}).then(text => {
  console.log('Response len:', text.length);
  try {
    const json = JSON.parse(text);
    console.log('Tweet text:', json.text);
    console.log('Media:', json.mediaDetails ? json.mediaDetails.length : 0);
    if (json.mediaDetails) {
      json.mediaDetails.forEach(m => console.log('  media item:', m.type, m.media_url_https));
    }
  } catch (e) {
    console.log('Not JSON:', text.slice(0, 100));
  }
}).catch(err => {
  console.error('Fetch error:', err);
});
