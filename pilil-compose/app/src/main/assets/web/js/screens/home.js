/* 01 发现 · 真实推荐流 */
import { api } from '../api.js';
import { $, esc, sheet, stagger, toast } from '../ui.js';
import { icon } from '../icons.js';
import { nav } from '../nav.js';

const TABS = [
  { key: '推荐', rid: null },
  { key: '热门', rid: '0' },
  { key: '影视', rid: '181' },
  { key: '知识', rid: '36' },
];
let tab = '推荐';
let bound = false;
const state = {
  loading: false, loadingMore: false, error: '', moreError: '',
  items: [], at: 0, idx: 0, hasMore: true, painted: 0, pages: 0,
};
const MAX_PAGES = 10;
let io = null;

function resetFeed() {
  state.items = [];
  state.at = 0;
  state.idx = 0;
  state.hasMore = true;
  state.painted = 0;
  state.pages = 0;
  state.moreError = '';
}

/* 触底状态条：P0 兜底（有明确状态，不再是一片空白） */
function paintFoot() {
  const foot = $('#homeFoot');
  if (!foot) return;
  const t = TABS.find(x => x.key === tab) || TABS[0];
  if (state.error || (state.loading && !state.items.length)) {
    foot.innerHTML = '';
  } else if (state.loadingMore) {
    const sk = Array.from({ length: 2 }, () => `
      <div class="vcard sk"><div class="cover"></div><div class="sk-line w80"></div><div class="sk-line w40"></div></div>`).join('');
    foot.innerHTML = `<div class="home-foot-sk">${sk}</div><p class="home-foot-tip">正在加载更多…</p>`;
  } else if (state.moreError) {
    foot.innerHTML = `<p class="home-foot-tip">${esc(state.moreError)}</p><button class="more-btn" type="button" data-more>重试</button>`;
  } else if (!state.hasMore) {
    foot.innerHTML = `<p class="home-foot-tip">${t.rid !== null ? '已展示全部榜单 · 去推荐流看更多' : '已经到底了 · 下拉刷新换一批'}</p>`;
  } else {
    foot.innerHTML = `<button class="more-btn" type="button" data-more>加载更多</button>`;
  }
  rearm();
}

/* 重新 observe 会立即按当前相交状态回调一次，保证 footer 持续可见时也能继续翻页 */
function rearm() {
  const foot = $('#homeFoot');
  if (!io || !foot) return;
  io.unobserve(foot);
  io.observe(foot);
}

/* 触底预加载：提前 800px（约 3/4 屏）触发，避免滑到底才转圈 */
function bindInfinite() {
  const sc = $('#homeScroll');
  const foot = $('#homeFoot');
  if (!sc || !foot || io) return;
  io = new IntersectionObserver(entries => {
    if (entries.some(e => e.isIntersecting)) loadMore();
  }, { root: sc, rootMargin: '800px 0px', threshold: 0 });
  io.observe(foot);
}

/* 推荐流增量分页：按 fresh_idx 拉下一页，bvid 去重后追加，不整表重绘 */
async function loadMore() {
  const t = TABS.find(x => x.key === tab) || TABS[0];
  if (t.rid !== null) return;
  if (state.loading || state.loadingMore || state.error) return;
  if (!state.hasMore || state.pages >= MAX_PAGES) {
    state.hasMore = false;
    paintFoot();
    return;
  }
  state.loadingMore = true;
  state.moreError = '';
  paintFoot();
  try {
    const res = await api.home(20, false, state.idx);
    const seen = new Set(state.items.map(v => v.bvid));
    const fresh = (res.items || []).filter(v => v.bvid && !seen.has(v.bvid));
    state.items = state.items.concat(fresh);
    state.pages += 1;
    state.idx = Number(res.nextIdx) || state.idx + 20;
    // 新增过少说明推荐流开始重复，收敛为「已经到底了」，避免无限请求
    if (fresh.length < 4 || state.pages >= MAX_PAGES) state.hasMore = false;
  } catch (e) {
    state.moreError = e.message || '加载失败';
  } finally {
    state.loadingMore = false;
    paint(true);
  }
}

export function homeTab() { return tab; }

function skeleton() {
  return Array.from({ length: 6 }, () => `
    <div class="vcard sk">
      <div class="cover"></div>
      <div class="sk-line w80"></div>
      <div class="sk-line w40"></div>
    </div>`).join('');
}

function card(v) {
  return `
    <button class="vcard" type="button" data-vid="${esc(v.bvid || v.id)}">
      <div class="cover">
        <img class="vcover-img" src="${esc(v.cover)}" alt="" loading="lazy" decoding="async">
        ${v.views ? `<span class="cstat">${icon('play', 'cstat-ico')}${esc(v.views)}</span>` : ''}
        <span class="dur">${esc(v.dur)}</span>
      </div>
      <h3 class="vtitle">${esc(v.title)}</h3>
      <p class="vmeta"><span class="up-chip">UP</span>${esc(v.up)}</p>
    </button>`;
}

function errorBox() {
  return `
    <div class="home-error">
      <p>${esc(state.error || '加载失败')}</p>
      <button class="ghost-btn" type="button" data-retry>重新加载</button>
    </div>`;
}

function paintTabs() {
  const tabs = $('#homeTabs');
  tabs.querySelectorAll('.htab').forEach(b => {
    const on = b.dataset.tab === tab;
    b.classList.toggle('on', on);
    b.setAttribute('aria-selected', on ? 'true' : 'false');
  });
}

function paint(append = false) {
  paintTabs();
  const grid = $('#homeGrid');
  if (state.loading && !state.items.length) {
    grid.innerHTML = skeleton();
    paintFoot();
    return;
  }
  if (state.error && !state.items.length) {
    grid.innerHTML = errorBox();
    paintFoot();
    return;
  }
  if (!append) {
    grid.innerHTML = state.items.length ? state.items.map(card).join('') : '<p class="home-empty">这里还没有内容</p>';
    state.painted = state.items.length;
    stagger(grid, '.vcard');
  } else {
    // 只追加新增卡片，保留已有卡片的图片与滚动位置，不重播整表入场动画
    const fresh = state.items.slice(state.painted);
    if (fresh.length) {
      const frag = document.createElement('div');
      frag.innerHTML = fresh.map(card).join('');
      [...frag.children].forEach((n, i) => {
        n.style.setProperty('--i', Math.min(i, 12));
        grid.appendChild(n);
      });
    }
    state.painted = state.items.length;
  }
  paintFoot();
}

async function load(force = false) {
  const t = TABS.find(x => x.key === tab) || TABS[0];
  if (!force && state.items.length && Date.now() - state.at < 60_000) return;
  state.loading = true;
  state.error = '';
  resetFeed();
  // 排行榜接口无分页能力，一次性展示全部，footer 给明确说明
  if (t.rid !== null) state.hasMore = false;
  paint();
  try {
    const res = t.rid === null ? await api.home(20, force, 0) : await api.rank(Number(t.rid), force);
    state.items = (res.items || []).filter(v => v.bvid);
    state.at = Date.now();
    state.pages = 1;
    state.idx = Number(res.nextIdx) || 20;
    if (state.items.length < 8) state.hasMore = false;
  } catch (e) {
    state.error = e.message || '网络不太稳定，稍后再试';
    state.items = [];
    state.hasMore = false;
  } finally {
    state.loading = false;
    paint();
  }
}

/* 下拉刷新：只在列表顶部、单指下拉超过 42px 时触发 */
function bindPull() {
  const sc = $('#homeScroll');
  const ptr = $('#homePtr');
  if (!sc || !ptr || ptr.dataset.ready) return;
  ptr.dataset.ready = '1';
  const text = ptr.querySelector('.ptr-t');
  let startY = 0, pulling = false;

  const close = () => {
    ptr.classList.remove('on');
    ptr.style.transition = 'height .2s var(--ease)';
    ptr.style.height = '0px';
    text.textContent = '下拉刷新';
  };

  sc.addEventListener('touchstart', e => {
    if (sc.scrollTop > 0 || e.touches.length !== 1) { pulling = false; return; }
    startY = e.touches[0].clientY;
    pulling = true;
    ptr.style.transition = 'none';
  }, { passive: true });

  sc.addEventListener('touchmove', e => {
    if (!pulling) return;
    const dy = e.touches[0].clientY - startY;
    if (dy <= 0) { ptr.style.height = '0px'; text.textContent = '下拉刷新'; return; }
    const h = Math.min(64, dy * 0.5);
    ptr.style.height = Math.round(h) + 'px';
    text.textContent = h >= 42 ? '松开刷新' : '下拉刷新';
  }, { passive: true });

  const end = () => {
    if (!pulling) return;
    pulling = false;
    const h = parseFloat(ptr.style.height) || 0;
    if (h < 42) { close(); return; }
    ptr.style.height = '46px';
    ptr.classList.add('on');
    text.textContent = '正在刷新…';
    Promise.resolve(load(true)).finally(() => setTimeout(close, 220));
  };
  sc.addEventListener('touchend', end);
  sc.addEventListener('touchcancel', end);
}

/* ---------- 长按卡片：形变菜单（对齐 bdFun 的 HomeVideoActions） ---------- */
function cardText(card, sel) {
  const el = card.querySelector(sel);
  return el ? el.textContent.trim() : '';
}

function copyText(text) {
  const done = () => toast('已复制 BV 号');
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(done, done);
      return;
    }
  } catch (e) { /* 回退到 execCommand */ }
  const ta = document.createElement('textarea');
  ta.value = text;
  document.body.appendChild(ta);
  ta.select();
  try { document.execCommand('copy'); } catch (e) {}
  ta.remove();
  done();
}

function dropCard(card, bvid) {
  card.classList.add('gone');
  setTimeout(() => card.remove(), 240);
  state.items = state.items.filter(v => (v.bvid || v.id) !== bvid);
  state.painted = state.items.length;
}

function openCardMenu(card) {
  const bvid = card.dataset.vid || '';
  const title = cardText(card, '.vtitle') || '视频';
  const upName = cardText(card, '.vmeta').replace(/^UP\s*/, '').trim();
  const items = [
    { label: '复制 BV 号', value: bvid, onPick: () => copyText(bvid) },
    { label: '添加至稍后再看', onPick: () => toast('已添加至稍后再看') },
    {
      label: '不感兴趣：当前视频', danger: true,
      onPick: () => { dropCard(card, bvid); toast('已减少此类推荐'); },
    },
  ];
  if (upName) {
    items.push({
      label: '不感兴趣：' + upName, danger: true,
      onPick: () => {
        state.items = state.items.filter(v => (v.up || '').trim() !== upName);
        [...$('#homeGrid').querySelectorAll('.vcard[data-vid]')].forEach(el => {
          if (cardText(el, '.vmeta').replace(/^UP\s*/, '').trim() === upName) el.remove();
        });
        state.painted = state.items.length;
        toast('已减少该 UP 主的推荐');
      },
    });
  }
  items.push({ label: '举报', danger: true, onPick: () => toast('已提交举报（演示）') });
  sheet({ title, items });
}

/* 480ms 长按触发；移动超过 12px 就当作滑动，取消长按 */
function bindLongPress() {
  const grid = $('#homeGrid');
  let timer = null;
  let origin = null;
  let suppress = false;
  const cancel = () => { clearTimeout(timer); timer = null; origin = null; };
  grid.addEventListener('pointerdown', e => {
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    const card = e.target.closest('.vcard[data-vid]');
    if (!card) return;
    origin = { card, x: e.clientX, y: e.clientY };
    suppress = false;
    clearTimeout(timer);
    timer = setTimeout(() => {
      if (!origin) return;
      const target = origin.card;
      origin = null;
      suppress = true;
      try { navigator.vibrate && navigator.vibrate(10); } catch (err) {}
      openCardMenu(target);
    }, 480);
  });
  grid.addEventListener('pointermove', e => {
    if (!origin) return;
    if (Math.hypot(e.clientX - origin.x, e.clientY - origin.y) > 12) cancel();
  }, { passive: true });
  grid.addEventListener('pointerup', cancel);
  grid.addEventListener('pointercancel', cancel);
  /* 长按已开菜单：随后的 click 不能再去开视频 */
  grid.addEventListener('click', e => {
    if (!suppress) return;
    suppress = false;
    e.preventDefault();
    e.stopPropagation();
  }, true);
}

export function renderHome() {  const tabs = $('#homeTabs');
  if (!tabs.dataset.ready) {
    tabs.innerHTML = TABS.map(t => `<button class="htab" type="button" role="tab" data-tab="${t.key}">${t.key}</button>`).join('');
    tabs.addEventListener('click', e => {
      const b = e.target.closest('.htab');
      if (!b || b.dataset.tab === tab) return;
      tab = b.dataset.tab;
      $('#homeScroll').scrollTop = 0;
      resetFeed();
      load(true);
    });
    tabs.dataset.ready = '1';
  }
  if (!bound) {
    bindPull();
    bindLongPress();
    bindInfinite();
    $('#homeFoot').addEventListener('click', e => {
      if (e.target.closest('[data-more]')) loadMore();
    });
    $('#homeGrid').addEventListener('click', e => {
      const retry = e.target.closest('[data-retry]');
      if (retry) return load(true);
      const c = e.target.closest('[data-vid]');
      if (c) nav.openVideo(c.dataset.vid);
    });
    $('#homeGrid').addEventListener('error', e => {
      const img = e.target;
      if (img && img.classList.contains('vcover-img')) img.closest('.cover').classList.add('noimg');
    }, true);
    $('#bellBtn').addEventListener('click', async () => {
      let me = null;
      try { me = await api.me(); } catch (e) {}
      if (!me || !me.login) {
        sheet({ title: '消息', items: [{ label: '登录后可查看回复与系统通知', onPick: () => nav.go('me') }] });
        return;
      }
      sheet({ title: '消息', items: [
        { label: '你收到新的回复', value: '刚刚' },
        { label: '关注的人更新了视频', value: '2小时前' },
        { label: '系统通知：PiliL 第三方客户端', value: '昨天' },
      ] });
    });
    bound = true;
  }
  paint();
  load();
}

export function resetHomeScroll() {
  const s = $('#homeScroll');
  if (s) s.scrollTop = 0;
  tab = '推荐';
  resetFeed();
  paint();
  load(true);
}

/* 再次点击「首页」：留在当前分区，重新拉一次推荐流 */
/* 再次点首页 tab：立刻回到顶部并重新拉取（bdFun 的 tab 再点刷新也是一次完整重载） */
export async function refreshHome() {
  const sc = $('#homeScroll');
  if (sc) sc.scrollTop = 0;
  const ptr = $('#homePtr');
  const ptrText = ptr && ptr.querySelector('.ptr-t');
  if (ptr) {
    clearTimeout(ptr._t);
    ptr.classList.add('on');
    ptr.style.height = '34px';
    if (ptrText) ptrText.textContent = '刷新中…';
  }
  state.at = 0;
  try {
    await load(true);
  } finally {
    if (ptr) {
      ptr._t = setTimeout(() => {
        ptr.classList.remove('on');
        ptr.style.height = '';
        if (ptrText) ptrText.textContent = '下拉刷新';
      }, 320);
    }
  }
}
