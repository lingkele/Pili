/* 03 动态 · 真实关注动态（需登录） */
import { api } from '../api.js';
import { $, esc, fmtNum, toast, bump, stagger } from '../ui.js';
import { icon } from '../icons.js';
import { nav } from '../nav.js';
import { store } from '../store.js';
import { openLogin } from './me.js';

const PILLS = [
  { key: 'all', label: '全部' },
  { key: 'video', label: '视频' },
  { key: 'image', label: '图文' },
  { key: 'forward', label: '转发' },
];

const MAX_PAGES = 10;
let current = 'all';
// offset 是 feed/all 的翻页游标（服务端 data.offset 透传），hasMore 来自 data.has_more
let feed = { login: null, items: [], error: '', offset: '', hasMore: true };
let inflight = null;
let again = false;
let loadedAt = 0;
let loadingMore = false;
let moreError = '';
let painted = 0;      // 已消费的 items 数量（追加游标，与分区过滤无关）
let pages = 0;
let io = null;

function resetFeed() {
  feed = { login: null, items: [], error: '', offset: '', hasMore: true };
  loadingMore = false;
  moreError = '';
  painted = 0;
  pages = 0;
}

function match(p) {
  if (current === 'all') return true;
  return p.kind === current;
}

/* 登录 / 退出后清掉游客缓存；正停在动态页就立刻重拉 */
export function onLoggedIn() {
  loadedAt = 0;
  resetFeed();
  const screen = $('#s-feed');
  if (screen && screen.classList.contains('on')) renderFeed(true);
}

export function renderFeed(force) {
  paintPills();
  const body = $('#feedBody');
  if (!body) return;

  if (!loadedAt || force || Date.now() - loadedAt > 60_000) {
    body.innerHTML = skeleton();
    const foot = $('#feedFoot');
    if (foot) foot.innerHTML = '';
    load(force);
  } else {
    paint();
  }
}

async function load(force = false) {
  if (inflight) {
    if (force) again = true;
    return inflight;
  }
  const p = (async () => {
    try {
      feed = await api.feed(force);
      painted = 0;
      pages = 1;
      moreError = '';
      loadingMore = false;
      feed.offset = feed.offset || '';
      // 没有游标就没有下一页，即便接口说 has_more 也不继续请求
      feed.hasMore = feed.hasMore !== false && !!feed.offset;
      // 服务端说游客、但 /api/me 已经是登录态：多半是登录回包与 feed 撞车了，补一次
      if (feed.login === false) healGuest();
    } catch (e) {
      feed = { login: true, items: [], error: e.message, offset: '', hasMore: false };
      painted = 0;
      pages = 0;
    }
    loadedAt = Date.now();
    paint();
  })();
  inflight = p;
  const done = () => {
    if (inflight === p) inflight = null;
    if (again) { again = false; load(true); }
  };
  p.then(done, done);
  return p;
}

let healingAt = 0;
async function healGuest() {
  if (Date.now() - healingAt < 5000) return;
  healingAt = Date.now();
  try {
    const m = await api.me(true);
    if (m && m.login) onLoggedIn();
  } catch (e) { /* 单次自愈失败不提示 */ }
}

function paintPills() {
  const pills = $('#feedPills');
  if (!pills) return;
  pills.innerHTML = PILLS.map(p =>
    `<button class="pill ${p.key === current ? 'on' : ''}" data-feed="${p.key}" type="button" aria-pressed="${p.key === current}">${p.label}</button>`
  ).join('');
}

function skeleton() {
  return `<div class="feed-sk">
    ${[0, 1, 2].map(() => `
      <div class="sk-post">
        <div class="sk sk-ava"></div>
        <div class="sk-lines"><div class="sk sk-line w40"></div><div class="sk sk-line w24"></div></div>
      </div>
      <div class="sk sk-para"></div>
      <div class="sk sk-media"></div>`).join('')}
  </div>`;
}

/* 触底状态条：加载更多 / 正在加载 / 失败重试 / 没有更多了 */
function paintFoot() {
  const foot = $('#feedFoot');
  if (!foot) return;
  if (feed.login === null || feed.login === false || feed.error || !feed.items.length) {
    foot.innerHTML = '';
  } else if (loadingMore) {
    foot.innerHTML = `<div class="feed-foot-sk"><div class="sk sk-line w40"></div><div class="sk sk-para"></div></div><p class="home-foot-tip">正在加载更多动态…</p>`;
  } else if (moreError) {
    foot.innerHTML = `<p class="home-foot-tip">${esc(moreError)}</p><button class="more-btn" type="button" data-more>重试</button>`;
  } else if (!feed.hasMore || !feed.offset || pages >= MAX_PAGES) {
    foot.innerHTML = `<p class="home-foot-tip">没有更多动态了 · 下拉刷新看看</p>`;
  } else {
    foot.innerHTML = `<button class="more-btn" type="button" data-more>加载更多动态</button>`;
  }
  rearm();
}

/* 重新 observe 会立即按当前相交状态回调一次，保证 footer 持续可见时也能继续翻页 */
function rearm() {
  const foot = $('#feedFoot');
  if (!io || !foot) return;
  io.unobserve(foot);
  io.observe(foot);
}

/* 触底预加载：提前 800px 触发，与首页推荐流一致 */
function bindInfinite() {
  const sc = $('#feedScroll');
  const foot = $('#feedFoot');
  if (!sc || !foot || io) return;
  io = new IntersectionObserver(entries => {
    if (entries.some(e => e.isIntersecting)) loadMore();
  }, { root: sc, rootMargin: '800px 0px', threshold: 0 });
  io.observe(foot);
}

/* 动态流增量分页：按 offset 游标拉下一页，id 去重后追加，不整表重绘 */
async function loadMore() {
  if (feed.login === false || feed.error) return;
  if (inflight || loadingMore) return;
  if (!feed.hasMore || !feed.offset || pages >= MAX_PAGES) {
    feed.hasMore = false;
    paintFoot();
    return;
  }
  loadingMore = true;
  moreError = '';
  paintFoot();
  try {
    const res = await api.feed(false, feed.offset);
    if (res.login === false) { onLoggedIn(); return; }   // 会话过期，回到游客/重登链路
    const seen = new Set(feed.items.map(p => p.id));
    const fresh = (res.items || []).filter(p => p && p.id && !seen.has(p.id));
    feed.items = feed.items.concat(fresh);
    feed.offset = res.offset || '';
    feed.hasMore = !!res.hasMore && !!feed.offset;
    pages += 1;
    // 一页全是重复 或 到 10 页上限就收敛，避免无限请求
    if (!fresh.length || pages >= MAX_PAGES) feed.hasMore = false;
  } catch (e) {
    moreError = e.message || '加载失败';
  } finally {
    loadingMore = false;
    paint(true);
  }
}

function paint(append = false) {
  const body = $('#feedBody');
  if (!body) return;

  if (feed.login === false) {
    body.innerHTML = `<div class="feed-guest">
      <span class="guest-ico">${icon('bolt')}</span>
      <h3>登录后查看关注动态</h3>
      <p>关注的 UP 主更新视频、图文和转发时，都会出现在这里。</p>
      <button class="pink-btn" type="button" data-act="login">扫码登录</button>
      <span class="guest-tip">游客也可以先逛首页和搜索</span>
    </div>`;
    body.querySelector('[data-act="login"]').addEventListener('click', openLogin);
    painted = 0;
    paintFoot();
    return;
  }

  if (feed.error && !feed.items.length) {
    body.innerHTML = `<div class="feed-guest">
      <span class="guest-ico">${icon('bolt')}</span>
      <h3>动态加载失败</h3>
      <p>${esc(feed.error)}</p>
      <button class="ghost-btn" type="button" data-act="retry">重试</button>
    </div>`;
    body.querySelector('[data-act="retry"]').addEventListener('click', () => {
      loadedAt = 0;
      renderFeed(true);
    });
    painted = 0;
    paintFoot();
    return;
  }

  const list = feed.items.filter(match);
  if (!append) {
    body.innerHTML = list.length
      ? list.map(item).join('')
      : `<div class="search-empty"><span class="ico">${icon('bolt')}</span><p>这个分区还没有动态</p></div>`;
    stagger(body, '.post');
    wire(body);
    painted = feed.items.length;
  } else {
    // 只追加新增且匹配当前分区的动态，保留已有节点、图片与滚动位置
    const fresh = feed.items.slice(painted).filter(match);
    if (fresh.length) {
      const frag = document.createElement('div');
      frag.innerHTML = fresh.map(item).join('');
      [...frag.children].forEach((n, i) => {
        n.style.setProperty('--i', Math.min(i, 12));
        wire(n);
        body.appendChild(n);
      });
    }
    painted = feed.items.length;
  }
  paintFoot();
}

/* 事件绑定限定在传入的根节点：追加时只 wire 新节点，避免重复监听 */
function wire(root) {
  root.querySelectorAll('[data-like-post]').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.dataset.likePost;
      const on = store.toggle('likedPosts', id);
      btn.classList.toggle('on', on);
      const n = Number(btn.dataset.count || 0) + (on ? 1 : 0);
      btn.querySelector('.ln').textContent = fmtNum(n);
      bump(btn, 'bump');
      toast(on ? '已点赞（本地记录）' : '已取消点赞');
    });
  });
  root.querySelectorAll('[data-act="comment"]').forEach(b => b.addEventListener('click', () => toast('评论功能请在播放页使用')));
  root.querySelectorAll('[data-act="forward"]').forEach(b => b.addEventListener('click', () => toast('转发需要登录后授权，当前仅本地记录')));
  root.querySelectorAll('[data-vid]').forEach(el => el.addEventListener('click', () => nav.openVideo(el.dataset.vid)));
  root.querySelectorAll('.feed-img img, .post-face').forEach(img => {
    img.addEventListener('error', () => img.classList.add('noimg'));
  });
}

function avatar(p, cls = '') {
  if (p.face) {
    return `<span class="avatar post-avatar ${cls}"><img class="post-face" src="${esc(p.face)}" alt="" loading="lazy" referrerpolicy="no-referrer"></span>`;
  }
  return `<span class="avatar ${cls}" style="background:linear-gradient(150deg,#8E9AA6,#5E6A76)">${esc((p.ch || '?').slice(0, 1))}</span>`;
}

function item(p) {
  const liked = store.has('likedPosts', p.id);
  const likeCount = Number(p.likes) || 0;
  const left = p.text && p.text !== p.name;
  return `
    <article class="post" data-post="${esc(p.id)}">
      <div class="post-head">
        ${avatar(p)}
        <div class="post-who">
          <div class="post-name">${esc(p.name)}</div>
          <div class="post-time">${esc(p.time)}${p.action ? ' · ' + esc(p.action) : ''}</div>
        </div>
        <span class="post-more">${icon('vmore')}</span>
      </div>
      ${left ? `<p class="post-text">${esc(p.text)}</p>` : ''}
      ${p.video ? videoCard(p.video) : ''}
      ${p.photos && p.photos.length ? images(p.photos) : ''}
      ${p.quote ? quote(p.quote) : ''}
      <div class="post-actions">
        <button class="pact" type="button" data-act="forward"><span class="ico">${icon('share')}</span><span class="ln">${fmtNum(p.shares)}</span></button>
        <button class="pact" type="button" data-act="comment"><span class="ico">${icon('comment')}</span><span class="ln">${fmtNum(p.comments)}</span></button>
        <button class="pact ${liked ? 'on' : ''}" type="button" data-like-post="${esc(p.id)}" data-count="${likeCount}" aria-pressed="${liked}">
          <span class="ico">${icon('heart')}</span><span class="ln">${fmtNum(likeCount + (liked ? 1 : 0))}</span>
        </button>
      </div>
    </article>`;
}

/* 动态里的视频卡：左图右文，灰底容器（按设计稿 03） */
function videoCard(v) {
  return `
    <div class="feed-video" role="button" tabindex="0" data-vid="${esc(v.id)}">
      <span class="fv-thumb">
        <img src="${esc(v.cover)}" alt="" loading="lazy" referrerpolicy="no-referrer">
        <i class="dur">${esc(v.dur)}</i>
        <i class="fv-play">${icon('play')}</i>
      </span>
      <span class="fv-main">
        <span class="fv-title">${esc(v.title)}</span>
        <span class="fv-meta">${esc(v.meta)}</span>
      </span>
    </div>`;
}

function images(photos) {
  const n = Math.min(photos.length, 3);
  return `<div class="feed-imgs n${n}">${photos.slice(0, 3).map(src =>
    `<span class="feed-img"><img src="${esc(src)}" alt="" loading="lazy" referrerpolicy="no-referrer"></span>`).join('')}</div>`;
}

function quote(q) {
  return `<div class="feed-quote">${avatar(q)}<div><div class="fq-name">${esc(q.name)}</div><div class="fq-text">${esc(q.text)}</div></div></div>`;
}

export function bindFeed() {
  $('#feedPills').addEventListener('click', e => {
    const b = e.target.closest('[data-feed]');
    if (!b) return;
    current = b.dataset.feed;
    paintPills();
    paint();
    const sc = $('#feedScroll');
    if (sc) sc.scrollTop = 0;
  });
  const foot = $('#feedFoot');
  if (foot && !foot.dataset.ready) {
    foot.dataset.ready = '1';
    foot.addEventListener('click', e => {
      if (e.target.closest('[data-more]')) loadMore();
    });
  }
  bindInfinite();
}