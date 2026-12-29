/* 05 我的 · 登录态 */
import { PROFILE } from '../data.js';
import { api, fmtClock } from '../api.js';
import { $, esc, toast, sheet } from '../ui.js';
import { nav } from '../nav.js';
import { icon } from '../icons.js';
import { store } from '../store.js';

let me = null;
let inflight = null;

export async function renderMe() {
  paint();
  await loadMe();
}

/* 登录完成、切换账号后强制刷新（也会排队，不会被 in-flight 的游客请求吞掉） */
export function refreshMe() {
  return loadMe(true);
}

/* force 请求不会在 in-flight 时被丢掉：排到当前请求之后再拉一次，
   否则登录回包恰好撞上页面切换的 /api/me 时，会把游客态当成「没登录上」 */
function loadMe(force = false) {
  if (inflight) {
    if (!force) return inflight;
    return inflight.then(() => loadMe(true));
  }
  const p = (async () => {
    try {
      me = await api.me(force);
    } catch (e) {
      me = { login: false, error: e.message };
    }
    paint();
  })();
  inflight = p;
  p.then(() => { if (inflight === p) inflight = null; },
         () => { if (inflight === p) inflight = null; });
  return p;
}

function guestHead() {
  return `
    <div class="me-head">
      <span class="me-avatar" style="background:linear-gradient(150deg,#9AA3AE,#6F7A86)">
        <span class="me-guest-ico">${icon('user')}</span>
      </span>
      <div class="me-info">
        <h2 class="me-name">还没有登录</h2>
        <p class="me-bio">登录后可同步关注、收藏与观看进度</p>
      </div>
      <button class="me-edit" type="button" data-act="login">登录</button>
    </div>
    <div class="me-login-card">
      <div>
        <b>扫码登录</b>
        <p>用哔哩哔哩手机客户端扫一扫，安全快捷</p>
      </div>
      <button class="pink-btn" type="button" data-act="login">去登录</button>
    </div>`;
}

function userHead(u) {
  const face = u.face || '';
  return `
    <div class="me-head">
      <span class="me-avatar">
        <img class="me-face" src="${esc(face)}" alt="" referrerpolicy="no-referrer">
        <i class="me-lv">LV${esc(u.level || 0)}</i>
      </span>
      <div class="me-info">
        <h2 class="me-name">${esc(u.uname || '')}</h2>
        <p class="me-bio">${u.vip ? '大会员 · ' : ''}${esc(u.mid ? 'UID ' + u.mid : '')}</p>
      </div>
      <button class="me-edit" type="button" data-act="logout">退出</button>
    </div>`;
}

function bigNum(v) {
  if (v === null || v === undefined || v === '') return '—';
  const raw = String(v);
  const m = raw.match(/^([\d.]+)(万|亿)$/);
  if (m) return `${esc(m[1])}<i>${m[2]}</i>`;
  return esc(raw);
}

function paint() {
  const host = $('#meBody');
  if (!host) return;
  const logged = me && me.login;
  const recent = store.recent();
  const hist = recent.length
    ? recent.map(h => {
        const pct = h.pos ? Math.min(100, Math.round((h.pos / 600) * 100)) : 0;
        return `
          <button class="hist-row" type="button" data-vid="${esc(h.id)}">
            <span class="hist-cover">
              ${h.cover ? `<img class="vcover-img" src="${esc(h.cover)}" alt="" loading="lazy">` : ''}
              ${pct > 0 && pct < 100 ? `<i class="hist-progress" style="width:${Math.max(10, pct)}%"></i>` : ''}
            </span>
            <span class="hist-main">
              <span class="hist-title">${esc(h.title)}</span>
              <span class="hist-meta">${h.pos ? '看到 ' + fmtClock(h.pos) : '刚刚看过'}${h.up ? ' · ' + esc(h.up) : ''}</span>
            </span>
          </button>`;
      }).join('')
    : `<p class="me-empty">播放过的视频会出现在这里</p>`;

  host.innerHTML = `
    <div class="me-card">
      ${logged ? userHead(me) : guestHead()}

      <div class="me-stats">
        <div class="me-stat"><b>${logged ? bigNum(me.following) : '—'}</b><span>关注</span></div>
        <div class="me-stat"><b>${logged ? bigNum(me.fans) : '—'}</b><span>粉丝</span></div>
        <div class="me-stat"><b data-like-stat>${logged ? '…' : '—'}</b><span>获赞</span></div>
      </div>
    </div>

    <p class="me-cap">常用功能</p>
    <div class="me-grid">
      <button class="me-cell" type="button" data-act="history"><span class="me-tile">${icon('history')}</span><span>历史</span></button>
      <button class="me-cell" type="button" data-act="fav"><span class="me-tile">${icon('star')}</span><span>收藏</span></button>
      <button class="me-cell" type="button" data-act="download"><span class="me-tile">${icon('download')}</span><span>下载</span></button>
      <button class="me-cell" type="button" data-act="later"><span class="me-tile">${icon('bookmark')}</span><span>稍后看</span></button>
    </div>

    <div class="sec-head me-sec">
      <span class="sec-label">最近观看</span>
      ${recent.length ? '<button class="sec-more" type="button" data-act="clear-recent">清空</button>' : ''}
    </div>
    <div class="hist">${hist}</div>

    <div class="me-rows">
      <button class="srow" type="button" data-act="favs"><span class="srow-ico">${icon('folder')}</span><span class="srow-label">我的收藏夹</span><span class="srow-value">${logged ? '已同步' : '登录后可见'}</span><span class="chev">›</span></button>
      <button class="srow" type="button" data-act="following"><span class="srow-ico">${icon('heart')}</span><span class="srow-label">关注的人</span><span class="srow-value">${logged ? bigNum(me.following) : '未登录'}</span><span class="chev">›</span></button>
      <button class="srow" type="button" data-act="settings"><span class="srow-ico">${icon('tune')}</span><span class="srow-label">设置</span><span class="srow-value">播放、弹幕、外观</span><span class="chev">›</span></button>
    </div>`;

  host.querySelectorAll('[data-vid]').forEach(el => el.addEventListener('click', () => nav.openVideo(el.dataset.vid)));
  host.querySelectorAll('.vcover-img').forEach(img => {
    img.addEventListener('error', () => img.closest('.hist-cover')?.classList.add('noimg'));
  });

  if (logged && me.mid) {
    api.upstat(me.mid).then(r => {
      const el = host.querySelector('[data-like-stat]');
      if (el) el.innerHTML = bigNum(r.likes);
    }).catch(() => {
      const el = host.querySelector('[data-like-stat]');
      if (el) el.innerHTML = '—';
    });
  }
}

export function bindMe() {
  /* 齿轮按钮在 meBody 之外（页头浮层），所以监听整屏 */
  $('#s-me').addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const a = b.dataset.act;
    if (a === 'login') return openLogin();
    if (a === 'logout') {
      api.logout().then(() => {
        me = { login: false };
        paint();
        import('./feed.js').then(m => m.onLoggedIn()).catch(() => {});
        toast('已退出登录');
      });
      return;
    }
    if (a === 'settings') return nav.openSettings();
    if (a === 'clear-recent') {
      store.clearRecent();
      paint();
      toast('已清空最近观看');
      return;
    }
    if (a === 'history' || a === 'history-all') {
      if (!store.recent().length) toast('还没有观看记录');
      return;
    }
    if (!me || !me.login) return openLogin();
    const tips = {
      fav: '收藏夹', favs: '收藏夹', download: '下载管理', later: '稍后再看',
      following: '关注列表', edit: '编辑资料',
    };
    if (tips[a]) toast(tips[a] + '：与 B 站账号同步的能力还在开发中');
  });
}

/* ---------- 扫码登录 ---------- */
let pollTimer = null;

export async function openLogin() {
  let qr;
  try {
    qr = await api.loginQr();
  } catch (e) {
    toast('二维码获取失败：' + e.message);
    return;
  }
  const host = document.createElement('div');
  host.className = 'login-scrim';
  host.innerHTML = `
    <div class="login-sheet" role="dialog" aria-label="扫码登录">
      <h3 class="login-title">扫码登录</h3>
      <p class="login-sub">打开哔哩哔哩 App → 我的 → 扫一扫</p>
      <div class="qr-box"><canvas class="qr-canvas" width="440" height="440"></canvas></div>
      <p class="login-state" data-state>二维码已生成，等待扫码…</p>
      <button class="sheet-cancel" type="button" data-close>取消</button>
    </div>`;
  document.body.appendChild(host);
  // 页面被切到后台时 rAF 不触发，补一个定时器兜底，保证弹窗一定会显示
  const reveal = () => host.classList.add('on');
  requestAnimationFrame(reveal);
  setTimeout(reveal, 60);

  const canvas = host.querySelector('.qr-canvas');
  drawQr(canvas, qr.url);

  const stateEl = host.querySelector('[data-state]');
  const close = () => {
    clearInterval(pollTimer);
    pollTimer = null;
    host.classList.remove('on');
    setTimeout(() => host.remove(), 320);
  };
  host.addEventListener('click', e => {
    if (e.target === host || e.target.closest('[data-close]')) close();
  });

  let expired = false;
  let retried = false;
  const regen = (msg) => {
    if (retried) return;
    retried = true;
    stateEl.textContent = msg;
    stateEl.classList.add('bad');
    setTimeout(() => { close(); openLogin(); }, 1000);
  };
  clearInterval(pollTimer);
  pollTimer = setInterval(async () => {
    if (expired) return;
    try {
      const r = await api.loginPoll(qr.key);
      if (r.code === 0 && r.login !== false) {
        clearInterval(pollTimer);
        pollTimer = null;
        expired = true;
        stateEl.textContent = '登录成功，正在同步…';
        stateEl.classList.add('ok');
        let ok = false;
        for (let i = 0; i < 4 && !ok; i++) {
          await loadMe(true);
          ok = !!(me && me.login);
          if (!ok) await new Promise(r => setTimeout(r, 700));
        }
        if (!ok && me && !me.error) {
          regen('登录成功但会话未保存，正在重试…');
          return;
        }
        import('./feed.js').then(m => m.onLoggedIn()).catch(() => {});
        setTimeout(() => { close(); toast('登录成功'); }, 700);
      } else if (r.code === 0) {
        expired = true;
        clearInterval(pollTimer);
        regen('登录未保存，正在重新生成二维码…');
      } else if (r.code === 86090) {
        stateEl.textContent = '已扫码，请在手机上确认登录';
        stateEl.classList.add('scanned');
      } else if (r.code === 86038) {
        expired = true;
        clearInterval(pollTimer);
        regen('二维码已过期，正在重新生成…');
      }
    } catch (e) {
      /* 单次轮询失败不打断 */
    }
  }, 2000);
}

function drawQr(canvas, text) {
  const ctx = canvas.getContext('2d');
  const qr = window.qrcode(0, 'M');
  qr.addData(text);
  qr.make();
  const n = qr.getModuleCount();
  const size = canvas.width;
  const pad = 18;
  const cell = (size - pad * 2) / n;
  ctx.fillStyle = '#fff';
  ctx.fillRect(0, 0, size, size);
  ctx.fillStyle = '#111';
  for (let r = 0; r < n; r++) {
    for (let c = 0; c < n; c++) {
      if (qr.isDark(r, c)) ctx.fillRect(pad + c * cell, pad + r * cell, Math.ceil(cell), Math.ceil(cell));
    }
  }
}