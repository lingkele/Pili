/* PiliL · 通用 UI 构件 */
import { icon } from './icons.js';
import { avatarStyle } from './art.js';

export const $ = (sel, root = document) => root.querySelector(sel);
export const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

export function esc(s) {
  return String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

export function fmtNum(n) {
  n = Number(n) || 0;
  if (n >= 100000000) return (n / 100000000).toFixed(1).replace(/\.0$/, '') + '亿';
  if (n >= 10000) return (n / 10000).toFixed(1).replace(/\.0$/, '') + '万';
  return n.toLocaleString('en-US');
}

export function debounce(fn, ms = 220) {
  let t;
  return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); };
}

/* ---------- 动效 ---------- */

/* 给元素加一次性的弹跳类，动画结束自动摘掉 */
export function bump(el, cls = 'bump') {
  if (!el) return;
  const seq = (el.__bumpSeq || 0) + 1;
  el.__bumpSeq = seq;
  const clear = () => { if (el.__bumpSeq === seq) el.classList.remove(cls); };
  el.classList.remove(cls);
  void el.offsetWidth;
  el.classList.add(cls);
  /* 动效被系统「减少动态效果」压成 .01ms 时 animationend 不一定派发，兜底定时清理 */
  el.addEventListener('animationend', clear, { once: true });
  setTimeout(clear, 600);
}

/* 列表错峰入场：把顺序写进 --i，CSS 用 animation-delay 播放 */
export function stagger(root, sel) {
  if (!root) return;
  [...root.querySelectorAll(sel)].forEach((el, i) => el.style.setProperty('--i', Math.min(i, 12)));
}

/* 全局点按水波纹：只挂在按钮类元素上，避免给整页加监听负担 */
export function initMotion() {
  document.addEventListener('pointerdown', e => {
    const t = e.target.closest('.btn, .follow, .sheet-item, .tab, .htab, .pact, .cmt-act, .srow, .login-btn, .search-cancel');
    if (!t || t.disabled) return;
    const r = t.getBoundingClientRect();
    if (!r.width || !r.height) return;
    const d = Math.max(r.width, r.height) * 1.6;
    const s = document.createElement('span');
    s.className = 'rip';
    s.style.width = s.style.height = d + 'px';
    s.style.left = (e.clientX - r.left - d / 2) + 'px';
    s.style.top = (e.clientY - r.top - d / 2) + 'px';
    t.classList.add('has-rip');
    t.appendChild(s);
    const clear = () => {
      s.remove();
      if (!t.querySelector('.rip')) t.classList.remove('has-rip');
    };
    s.addEventListener('animationend', clear, { once: true });
    setTimeout(clear, 600);
  }, { passive: true });
}

export function avatar(ch, cls = '') {
  return `<span class="avatar ${cls}" style="${avatarStyle(ch)}">${esc(ch)}</span>`;
}

/* ---------- status bar ---------- */
export function mountStatusBars() {
  const wifi = `<svg class="sb-wifi" viewBox="0 0 16 12" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"><path d="M1.4 4.4a9.6 9.6 0 0 1 13.2 0"/><path d="M3.9 7a6 6 0 0 1 8.2 0"/><path d="M6.4 9.5a2.4 2.4 0 0 1 3.2 0"/><circle cx="8" cy="11.2" r=".7" fill="currentColor" stroke="none"/></svg>`;
  $$('[data-sb]').forEach(sb => {
    sb.innerHTML = `<span class="sb-time">9:41</span>
      <span class="sb-right">
        <span class="sb-bars"><i></i><i></i><i></i><i></i></span>${wifi}
        <span class="sb-bat"><i></i></span>
      </span>`;
  });
  const paint = () => {
    const d = new Date();
    const txt = `${d.getHours()}:${String(d.getMinutes()).padStart(2, '0')}`;
    $$('.sb-time').forEach(el => { el.textContent = txt; });
  };
  paint();
  setInterval(paint, 20000);
}

/* ---------- tabbar ---------- */
const TABS = [
  { key: 'home', label: '首页', icon: 'house', fill: 'homeFill' },
  { key: 'feed', label: '动态', icon: 'bolt', fill: 'boltFill' },
  { key: 'me', label: '我的', icon: 'user', fill: 'userFill' },
];

/* 把选中项底下的粉色软胶囊移过去（left/top 过渡即滑动动画） */
function placeLens(bar, animate) {
  const lens = bar.querySelector('.tab-lens');
  const on = bar.querySelector('.tab.on');
  if (!lens || !on) return;
  const base = lens.offsetParent || bar;
  const b = base.getBoundingClientRect();
  const r = on.getBoundingClientRect();
  if (!r.width) return;
  const w = Math.max(40, r.width - 14), h = 50;
  lens.style.width = w + 'px';
  lens.style.height = h + 'px';
  lens.style.left = (r.left - b.left + (r.width - w) / 2) + 'px';
  lens.style.top = (r.top - b.top + (r.height - h) / 2) + 'px';
  if (animate) {
    lens.classList.remove('pop');
    void lens.offsetWidth;
    lens.classList.add('pop');
  }
}

export function mountTabBars() {
  $$('[data-tabbar]').forEach(bar => {
    const own = bar.dataset.tabbar;
    bar.innerHTML = `<div class="dock">
      <i class="tab-lens" aria-hidden="true"></i>` + TABS.map(t => `
      <button class="tab ${t.key === own ? 'on' : ''}" type="button" data-tab="${t.key}" aria-label="${t.label}">
        <span class="ico">${icon(t.key === own ? t.fill : t.icon)}</span><span>${t.label}</span>
      </button>`).join('') + `</div>
      <button class="tab-search" type="button" data-nav="search" aria-label="搜索">
        <span class="ico">${icon('search')}</span>
      </button>`;
    bar.dataset.ready = '1';
    requestAnimationFrame(() => placeLens(bar, false));
  });
  window.addEventListener('resize', () => {
    $$('[data-tabbar]').forEach(bar => placeLens(bar, false));
  });
}

/* 切屏后点亮当前 tab（图标同步换成实心变体，镜片滑过去） */
export function setTab(key) {
  $$('.tab').forEach(el => {
    const on = el.dataset.tab === key;
    const t = TABS.find(x => x.key === el.dataset.tab);
    el.classList.toggle('on', on);
    if (on) el.setAttribute('aria-current', 'page');
    else el.removeAttribute('aria-current');
    const ico = el.querySelector('.ico');
    if (t && ico) ico.innerHTML = icon(on ? t.fill : t.icon);
    if (on) bump(el, 'tapped');
  });
  $$('[data-tabbar]').forEach(bar => placeLens(bar, true));
}

/* ---------- toast ---------- */
let toastTimer;
export function toast(msg, ms = 1700) {
  const el = $('#toast');
  if (!el) return;
  el.textContent = msg;
  el.classList.add('on');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove('on'), ms);
}

/* ---------- bottom sheet ---------- */
let escHandler = null;

/* 弹层出现时通知原生外壳临时收起导航栏，免得小白条压在弹层按钮上 */
let overlayDepth = 0;
function overlay(open) {
  overlayDepth = Math.max(0, overlayDepth + (open ? 1 : -1));
  try {
    document.dispatchEvent(new CustomEvent('pili:overlay', { detail: overlayDepth }));
  } catch (e) {}
}

export function sheet({ title, items, note }) {
  const root = $('#sheetRoot');
  root.innerHTML = `
    <div class="scrim" data-close></div>
    <div class="sheet" role="dialog" aria-modal="true" aria-label="${esc(title || '选项')}">
      <div class="grabber"></div>
      ${title ? `<div class="sheet-title">${esc(title)}</div>` : ''}
      ${items.map((it, i) => `
        <button class="sheet-item ${it.active ? 'on' : ''} ${it.danger ? 'danger' : ''}" type="button" data-i="${i}">
          <span>${esc(it.label)}</span>
          ${it.active ? `<span class="ico">${icon('check')}</span>` : (it.value ? `<span class="srow-value">${esc(it.value)}</span>` : '')}
        </button>`).join('')}
      ${note ? `<div class="sfoot" style="padding-top:6px">${esc(note)}</div>` : ''}
    </div>`;
  root.classList.add('on');
  overlay(true);
  /* 长按开菜单时手指还按着，松手产生的 click 会落在刚出现的遮罩上；
     刚打开的 300ms 内不响应遮罩，避免「一松手菜单就没了」 */
  const openedAt = Date.now();
  let closed = false;
  const close = () => {
    if (closed) return;
    closed = true;
    overlay(false);
    root.classList.remove('on');
    setTimeout(() => { if (!root.classList.contains('on')) root.innerHTML = ''; }, 320);
    if (escHandler) { document.removeEventListener('keydown', escHandler); escHandler = null; }
  };
  root.onclick = (e) => {
    const item = e.target.closest('[data-i]');
    if (item) {
      const it = items[Number(item.dataset.i)];
      close();
      it.onPick && it.onPick();
      return;
    }
    if (e.target.closest('[data-close]') && Date.now() - openedAt > 300) close();
  };
  escHandler = (e) => { if (e.key === 'Escape') close(); };
  document.addEventListener('keydown', escHandler);
  return close;
}

export function confirmSheet({ title, text, ok = '确定', cancel = '取消', danger = false, onOk }) {
  const root = $('#sheetRoot');
  return new Promise(resolve => {
    root.innerHTML = `
      <div class="scrim" data-close></div>
      <div class="sheet" role="dialog" aria-modal="true">
        <div class="grabber"></div>
        <div class="sheet-title">${esc(title)}</div>
        ${text ? `<div class="sheet-note">${esc(text)}</div>` : ''}
        <button class="sheet-item ${danger ? 'danger' : ''}" type="button" data-ok>${esc(ok)}</button>
        <button class="sheet-item" type="button" data-close>${esc(cancel)}</button>
      </div>`;
    root.classList.add('on');
    overlay(true);
    let done = false;
    const close = (ok) => {
      if (done) return;
      done = true;
      overlay(false);
      root.classList.remove('on');
      setTimeout(() => { if (!root.classList.contains('on')) root.innerHTML = ''; }, 320);
      if (ok && onOk) onOk();
      resolve(!!ok);
    };
    root.onclick = (e) => {
      if (e.target.closest('[data-ok]')) { close(true); return; }
      if (e.target.closest('[data-close]')) close(false);
    };
  });
}

/* ---------- 弹幕 / 评论输入弹窗 ---------- */
export function inputSheet({ title = '发一条弹幕', placeholder = '', max = 50, send = '发送' }) {
  const root = $('#sheetRoot');
  return new Promise(resolve => {
    root.innerHTML = `
      <div class="scrim" data-close></div>
      <div class="sheet sheet-input" role="dialog" aria-modal="true">
        <div class="grabber"></div>
        <div class="sheet-title">${esc(title)}</div>
        <div class="dm-input-wrap">
          <input class="dm-input" type="text" maxlength="${max}" placeholder="${esc(placeholder)}" aria-label="${esc(title)}">
        </div>
        <div class="dm-foot">
          <span class="dm-count">0/${max}</span>
          <button class="dm-send" type="button" data-send>${esc(send)}</button>
        </div>
      </div>`;
    root.classList.add('on');
    overlay(true);
    const openedAt = Date.now();
    const input = root.querySelector('.dm-input');
    const counter = root.querySelector('.dm-count');
    let done = false;
    const close = (val) => {
      if (done) return;
      done = true;
      overlay(false);
      root.classList.remove('on');
      setTimeout(() => { if (!root.classList.contains('on')) root.innerHTML = ''; }, 320);
      resolve(val);
    };
    setTimeout(() => input && input.focus(), 120);
    input.addEventListener('input', () => { counter.textContent = `${input.value.length}/${max}`; });
    input.addEventListener('keydown', e => {
      if (e.key === 'Enter') { e.preventDefault(); submit(); }
      if (e.key === 'Escape') close(null);
    });
    const submit = () => {
      const v = input.value.trim();
      if (!v) { toast('说点什么再发吧'); return; }
      close(v);
    };
    root.onclick = (e) => {
      if (e.target.closest('[data-send]')) { submit(); return; }
      if (e.target.closest('[data-close]') && Date.now() - openedAt > 300) close(null);
    };
  });
}
