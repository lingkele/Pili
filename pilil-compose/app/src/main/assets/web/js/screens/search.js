/* 04 搜索 · 真实搜索 */
import { api } from '../api.js';
import { $, esc, confirmSheet, toast, stagger } from '../ui.js';
import { store } from '../store.js';
import { nav } from '../nav.js';
import { icon } from '../icons.js';

const HOT = ['机械臂', '关东煮', '芙莉莲', '城市夜行', '海钓', '义乌 七天', '手搓咖啡机', '秦岭 纪录片'];
let query = '';
let results = [];
let loading = false;
let error = '';
let timer = null;
let seq = 0;
let page = 1;
let numPages = 1;
let totalResults = 0;
let loadingMore = false;

function syncNative() {
  try { window.PiliL?.setSearchField?.(query, false); } catch (e) {}
}

export function renderSearch(focus) {
  const input = $('#searchInput');
  input.value = query;
  paint();
  syncNative();
  if (focus) setTimeout(() => {
    input.focus();
    const n = input.value.length;
    input.setSelectionRange(n, n);
  }, 80);
}

export function setSearchQuery(q) {
  query = q;
  const input = $('#searchInput');
  if (input) input.value = q;
  syncNative();
  run(true);
}

function paint() {
  const body = $('#searchBody');
  const q = query.trim();
  if (!q) {
    results = [];
    paintHistory(body);
    return;
  }
  if (loading && !results.length) {
    body.innerHTML = `<div class="search-count">正在搜索「${esc(q)}」…</div>` + skeleton();
    return;
  }
  if (error) {
    body.innerHTML = `
      <div class="search-empty">
        <span class="ico">${icon('search')}</span>
        <p>${esc(error)}</p>
        <button class="ghost-btn" type="button" data-retry>重试</button>
      </div>`;
    return;
  }
  body.innerHTML = `
    <div class="search-count">${results.length ? `找到 ${totalResults >= results.length ? totalResults : results.length} 个结果` : ''}</div>
    ${results.length ? results.map(resultRow).join('') : emptyResult(q)}
    ${results.length && page < numPages
      ? `<button class="more-btn" type="button" data-more>${loadingMore ? '正在加载…' : '加载更多'}</button>`
      : ''}`;
  stagger(body, '.result-row');
}

function paintHistory(body) {
  const hist = store.state.searchHistory;
  body.innerHTML = `
    <div class="search-hist">
      <div class="sec-head">
        <span class="sec-label">搜索历史</span>
        <button class="ghost-btn" type="button" data-act="clear-hist" aria-label="清空搜索历史">${icon('trash')}</button>
      </div>
      ${hist.length
        ? `<div class="chips">${hist.map(h => `<button class="chip" type="button" data-hist="${esc(h)}">${esc(h)}</button>`).join('')}</div>`
        : '<div class="search-hist-empty">暂无搜索历史</div>'}
    </div>
    <div class="search-hot">
      <div class="sec-label">大家都在搜</div>
      <div class="chips wrap">${HOT.map(h => `<button class="chip" type="button" data-try="${esc(h)}">${esc(h)}</button>`).join('')}</div>
    </div>
    <div class="search-empty">
      <span class="ico">${icon('search')}</span>
      <p>输入关键词开始搜索</p>
    </div>`;
}

function skeleton() {
  return Array.from({ length: 6 }, () => `
    <div class="result-row sk">
      <div class="cover"></div>
      <div class="result-main"><div class="sk-line w90"></div><div class="sk-line w50"></div></div>
    </div>`).join('');
}

function emptyResult(q) {
  return `
    <div class="search-empty">
      <span class="ico">${icon('search')}</span>
      <p>没有找到「${esc(q)}」相关内容</p>
      <div class="chips chips-center">${HOT.slice(0, 4).map(h => `<button class="chip" type="button" data-try="${esc(h)}">${esc(h)}</button>`).join('')}</div>
    </div>`;
}

function resultRow(v) {
  return `
    <button class="result-row" type="button" data-vid="${esc(v.bvid)}">
      <div class="cover">
        <img class="vcover-img" src="${esc(v.cover)}" alt="" loading="lazy" decoding="async">
        <span class="dur">${esc(v.dur)}</span>
      </div>
      <div class="result-main">
        <div class="result-title">${esc(v.title)}</div>
        <div class="result-meta">${esc(v.up)}${v.views ? ' · ' + esc(v.views) : ''}</div>
      </div>
    </button>`;
}

async function searchWithRetry(q) {
  // B 站搜索偶发返回空列表或 412（风控）：空结果/报错都退避重试，最多 3 次
  let lastErr;
  for (let i = 0; i < 3; i++) {
    try {
      const r = await api.search(q);
      if ((r.items || []).length) return r;
      if (i === 2) return r;
    } catch (e) {
      lastErr = e;
    }
    await new Promise(res => setTimeout(res, 700 + i * 500));
  }
  if (lastErr) throw lastErr;
  return { items: [] };
}

async function run(immediate = false) {
  clearTimeout(timer);
  const q = query.trim();
  if (!q) { results = []; error = ''; loading = false; paint(); return; }
  const go = async () => {
    const my = ++seq;
    loading = true;
    loadingMore = false;
    page = 1;
    error = '';
    paint();
    try {
      const res = await searchWithRetry(q);
      if (my !== seq) return;
      results = (res.items || []).filter(v => v.bvid);
      numPages = res.numPages || 1;
      totalResults = res.numResults || results.length;
      store.rememberSearch(q);
    } catch (e) {
      if (my !== seq) return;
      error = e.message || '搜索失败，请稍后再试';
      results = [];
    } finally {
      if (my === seq) { loading = false; paint(); }
    }
  };
  if (immediate) return go();
  timer = setTimeout(go, 420);
}

async function loadMore() {
  const q = query.trim();
  if (!q || loadingMore || page >= numPages) return;
  const my = seq;
  loadingMore = true;
  paint();
  try {
    const res = await api.search(q, page + 1);
    if (my !== seq) return;
    const seen = new Set(results.map(v => v.bvid));
    results = results.concat((res.items || []).filter(v => v.bvid && !seen.has(v.bvid)));
    page += 1;
    numPages = res.numPages || numPages;
  } catch (e) {
    toast('加载更多失败，稍后再试');
  } finally {
    if (my === seq) { loadingMore = false; paint(); }
  }
}

export function bindSearch() {
  const input = $('#searchInput');
  const form = $('#searchForm');
  if (form) form.addEventListener('submit', e => e.preventDefault());
  // Compose 玻璃搜索框通过这两个钩子驱动 Web 搜索逻辑（不回传原生，避免回环）
  window.__piliSearchInput = q => {
    query = q || '';
    if (input) input.value = query;
    if (!query.trim()) { results = []; error = ''; loading = false; clearTimeout(timer); paint(); return; }
    run();
  };
  window.__piliSearchSubmit = q => {
    query = (q || '').trim();
    if (input) input.value = query;
    if (query) { store.rememberSearch(query); run(true); }
    syncNative();
  };
  input.addEventListener('input', () => {
    query = input.value;
    syncNative();
    if (!query.trim()) { results = []; error = ''; paint(); return; }
    run();
  });
  input.addEventListener('keydown', e => {
    if (e.key === 'Enter') {
      e.preventDefault();
      query = input.value.trim();
      if (query) { store.rememberSearch(query); run(true); }
      syncNative();
      input.blur();
    }
  });
  $('#searchCancel').addEventListener('click', () => {
    query = '';
    results = [];
    error = '';
    input.value = '';
    syncNative();
    input.blur();
    nav.back();
  });
  $('#searchBody').addEventListener('click', e => {
    const tryEl = e.target.closest('[data-try]');
    if (tryEl) {
      query = tryEl.dataset.try;
      input.value = query;
      syncNative();
      run(true);
      return;
    }
    const hist = e.target.closest('[data-hist]');
    if (hist) {
      query = hist.dataset.hist;
      input.value = query;
      syncNative();
      run(true);
      input.blur();
      return;
    }
    if (e.target.closest('[data-retry]')) { run(true); return; }
    if (e.target.closest('[data-more]')) { loadMore(); return; }
    const clear = e.target.closest('[data-act="clear-hist"]');
    if (clear) {
      confirmSheet({ title: '清空搜索历史？', text: '清空后无法恢复。', confirm: '清空' }).then(ok => {
        if (ok) { store.clearSearch(); paint(); toast('已清空搜索历史'); }
      });
      return;
    }
    const v = e.target.closest('[data-vid]');
    if (v) nav.openVideo(v.dataset.vid);
  });
  $('#searchBody').addEventListener('error', e => {
    const img = e.target;
    if (img && img.classList.contains('vcover-img')) img.closest('.cover').classList.add('noimg');
  }, true);
}