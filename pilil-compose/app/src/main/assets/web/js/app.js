/* PiliL · 应用外壳：路由、启动、全局交互 */
import { $, $$, toast, inputSheet, mountStatusBars, mountTabBars, setTab, initMotion } from './ui.js';

import { hydrateIcons, icon } from './icons.js';
import { store } from './store.js';
import { applyTheme } from './theme.js';
import { initNativeStatusBar } from './native.js';
import { nav } from './nav.js';

import { renderHome, refreshHome } from './screens/home.js';
import { renderPlayer, startDanmaku, stopDanmaku, updateDanmakuEnabled, seedDanmaku, exitFull } from './screens/player.js';
import { renderFeed, bindFeed } from './screens/feed.js';
import { renderSearch, bindSearch, setSearchQuery } from './screens/search.js';
import { renderMe, bindMe } from './screens/me.js';
import { renderSettings, bindSettings } from './screens/settings.js';

const BASE = ['home', 'feed', 'me'];
const SCREEN = { video: 'player' };

let current = 'home';
const rendered = new Set();
/* 自己的前进栈：返回箭头不必等 WebView 的 history 回放，也不怕直接深链进场 */
const routeStack = ['#/home'];

function screenOf(name) { return SCREEN[name] || name; }

function parse() {
  const raw = (location.hash || '#/home').replace(/^#\/?/, '');
  const [path, hashQuery = ''] = raw.split('?');
  const [name, arg] = path.split('/');
  const query = new URLSearchParams(hashQuery);
  for (const [k, v] of new URLSearchParams(location.search)) if (!query.has(k)) query.set(k, v);
  return { name: name || 'home', arg, query };
}

function go(hash) {
  if (location.hash === hash) { apply(); return; }
  location.hash = hash;
}

/* ---------- 底栏交互（对齐 bdFun 的 MainShellNavigation） ---------- */
const SCROLL_OF = {
  home: '#homeScroll', feed: '#feedScroll', me: '#meScroll',
  search: '#searchScroll', settings: '#settingsScroll',
};

function haptic(ms) {
  try { if (navigator.vibrate) navigator.vibrate(ms); } catch (e) { /* 部分 WebView 不支持 */ }
}

function scrollOf(key) { return $(SCROLL_OF[key] || SCROLL_OF.home); }

/* 再次点击当前 tab：默认刷新（bdFun 的 tabClickRefresh 默认开）；关掉后只在顶部刷新，否则回顶 */
function reselectTab(key) {
  haptic(8);
  const sc = scrollOf(key);
  const atTop = !sc || sc.scrollTop < 8;
  const always = store.state.settings.tabClickRefresh;
  if (atTop || always) {
    if (key === 'home') { refreshHome(); return; }
    if (key === 'feed') { const s = $('#feedScroll'); if (s) s.scrollTop = 0; renderFeed(true); return; }
    if (key === 'me') { const s = $('#meScroll'); if (s) s.scrollTop = 0; renderMe(); return; }
  }
  if (sc) sc.scrollTo({ top: 0, behavior: 'smooth' });
}

function clockOf(sec) {
  const s = Math.max(0, Math.round(Number(sec) || 0));
  return String(Math.floor(s / 60)).padStart(2, '0') + ':' + String(s % 60).padStart(2, '0');
}

/* ---------- 渲染 ---------- */
function ensure(name) {
  const id = screenOf(name);
  if (id === 'settings') { renderSettings(); if (!rendered.has(id)) { bindSettings(); rendered.add(id); } return; }
  if (rendered.has(id)) {
    if (id === 'feed') renderFeed();
    if (id === 'me') renderMe();
    if (id === 'search') renderSearch(true);
    return;
  }
  if (id === 'home') renderHome();
  if (id === 'feed') { renderFeed(); bindFeed(); }
  if (id === 'me') { renderMe(); bindMe(); }
  if (id === 'search') { renderSearch(true); bindSearch(); }
  rendered.add(id);
}

function apply() {
  const { name, arg, query } = parse();
  const id = screenOf(name);

  exitFull();

  if (current === 'player' && id !== 'player') {
    stopDanmaku();
    const v = $('#video');
    if (v) { store.setPosition(v.dataset.vid || 'v-yn', v.currentTime); v.pause(); }
  }
  if (current === 'search' && id !== 'search') resetSearchInput();

  let target = id;
  if (!BASE.includes(id) && !['player', 'search', 'settings'].includes(id)) target = 'home';

  if (target === 'player') {
    const vid = arg && arg !== 'video' ? arg : 'v-yn';
    renderPlayer(vid);
    store.state.lastVideo = vid;
    store.save();
    startDanmaku();
    const v = $('#video');
    if (v) {
      const wantStill = query.has('still');
      const at0 = Number(query.get('at'));
      if (!wantStill) {
        const p = v.play();
        if (p && p.catch) p.catch(() => {});
      } else {
        const freeze = () => {
          if (v.dataset.stillDone) return;
          v.dataset.stillDone = '1';
          v.pause();
          const at = Number.isFinite(at0) && at0 > 0 ? at0 : 16;
          const cur = document.querySelector('#tCur');
          const bar = document.querySelector('#pBar');
          const total = v.duration || 2326;
          if (cur) cur.textContent = clockOf(at);
          if (bar) bar.style.width = `${(at / total) * 100}%`;
          seedDanmaku();
        };
        if (v.readyState >= 1) freeze();
        v.addEventListener('loadedmetadata', freeze, { once: true });
        setTimeout(freeze, 1400);
      }
    }
  } else {
    ensure(target);
  }

  const changed = target !== current;
  $$('.screen').forEach(el => {
    const on = el.dataset.screen === target;
    el.classList.toggle('on', on);
    /* 切屏时轻推一下，别硬切；同一屏重复导航不重放 */
    if (on && changed) {
      el.classList.remove('enter');
      void el.offsetWidth;
      el.classList.add('enter');
    }
  });
  setTab(BASE.includes(target) ? target : 'home');
  current = target;
  document.body.dataset.screen = target;
  if (window.__piliToTop) window.__piliToTop();
  const here = location.hash || '#/home';
  if (routeStack[routeStack.length - 1] !== here) {
    routeStack.push(here);
    if (routeStack.length > 50) routeStack.shift();
  }
  window.scrollTo(0, 0);
}

/* ---------- 路由句柄 ---------- */
nav.go = go;
nav.goTab = key => go('#/' + (BASE.includes(key) ? key : 'home'));
nav.back = () => {
  let prev = '#/home';
  if (routeStack.length > 1) {
    routeStack.pop();
    prev = routeStack[routeStack.length - 1];
  }
  if ((location.hash || '#/home') === prev) { apply(); return; }
  try { history.replaceState(null, '', prev); } catch (e) { location.hash = prev; }
  apply();
};
nav.openVideo = vid => go('#/video/' + vid);
nav.openSearch = () => go('#/search');
nav.openSettings = () => go('#/settings');
nav.home = () => go('#/home');

/* 给原生返回键调用：先收弹层、再退全屏、再走应用内返回；返回 false 表示交给系统（退出应用） */
window.__piliBack = () => {
  const loginScrim = document.querySelector('.login-scrim');
  if (loginScrim) {
    const closeBtn = loginScrim.querySelector('[data-close]');
    if (closeBtn) closeBtn.click();
    return true;
  }
  const scrim = $('#sheetRoot.on .scrim');
  if (scrim) { scrim.click(); return true; }
  if (document.querySelector('.pstage.stage-full')) { exitFull(); return true; }
  if (routeStack.length > 1) { nav.back(); return true; }
  return false;
};

function resetSearchInput() {
  const input = $('#searchInput');
  if (input) { input.value = ''; input.classList.remove('prefill'); }
  setSearchQuery('');
}

/* ---------- 全局交互 ---------- */
/* 回到顶部按钮：滚动过一屏多才出现，位置在悬浮底栏上方（bdFun 的 ScrollTop） */
function mountToTop() {
  const btn = document.createElement('button');
  btn.className = 'to-top';
  btn.type = 'button';
  btn.setAttribute('aria-label', '回到顶部');
  btn.innerHTML = `<span class="ico">${icon('up')}</span>`;
  btn.addEventListener('click', () => {
    const sc = scrollOf(current);
    if (sc) sc.scrollTo({ top: 0, behavior: 'smooth' });
  });
  document.body.appendChild(btn);

  let ticking = false;
  const paint = () => {
    ticking = false;
    const sc = scrollOf(current);
    const on = !!sc && sc.scrollTop > Math.min(600, (sc.clientHeight || 640) * 0.9);
    btn.classList.toggle('on', on && current !== 'player');
  };
  document.addEventListener('scroll', e => {
    if (e.target && e.target.classList && e.target.classList.contains('scroll')) {
      if (ticking) return;
      ticking = true;
      requestAnimationFrame(paint);
    }
  }, true);
  window.addEventListener('resize', paint);
  window.__piliToTop = paint;
}

/* 左右滑动在 首页 / 动态 / 我的 之间切换（bdFun 的 HorizontalPager） */
function bindTabSwipe() {
  let sx = 0, sy = 0;
  let tracking = false, horizontal = false;
  const blocked = t => !!(t.closest && t.closest('input, textarea, .seg, #homeTabs, #feedPills, .chips, #pstage, #playerScroll, .sheet, .scrim, .tabbar'));

  document.addEventListener('touchstart', e => {
    tracking = false;
    if (!store.state.settings.swipePages) return;
    if (e.touches.length !== 1) return;
    if (blocked(e.target)) return;
    sx = e.touches[0].clientX;
    sy = e.touches[0].clientY;
    tracking = true;
    horizontal = false;
  }, { passive: true });

  document.addEventListener('touchmove', e => {
    if (!tracking) return;
    const dx = e.touches[0].clientX - sx;
    const dy = e.touches[0].clientY - sy;
    if (!horizontal && Math.abs(dx) > 16 && Math.abs(dx) > Math.abs(dy) * 1.4) horizontal = true;
  }, { passive: true });

  document.addEventListener('touchend', e => {
    if (!tracking) return;
    tracking = false;
    if (!horizontal) return;
    const t = e.changedTouches[0];
    if (!t) return;
    const dx = t.clientX - sx;
    const dy = t.clientY - sy;
    if (Math.abs(dx) < 64 || Math.abs(dx) < Math.abs(dy) * 1.2) return;
    const i = BASE.indexOf(current);
    if (i < 0) return;
    const next = dx < 0 ? BASE[i + 1] : BASE[i - 1];
    if (!next) return;
    haptic(6);
    nav.goTab(next);
  }, { passive: true });
}

function bindGlobal() {
  document.addEventListener('click', e => {
    const tab = e.target.closest('[data-tab]');
    if (tab) {
      const key = tab.dataset.tab;
      if (key === current) reselectTab(key);
      else nav.goTab(key);
      return;
    }

    const back = e.target.closest('[data-back]');
    if (back) { nav.back(); return; }

    const navAttr = e.target.closest('[data-nav]');
    if (navAttr) {
      const to = navAttr.dataset.nav;
      if (to === 'search') nav.openSearch();
      else if (to === 'me') nav.goTab('me');
      else if (to === 'home') nav.goTab('home');
      return;
    }

    const compose = e.target.closest('[data-act="compose"]');
    if (compose) {
      inputSheet({ title: '发布动态', placeholder: '分享此刻的想法…', max: 300, send: '发布' }).then(text => {
        if (!text) return;
        toast('动态已发布');
      });
    }
  });

  document.addEventListener('keydown', e => {
    if (e.key !== 'Escape') return;
    if (document.querySelector('.pstage.stage-full')) { exitFull(); return; }
    if (!$('#sheetRoot .sheet')) nav.back();
  });

  // 切到后台/锁屏时暂停视频，避免声音继续播
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
      const v = $('#video');
      if (v && !v.paused) v.pause();
    }
  });

  window.addEventListener('hashchange', apply);
}

/* ---------- 启动 ---------- */
function boot() {
  applyTheme();
  hydrateIcons();
  if (!initNativeStatusBar()) mountStatusBars();
  mountTabBars();
  initMotion();
  bindTabSwipe();
  mountToTop();
  bindGlobal();
  apply();
  updateDanmakuEnabled();

  if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
    navigator.serviceWorker.register('./sw.js').catch(() => {});
  }
}

if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
else boot();
