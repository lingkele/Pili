/* 真实 B 站数据接口封装：全部走本地代理 /api/*，浏览器无需跨域 */

const cache = new Map();

async function get(path, params = {}, ttl = 0, force = false) {
  const qs = new URLSearchParams(params).toString();
  const url = '/api/' + path + (qs ? '?' + qs : '');
  const key = url;
  if (ttl && !force && cache.has(key)) {
    const hit = cache.get(key);
    if (Date.now() - hit.at < ttl) return hit.value;
  }
  let lastErr;
  for (let attempt = 0; attempt < 3; attempt++) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 12000);
    try {
      const res = await fetch(url, { headers: { Accept: 'application/json' }, signal: ctrl.signal });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) {
        const err = new Error(data.error || `接口 ${path} 失败（${res.status}）`);
        err.code = res.status;
        if (res.status >= 500 && attempt < 2) { lastErr = err; await sleep(300); continue; }
        throw err;
      }
      if (ttl) cache.set(key, { at: Date.now(), value: data });
      return data;
    } catch (e) {
      lastErr = e;
      // 4xx 是业务错误（如 -412 风控），重试没有意义；仅网络错误 / 5xx / 超时重试
      if (attempt < 2 && (e.code == null || e.code >= 500)) { await sleep(300); continue; }
    } finally {
      clearTimeout(timer);
    }
  }
  throw lastErr;
}

function sleep(ms) { return new Promise(r => setTimeout(r, ms)); }

export const api = {
  // freshIdx 为推荐流翻页游标（B 站 rcmd 的 fresh_idx / fresh_idx_1h），0 = 首页
  home: (ps = 20, force = false, freshIdx = 0) => get('home',
    force ? { ps, refresh: 1, t: Date.now() } : { ps, idx: freshIdx },
    60_000, force),
  rank: (rid = 0, force = false) => get('rank', { rid }, 120_000, force),
  search: (q, page = 1) => get('search', { q, page }, 60_000),
  view: bvid => get('view', { bvid }, 60_000),
  playurl: (bvid, cid, qn) => get('playurl', qn != null && qn !== '' ? { bvid, cid, qn } : { bvid, cid }, 30_000),
  related: bvid => get('related', { bvid }, 120_000),
  replies: (bvid, sort = 2, offset = '') => get('replies', offset ? { bvid, sort, offset } : { bvid, sort }, 30_000),
  replySub: (bvid, root, pn = 1) => get('reply/sub', { bvid, root, pn }, 60_000),
  danmaku: cid => get('danmaku', { cid }, 300_000),
  me: (force = false) => get('me', {}, 15_000, force),
  upstat: mid => get('upstat', { mid }, 300_000),
  // offset 为动态流翻页游标（服务端从 data.offset 透传），空串 = 第一页
  feed: (force = false, offset = '') => get('feed', offset ? { offset } : {}, 60_000, force),
  loginQr: () => get('login/qr', {}, 0),
  loginPoll: key => get('login/poll', { key }, 0),
  logout: () => get('logout', {}, 0),
  img: url => (url && url.startsWith('/api/img') ? url : '/api/img?u=' + encodeURIComponent(url || '')),
};

/* 播放地址相对路径已由服务端转成 /api/stream?u=…，直接可用 */
export function proxyUrl(u) {
  if (!u) return '';
  if (u.startsWith('/api/')) return u;
  if (u.startsWith('http')) return '/api/stream?u=' + encodeURIComponent(u);
  return u;
}

export function fmtCount(n) {
  n = Number(n) || 0;
  if (n >= 100000000) return (n / 100000000).toFixed(1).replace('.0', '') + '亿';
  if (n >= 10000) return (n / 10000).toFixed(1).replace('.0', '') + '万';
  return String(n);
}

export function fmtDate(ts) {
  if (!ts) return '';
  const d = new Date(ts * 1000);
  const p = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

export function fmtClock(sec) {
  sec = Math.max(0, Math.floor(sec || 0));
  const h = Math.floor(sec / 3600);
  const m = Math.floor((sec % 3600) / 60);
  const s = sec % 60;
  const p = n => String(n).padStart(2, '0');
  return h ? `${h}:${p(m)}:${p(s)}` : `${p(m)}:${p(s)}`;
}