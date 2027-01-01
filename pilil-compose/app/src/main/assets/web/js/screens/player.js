/* 02 播放 · 真实视频与老演示片兼容 */
import { FEATURED, RELATED, COMMENTS, DANMAKU } from '../data.js';
import { avatarStyle, coverArt } from '../art.js';
import { $, esc, fmtNum, toast, sheet, inputSheet, bump, stagger } from '../ui.js';
import { store } from '../store.js';
import { nav } from '../nav.js';
import { api, fmtCount, fmtDate, fmtClock } from '../api.js';
import { icon } from '../icons.js';

let data = null;
let ptab = 'intro';
let dmTimer = null;
let dmAnims = [];
let dmIndex = 0;
let lastSaved = 0;
let bound = false;

const SPEEDS = [1, 1.25, 1.5, 2, 0.75];

const ICONS = {
  thumbup: icon('thumbup'),
  thumbdown: icon('thumbdown'),
  coin: icon('coin'),
  star: icon('star'),
  download: icon('download'),
  clock: icon('clock'),
  share: icon('share'),
  comment: icon('comment'),
  play: icon('play'),
};

function isFeatured(id) { return id === 'v-yn'; }

function counts(d) {
  return {
    liked: store.has('liked', d.id),
    disliked: store.has('disliked', d.id),
    coined: store.has('coined', d.id),
    faved: store.has('faved', d.id),
  };
}

function actionRow(d) {
  const s = counts(d);
  return `
    <div class="p-actions">
      <button class="pact ${s.liked ? 'on' : ''}" data-act="like" type="button">
        <span class="ico">${ICONS.thumbup}</span><span data-like>${fmtNum(d.likes + (s.liked ? 1 : 0))}</span>
      </button>
      <button class="pact ${s.disliked ? 'on' : ''}" data-act="dislike" type="button">
        <span class="ico">${ICONS.thumbdown}</span><span>点踩</span>
      </button>
      <button class="pact ${s.coined ? 'on' : ''}" data-act="coin" type="button">
        <span class="ico">${ICONS.coin}</span><span data-coin>${fmtNum(d.coins + (s.coined ? 1 : 0))}</span>
      </button>
      <button class="pact ${s.faved ? 'on' : ''}" data-act="fav" type="button">
        <span class="ico">${ICONS.star}</span><span data-fav>${fmtNum(d.favs + (s.faved ? 1 : 0))}</span>
      </button>
      <button class="pact" data-act="cache" type="button">
        <span class="ico">${ICONS.download}</span><span>缓存</span>
      </button>
      <button class="pact" data-act="later" type="button">
        <span class="ico">${ICONS.clock}</span><span>再看</span>
      </button>
      <button class="pact" data-act="share" type="button">
        <span class="ico">${ICONS.share}</span><span>${fmtNum(d.shares)}</span>
      </button>
    </div>`;
}

function authorRow(d) {
  const followed = store.has('followed', d.up);
  const ch = d.upCh || (d.up || '?').slice(0, 1);
  const meta = [d.fans, d.videos].filter(Boolean).join(' · ') || (d.mid ? 'UID ' + d.mid : '');
  const face = d.face
    ? `<img class="pa-face" src="${esc(d.face)}" alt="" referrerpolicy="no-referrer">`
    : esc(ch.slice(0, 1));
  return `
    <div class="p-author">
      <span class="avatar ${d.face ? 'has-face' : ''}" style="${avatarStyle(ch)}">${face}</span>
      <div class="pa-main">
        <div class="pa-name">${esc(d.up || '佚名 UP 主')}</div>
        <div class="pa-meta">${esc(meta)}</div>
      </div>
      <button class="follow ${followed ? 'on' : ''}" type="button" data-act="follow">${followed ? '已关注' : '关注'}</button>
    </div>`;
}

function metaRow(d) {
  return `
    <div class="p-meta">
      <span class="mic"><span class="ico">${ICONS.play}</span>${esc(d.views)}</span>
      <span class="mic"><span class="ico">${ICONS.comment}</span>${esc(String(d.danmaku || ''))}</span>
      <span>${esc(d.date || '')}</span>
    </div>`;
}

function relatedOf() {
  if (!data) return [];
  if (data.related && data.related.length) return data.related;
  if (isFeatured(data.id)) return (FEATURED.related || []).map(id => RELATED[id]).filter(Boolean);
  return [];
}

function relatedRow(v) {
  /* 演示片数据里 cover 是配色 key（sage/sand…），真实接口给的是完整图片地址 */
  const isUrl = v.cover && /[./]/.test(v.cover);
  const src = v.cover ? (isUrl ? v.cover : coverArt(v.cover, (v.id || '').length + 1)) : '';
  const cover = src
    ? `<img class="vcover-img" src="${esc(src)}" alt="" loading="lazy" decoding="async">`
    : '';
  return `
    <button class="rel-row" type="button" data-vid="${esc(v.id)}">
      <div class="cover">${cover}<span class="dur">${esc(v.dur)}</span></div>
      <div class="rel-main">
        <div class="rel-title">${esc(v.title)}</div>
        <div class="rel-meta">${esc(v.date || '')}${v.up ? ' · ' + esc(v.up) : ''}</div>
        <div class="rel-stat">
          <span><span class="ico">${ICONS.play}</span>${esc(v.views || '')}</span>
          <span><span class="ico">${ICONS.comment}</span>${esc(String(v.danmaku || ''))}</span>
        </div>
      </div>
      <span class="rel-more"><span class="ico">${icon('vmore')}</span></span>
    </button>`;
}

function introHTML(d) {
  const rel = relatedOf();
  return `
    <div class="desc">${esc(d.desc || '')}</div>
    <div class="sec-label">相关推荐</div>
    <div class="rel">${rel.map(relatedRow).join('') || '<p class="rel-empty">暂时没有相关推荐</p>'}</div>`;
}

/* ---------- 评论区 ---------- */
let cmtSort = 'hot';
// 楼中楼展开状态：id → { page, loading, items, end }
let cmtExpanded = new Map();
let localComments = [];
let cmtBase = 0;
let cmtNext = '';
let cmtLimited = false;
let cmtIsEnd = true;
let cmtLoadingMore = false;

const heartSVG = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M20.8 5.6a5.1 5.1 0 0 0-7.2 0L12 7.2l-1.6-1.6a5.1 5.1 0 0 0-7.2 7.2L12 21.6l8.8-8.8a5.1 5.1 0 0 0 0-7.2z"/></svg>';

function cmtTotal() { return cmtBase + localComments.length; }

function cmtKey(c) { return (data ? data.id : 'v') + '#' + c.id; }

function commentData() {
  const base = (data.commentsList || COMMENTS).map(c => ({
    ...c,
    replies: (c.replies || []).slice(),
    cid: data.id + '#' + c.id,
  }));
  const all = [...localComments.map(c => ({ ...c, cid: data.id + '#' + c.id })), ...base];
  if (cmtSort === 'hot') all.sort((a, b) => (b.likes || 0) - (a.likes || 0));
  return all;
}

const upTag = '<i class="cmt-up">UP</i>';

function faceSpan(name, face, ch) {
  if (face) {
    return `<span class="avatar has-face"><img class="pa-face" src="${esc(face)}" alt="" referrerpolicy="no-referrer"></span>`;
  }
  const g = ch || (name || '?').slice(0, 1);
  return `<span class="avatar" style="${avatarStyle(g)}">${esc(g.slice(0, 1))}</span>`;
}

function replyRow(r) {
  return `<div class="cmt-rep">
      <span class="cmt-rep-name">${esc(r.name)}${r.up ? upTag : ''}</span>
      <span class="cmt-rep-text">${esc(r.text)}</span>
      <span class="cmt-rep-time">${esc(r.time)} · 赞 ${r.likes || 0}</span>
    </div>`;
}

function cmtRow(c) {
  const liked = store.has('cmtLikes', c.cid);
  const reps = (c.replies || []).slice();
  const state = cmtExpanded.get(c.id);
  const totalReps = Math.max(c.rcount || 0, reps.length);
  let shown = [];
  if (state) {
    const extra = state.items || [];
    const seen = new Set();
    shown = [...reps, ...extra].filter(r => {
      const k = (r.name || '') + '|' + (r.text || '');
      if (seen.has(k)) return false;
      seen.add(k);
      return true;
    });
  }
  const canMore = state && !state.end && !state.limited;
  const moreTxt = state && state.loading ? '加载中…' : '查看更多回复';
  let repBlock = '';
  if (state) {
    const loginTip = state.limited
      ? `<button class="cmt-more" type="button" data-cmt-sublogin="${esc(c.id)}">登录后可查看剩余回复</button>`
      : '';
    repBlock = `<div class="cmt-reps">${shown.map(replyRow).join('')}${
      canMore ? `<button class="cmt-more" type="button" data-cmt-moresub="${esc(c.id)}">${moreTxt}</button>` : ''}${loginTip}</div>`;
  } else if (reps.length) {
    const label = totalReps > reps.length ? `展开 ${fmtNum(totalReps)} 条回复` : `展开 ${reps.length} 条回复`;
    repBlock = `<div class="cmt-reps">${replyRow(reps[0])}
      <button class="cmt-more" type="button" data-cmt-expand="${esc(c.id)}">${label}</button></div>`;
  } else if (totalReps > 0) {
    repBlock = `<div class="cmt-reps"><button class="cmt-more" type="button" data-cmt-expand="${esc(c.id)}">展开 ${fmtNum(totalReps)} 条回复</button></div>`;
  }
  return `
    <div class="cmt-row" data-cmt="${esc(c.id)}">
      ${faceSpan(c.name, c.face, c.ch)}
      <div class="cmt-main">
        <div class="cmt-name">${esc(c.name)}${c.up ? upTag : ''}${c.mine ? '<i class="cmt-me">我</i>' : ''}</div>
        <div class="cmt-text">${esc(c.text)}</div>
        <div class="cmt-foot">
          <span class="cmt-time">${esc(c.time)}</span>
          <button class="cmt-act ${liked ? 'on' : ''}" type="button" data-cmt-like="${esc(c.id)}">
            <span class="ico">${heartSVG}</span>${fmtNum((c.likes || 0) + (liked ? 1 : 0))}
          </button>
          <button class="cmt-act" type="button" data-cmt-reply="${esc(c.id)}">回复</button>
        </div>
        ${repBlock}
      </div>
    </div>`;
}

function commentsHTML() {
  const list = commentData();
  return `
    <div class="cmt-head">
      <div class="cmt-sort">
        <button type="button" class="${cmtSort === 'hot' ? 'on' : ''}" data-cmt-sort="hot">热门</button>
        <button type="button" class="${cmtSort === 'new' ? 'on' : ''}" data-cmt-sort="new">最新</button>
      </div>
      <span class="cmt-total">共 ${fmtNum(cmtTotal())} 条</span>
    </div>
    <div class="cmt">${list.map(cmtRow).join('') || '<p class="cmt-empty">还没有评论，来抢沙发</p>'}</div>
    ${cmtIsEnd
      ? (cmtLimited
        ? '<button class="cmt-more-all" type="button" data-cmt-login>登录后可查看更多评论</button>'
        : '<div class="cmt-end">已经到底啦</div>')
      : `<button class="cmt-more-all" type="button" data-cmt-more>${cmtLoadingMore ? '正在加载…' : '加载更多评论'}</button>`}`;
}

function bindCommentEvents() {
  const body = $('#pTabBody');
  if (!body) return;
  body.querySelectorAll('[data-cmt-sort]').forEach(b => {
    b.addEventListener('click', async () => {
      if (cmtSort === b.dataset.cmtSort) return;
      cmtSort = b.dataset.cmtSort;
      paintTabBody();
      if (!data || !data.id || data.id === 'v-yn') return;
      const my = gen;
      try {
        const res = await api.replies(data.id, cmtSort === 'hot' ? 2 : 0, '');
        if (my !== gen) return;
        data.commentsList = (res.items || []).map(r => adaptCmt(r, data.up));
        cmtNext = res.next || '';
        cmtLimited = !!res.limited;
        cmtIsEnd = cmtLimited || res.isEnd || !cmtNext;
        cmtBase = res.total || cmtBase;
      } catch (e) {}
      if (my === gen) { paintTabBody(); paintCount(); }
    });
  });
  body.querySelectorAll('[data-cmt-like]').forEach(b => {
    b.addEventListener('click', () => {
      const c = commentData().find(x => x.id === b.dataset.cmtLike);
      if (!c) return;
      const liked = store.toggle('cmtLikes', c.cid);
      paintTabBody();
      const nb = document.querySelector(`[data-cmt-like="${c.id}"]`);
      bump(nb);
      if (liked) flyHeart(nb, 11);
    });
  });
  body.querySelectorAll('[data-cmt-reply]').forEach(b => {
    b.addEventListener('click', async () => {
      const c = commentData().find(x => x.id === b.dataset.cmtReply);
      if (!c) return;
      const text = await inputSheet({
        title: `回复 @${c.name}`,
        placeholder: '说点什么…',
        max: 120,
        send: '发送',
      });
      if (!text) return;
      localComments.unshift({
        id: 'm' + Date.now().toString(36),
        ch: '柴',
        name: '我',
        text,
        time: '刚刚',
        likes: 0,
        replies: [],
        mine: true,
      });
      cmtSort = 'new';
      paintTabBody();
      paintCount();
      toast('评论已记录（仅本地显示）');
    });
  });
  body.querySelectorAll('[data-cmt-expand]').forEach(b => {
    b.addEventListener('click', async () => {
      const id = b.dataset.cmtExpand;
      if (cmtExpanded.has(id)) return;
      cmtExpanded.set(id, { page: 1, loading: true, items: [], end: false });
      paintTabBody();
      await loadSubReplies(id, 1);
    });
  });
  body.querySelectorAll('[data-cmt-moresub]').forEach(b => {
    b.addEventListener('click', async () => {
      const id = b.dataset.cmtMoresub;
      const st = cmtExpanded.get(id);
      if (!st || st.loading || st.end) return;
      st.loading = true;
      paintTabBody();
      await loadSubReplies(id, st.page + 1);
    });
  });
  body.querySelectorAll('[data-cmt-sublogin]').forEach(b => {
    b.addEventListener('click', () => loginForSub(b.dataset.cmtSublogin));
  });
  const more = body.querySelector('[data-cmt-more]');
  if (more) more.addEventListener('click', loadMoreComments);
  const loginBtn = body.querySelector('[data-cmt-login]');
  if (loginBtn) loginBtn.addEventListener('click', loginForComments);
}

async function loginForComments() {
  if (!data || !data.id || data.id === 'v-yn') return;
  const { openLogin } = await import('./me.js');
  await openLogin();
  const me = await api.me().catch(() => null);
  if (!me || !me.login) return;
  const my = gen;
  try {
    const res = await api.replies(data.id, cmtSort === 'hot' ? 2 : 0, '');
    if (my !== gen) return;
    data.commentsList = (res.items || []).map(r => adaptCmt(r, data.up));
    cmtNext = res.next || '';
    cmtLimited = !!res.limited;
    cmtIsEnd = cmtLimited || res.isEnd || !cmtNext;
    cmtBase = res.total || cmtBase;
    paintTabBody();
    toast('已登录，可以继续翻评论了');
  } catch (e) {
    toast('评论加载失败，稍后再试');
  }
}

async function loginForSub(rootId) {
  const { openLogin } = await import('./me.js');
  await openLogin();
  const me = await api.me().catch(() => null);
  if (!me || !me.login) return;
  const my = gen;
  cmtExpanded.set(rootId, { page: 1, loading: false, items: [], end: false, limited: false });
  toast('已登录，继续加载回复');
  await loadSubReplies(rootId, 1, my);
  let st = cmtExpanded.get(rootId);
  let guard = 0;
  while (my === gen && st && !st.end && !st.loading && guard++ < 8) {
    await loadSubReplies(rootId, st.page + 1, my);
    st = cmtExpanded.get(rootId);
  }
}

async function loadSubReplies(rootId, pn, token) {
  const st = cmtExpanded.get(rootId);
  if (!st || !data || !data.id || data.id === 'v-yn') return;
  const my = token || gen;
  try {
    const res = await api.replySub(data.id, rootId, pn);
    if (my !== gen) return;
    const cur = cmtExpanded.get(rootId);
    if (!cur) return;
    const got = (res.items || []).map(s => ({
      name: s.name, face: s.face, text: s.text, time: s.time, likes: s.likes || 0,
      up: s.name === data.up,
    }));
    cur.items = (pn <= 1 ? [] : cur.items || []).concat(got);
    cur.page = pn;
    cur.loading = false;
    cur.limited = !!res.limited;
    cur.end = cur.limited || !got.length || !!res.isEnd;
    if (cur.limited && pn > 1) toast('登录后可查看剩余回复');
    if (!got.length && pn === 1) {
      toast('这条评论暂时加载不出回复');
      cmtExpanded.delete(rootId);
    }
  } catch (e) {
    const cur = cmtExpanded.get(rootId);
    if (cur) { cur.loading = false; cur.end = true; }
    toast('回复加载失败，稍后再试');
  } finally {
    if (my === gen) paintTabBody();
  }
}

async function loadMoreComments() {
  if (cmtLoadingMore || cmtIsEnd || !cmtNext || !data || !data.id || data.id === 'v-yn') return;
  cmtLoadingMore = true;
  paintTabBody();
  try {
    const res = await api.replies(data.id, cmtSort === 'hot' ? 2 : 0, cmtNext);
    cmtNext = res.next || '';
    cmtLimited = !!res.limited;
    cmtIsEnd = cmtLimited || res.isEnd || !cmtNext;
    const known = new Set((data.commentsList || []).map(c => c.id));
    const more = (res.items || []).filter(r => !known.has(String(r.id))).map(r => adaptCmt(r, data.up));
    if (!more.length) cmtIsEnd = true;
    data.commentsList = (data.commentsList || []).concat(more);
    cmtBase = res.total || cmtBase;
  } catch (e) {
    toast('加载评论失败，稍后再试');
  } finally {
    cmtLoadingMore = false;
    paintTabBody();
  }
}

function paintCount() {
  const el = $('#cmtCount');
  if (el) el.textContent = fmtNum(cmtTotal());
}

function paintTabBody() {
  const body = $('#pTabBody');
  if (!body) return;
  /* 评论页只留评论：UP 主信息、标题、三连这些块在评论 tab 下整块收起 */
  const info = $('#pInfo');
  if (info) info.hidden = ptab === 'comments';
  body.innerHTML = ptab === 'intro' ? introHTML(data) : commentsHTML();
  if (ptab === 'intro') stagger(body, '.rel-row');
  body.querySelectorAll('[data-vid]').forEach(el => {
    el.addEventListener('click', () => nav.openVideo(el.dataset.vid));
  });
  /* 封面加载失败（比如演示数据只有渐变 token）时退成灰底，不显示裂图 */
  body.querySelectorAll('.vcover-img').forEach(img => {
    const mark = () => { const c = img.closest('.cover'); if (c) c.classList.add('noimg'); };
    if (img.complete && img.naturalWidth === 0) mark();
    img.addEventListener('error', mark, { once: true });
  });
  if (ptab === 'comments') bindCommentEvents();
}

/* 切 tab：dir = 'left' | 'right' 时带一道滑入动画（左右滑动/点击都走这里） */
function switchTab(next, dir) {
  if (!next || next === ptab) return;
  ptab = next;
  paintTabs();
  const sc = $('#playerScroll');
  if (sc) sc.scrollTop = 0;
  const body = $('#pTabBody');
  if (body && dir) {
    body.classList.remove('slide-l', 'slide-r');
    void body.offsetWidth;
    body.classList.add(dir === 'left' ? 'slide-l' : 'slide-r');
  }
}

function paintTabs() {
  document.querySelectorAll('#playerTabs .ptab').forEach(t => {
    t.classList.toggle('on', t.dataset.ptab === ptab);
  });
  paintTabBody();
}

/* ---------- 数据适配 ---------- */
function blankVideo(id) {
  return {
    id, title: '正在载入…', up: '', upCh: '?', fans: '', videos: '',
    views: '', danmaku: '', comments: 0, likes: 0, coins: 0, favs: 0, shares: 0,
    dur: '', desc: '', date: '', cover: '', related: [], commentsList: [], dm: [],
    real: true,
  };
}

function adaptRel(r) {
  return {
    id: r.bvid, title: r.title, cover: r.cover, dur: r.dur, up: r.up,
    views: r.views, danmaku: r.danmaku, date: r.date,
  };
}

function adaptCmt(r, upName) {
  return {
    id: String(r.id), name: r.name, face: r.face, text: r.text, time: r.time,
    likes: r.likes || 0, up: r.name === upName, ch: (r.name || '?').slice(0, 1),
    rcount: r.rcount || 0,
    replies: (r.replies || []).map(s => ({
      name: s.name, face: s.face, text: s.text, time: s.time, likes: s.likes || 0,
      up: s.name === upName,
    })),
  };
}

function adaptView(v) {
  return {
    id: v.bvid, cid: v.cid, aid: v.aid, title: v.title,
    up: v.owner.name, upCh: (v.owner.name || '?').slice(0, 1),
    face: v.owner.face, mid: v.owner.mid,
    cover: v.cover, dur: fmtClock(v.duration), views: fmtCount(v.stat.view),
    danmaku: fmtCount(v.stat.danmaku), comments: v.stat.reply,
    likes: v.stat.like, coins: v.stat.coin, favs: v.stat.favorite, shares: v.stat.share,
    desc: v.desc || '这个 UP 主很懒，还没有填写简介。',
    date: fmtDate(v.pubdate), pages: v.pages || [], real: true,
  };
}

function resetPlayerState(base) {
  cmtSort = 'hot';
  cmtExpanded = new Map();
  localComments = [];
  cmtBase = Number(base || 0) || 0;
  cmtNext = '';
  cmtLimited = false;
  cmtIsEnd = true;
  const el = $('#cmtCount');
  if (el) el.textContent = fmtNum(cmtBase);
  ptab = 'intro';
  dmAnims = [];
  dmIndex = 0;
}

function paintShell() {
  const v = $('#video');
  v.dataset.vid = data.id;
  $('#playerBody').innerHTML = `
    <div id="pInfo">
      ${authorRow(data)}
      <h1 class="p-title">${esc(data.title)}</h1>
      ${metaRow(data)}
      ${actionRow(data)}
      <div class="p-divider"></div>
    </div>
    <div id="pTabBody"></div>`;
  paintTabs();
  $('#playerScroll').scrollTop = 0;
  syncPlayIcon();
  applySpeed();
  updateDanmakuEnabled();
  updateTimeUI();
}

let gen = 0;
let loadGuard = null;
let backupUrls = [];
let backupIdx = -1;
let expectedSrc = '';

/** 主线路 + 上游签名备线；换源后按序回退，全部失败才进入错误态 */
function setStreamSources(p) {
  backupUrls = Array.isArray(p && p.backups) ? p.backups.filter(Boolean) : [];
  backupIdx = -1;
  return (p && p.url) || '';
}

function advanceBackup(my, v) {
  if (my !== gen || !data) return false;
  while (backupIdx + 1 < backupUrls.length) {
    backupIdx++;
    const u = backupUrls[backupIdx];
    if (!u || u === expectedSrc) continue;
    const pos = v.currentTime || 0;
    const speed = (store.state.settings && store.state.settings.speed) || 1;
    if (pos > 0.15) {
      v.addEventListener('loadedmetadata', () => {
        try { v.currentTime = pos; } catch (_) {}
        v.playbackRate = speed;
      }, { once: true });
    }
    expectedSrc = u;
    v.src = u;
    v.load();
    setStageState('load');
    armLoadGuard(my, v);
    v.play().catch(() => { setStageState(null); syncPlayIcon(); });
    return true;
  }
  return false;
}

function handleStreamFailure(my, v) {
  clearTimeout(loadGuard);
  if (my !== gen || !data) return;
  if (v.getAttribute('src') !== expectedSrc) return;
  if (advanceBackup(my, v)) {
    toast('线路较慢，已切换备用线路');
  } else {
    setStageState('err');
  }
}

/** 首帧长时间未就绪时切换备线，避免一直停在「正在缓冲…」 */
function armLoadGuard(my, v, ms = 15000) {
  clearTimeout(loadGuard);
  loadGuard = setTimeout(() => {
    if (my !== gen) return;
    if (v.getAttribute('src') && v.readyState < 2) handleStreamFailure(my, v);
  }, ms);
}

export function renderPlayer(id) {
  gen++;
  if (isFeatured(id) && FEATURED) return renderDemo(id);
  openReal(id);
}

function setStageState(kind) {
  const box = $('#pstageState');
  const txt = $('#pstageText');
  const retry = $('#pstageRetry');
  if (!box) return;
  if (!kind) {
    box.hidden = true;
    box.classList.remove('pstate-err');
    return;
  }
  box.hidden = false;
  box.classList.toggle('pstate-err', kind === 'err');
  txt.textContent = kind === 'err' ? '视频加载失败，换个网络试试' : '正在缓冲…';
  retry.hidden = kind !== 'err';
}

function renderDemo(id) {
  const my = ++gen;
  clearTimeout(loadGuard);
  data = { ...FEATURED, id: 'v-yn', dur: '38:46' };
  data.related = (FEATURED.related || []).map(k => RELATED[k]).filter(Boolean);
  data.commentsList = COMMENTS.map(c => ({ ...c, ch: (c.name || '?').slice(0, 1) }));
  data.dm = DANMAKU.map(t => ({ time: 0, text: t }));
  const v = $('#video');
  v.muted = true;
  v.loop = false;
  v.poster = './assets/poster.jpg';
  v.dataset.stillDone = '';
  backupUrls = [];
  backupIdx = -1;
  expectedSrc = './assets/demo.mp4';
  if (!/demo\.mp4/.test(v.getAttribute('src') || '')) {
    v.src = expectedSrc;
    v.load();
  }
  setStageState(null);
  resetPlayerState(1237);
  paintShell();
  bindPlayer();
  restorePosition();
  startDanmaku();
}

async function openReal(id) {
  const my = gen;
  clearTimeout(loadGuard);
  backupUrls = [];
  backupIdx = -1;
  expectedSrc = '';
  data = blankVideo(id);
  const v = $('#video');
  v.pause();
  v.muted = false;
  v.loop = false;
  v.removeAttribute('src');
  v.poster = '';
  v.load();
  setStageState('load');
  resetPlayerState(0);
  paintShell();
  bindPlayer();

  try {
    const [view, rel, cmts] = await Promise.all([
      api.view(id),
      api.related(id).catch(() => ({ items: [] })),
      api.replies(id).catch(() => ({ items: [] })),
    ]);
    if (my !== gen) return;
    data = adaptView(view);
    data.related = (rel.items || []).map(adaptRel);
    data.commentsList = (cmts.items || []).map(r => adaptCmt(r, data.up));
    resetPlayerState(view.stat.reply);
    cmtNext = cmts.next || '';
    cmtLimited = !!cmts.limited;
    cmtIsEnd = cmtLimited || cmts.isEnd || !cmtNext;
    paintShell();

    try {
      const p = await api.playurl(id, data.cid, preferredQn());
      if (my !== gen) return;
      data.accept = p.accept || [];
      data.acceptQn = p.acceptQn || [];
      data.qn = p.quality;
      expectedSrc = setStreamSources(p);
      v.src = expectedSrc;
      v.poster = data.cover;
      v.load();
      restorePosition();
      armLoadGuard(my, v);
      v.play().catch(() => { setStageState(null); syncPlayIcon(); });
    } catch (e) {
      if (my === gen) setStageState('err');
      toast('播放地址获取失败：' + e.message);
    }

    try {
      const dm = await api.danmaku(data.cid);
      data.dm = (dm.items || []).filter(x => x.text && x.time >= 0);
    } catch (e) {
      data.dm = [];
    }
    dmIndex = 0;
    store.rememberVideo({ id, title: data.title, cover: data.cover, up: data.up, dur: data.dur }, 0);
    startDanmaku();
  } catch (e) {
    data.title = '视频加载失败';
    data.desc = (e && e.message) || '请稍后重试';
    paintShell();
    toast('加载失败：' + data.desc);
  }
}

function restorePosition() {
  const v = $('#video');
  const id = v.dataset.vid;
  const t = store.position(id);
  const apply = () => {
    if (t > 0 && t < (v.duration || 0) - 2) v.currentTime = t;
    updateTimeUI();
  };
  if (v.readyState >= 1) apply();
  else v.addEventListener('loadedmetadata', apply, { once: true });
  v.addEventListener('seeking', () => { dmIndex = nearestDm(v.currentTime); });
}

function nearestDm(t) {
  const list = data && data.dm ? data.dm : [];
  let i = 0;
  while (i < list.length && list[i].time < t) i++;
  return i;
}

function updateTimeUI() {
  const v = $('#video');
  const cur = $('#tCur');
  const dur = $('#tDur');
  const bar = $('#pBar');
  const thumb = $('#pThumb');
  const pct = v.duration ? (v.currentTime / v.duration) * 100 : 0;
  if (cur) cur.textContent = clock(v.currentTime);
  if (dur) dur.textContent = clock(v.duration || 0);
  if (bar) bar.style.width = `${pct}%`;
  if (thumb) thumb.style.left = `${pct}%`;
}

function clock(sec) {
  sec = Math.max(0, Math.floor(sec || 0));
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  if (m < 60) return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  const h = Math.floor(m / 60);
  return `${String(h).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

function syncPlayIcon() {
  const v = $('#video');
  const btn = $('#playBtn');
  if (!btn) return;
  btn.innerHTML = `<span class="ico">${icon(v.paused ? 'play' : 'pause')}</span>`;
  btn.setAttribute('aria-label', v.paused ? '播放' : '暂停');
}

function applySpeed() {
  const v = $('#video');
  const s = store.state.settings.speed || 1;
  v.playbackRate = s;
  const b = $('#speedBtn');
  if (b) b.textContent = (Number.isInteger(s) ? s.toFixed(1) : String(s)) + 'X';
}

export function updateDanmakuEnabled() {
  const on = store.state.settings.danmaku;
  const layer = $('#danmaku');
  if (layer) layer.hidden = !on;
  if (!on) stopDanmaku();
}

/* ---------- 弹幕 ---------- */
function spawnDanmaku(text, opts = {}) {
  const layer = $('#danmaku');
  if (!layer || !store.state.settings.danmaku) return;
  const el = document.createElement('span');
  el.className = 'dm';
  el.textContent = text;
  if (opts.mine) el.style.color = 'var(--pink)';
  const lane = opts.lane ?? Math.floor(Math.random() * 3);
  el.style.top = `${lane * 36 + 4}px`;
  layer.appendChild(el);
  const w = el.getBoundingClientRect().width;
  const from = layer.clientWidth + 10;
  const to = -w - 10;
  const dur = opts.mine ? 6200 : 7200 + Math.random() * 1800;
  const anim = el.animate(
    [{ transform: `translateX(${from}px)` }, { transform: `translateX(${to}px)` }],
    { duration: dur, easing: 'linear', fill: 'forwards' }
  );
  anim.onfinish = () => { el.remove(); dmAnims = dmAnims.filter(a => a !== anim); };
  dmAnims.push(anim);
  if ($('#video') && $('#video').paused) anim.pause();
}

export function startDanmaku() {
  stopDanmaku();
  if (!store.state.settings.danmaku) return;
  const list = (data && data.dm && data.dm.length)
    ? data.dm
    : DANMAKU.map(t => ({ time: 0, text: t }));
  dmIndex = nearestDm($('#video') ? $('#video').currentTime : 0);
  const tick = () => {
    if (!document.querySelector('#s-player.on')) return;
    const v = $('#video');
    if (v && !v.paused) {
      const t = v.currentTime;
      while (dmIndex < list.length && list[dmIndex].time < t - 8) dmIndex++;
      let n = 0;
      while (dmIndex < list.length && list[dmIndex].time <= t + 0.5 && n < 3) {
        const item = list[dmIndex++];
        if (item.text) { spawnDanmaku(item.text); n++; }
      }
    }
    dmTimer = setTimeout(tick, 420);
  };
  dmTimer = setTimeout(tick, 300);
}

export function stopDanmaku() {
  clearTimeout(dmTimer);
  dmTimer = null;
  dmAnims.forEach(a => { try { a.cancel(); } catch (e) {} });
  dmAnims = [];
  const layer = $('#danmaku');
  if (layer) layer.innerHTML = '';
}

/* 暂停定格时也要有弹幕在场：设计稿里的三条静态弹幕 */
export function seedDanmaku() {
  const layer = $('#danmaku');
  if (!layer || !store.state.settings.danmaku) return;
  layer.innerHTML = '';
  const preset = [
    { t: '云南的雨季真的很离谱', top: '26%', left: '14%' },
    { t: '这滤镜绝了', top: '20%', right: '11%' },
    { t: '民谣一响 我直接破防', top: '52%', left: '33%' },
  ];
  preset.forEach(p => {
    const el = document.createElement('span');
    el.className = 'dm dm-still';
    el.textContent = p.t;
    el.style.top = p.top;
    el.style.left = p.left || 'auto';
    if (p.right) el.style.right = p.right;
    layer.appendChild(el);
  });
}

export function pushDanmaku(text) {
  spawnDanmaku(text, { mine: true, lane: 0 });
}

export function exitFull() {
  const stage = $('#pstage');
  if (stage) stage.classList.remove('stage-full');
  document.body.classList.remove('in-full');
}

export function enterFull() {
  const stage = $('#pstage');
  if (stage) stage.classList.add('stage-full');
  document.body.classList.add('in-full');
}

function bindPlayer() {
  if (bound) return;
  bound = true;
  const v = $('#video');

  /* 简介 ↔ 评论：在内容区左右滑动切换（左滑去评论，右滑回简介） */
  const sc = $('#playerScroll');
  if (sc) {
    let sx = 0, sy = 0;
    let tracking = false, horizontal = false;
    sc.addEventListener('touchstart', e => {
      if (e.touches.length !== 1) { tracking = false; return; }
      sx = e.touches[0].clientX;
      sy = e.touches[0].clientY;
      tracking = true;
      horizontal = false;
    }, { passive: true });
    sc.addEventListener('touchmove', e => {
      if (!tracking) return;
      const dx = e.touches[0].clientX - sx;
      const dy = e.touches[0].clientY - sy;
      if (!horizontal && Math.abs(dx) > 14 && Math.abs(dx) > Math.abs(dy) * 1.3) horizontal = true;
    }, { passive: true });
    sc.addEventListener('touchend', e => {
      if (!tracking) return;
      tracking = false;
      const t = e.changedTouches[0];
      if (!t || !horizontal) return;
      const dx = t.clientX - sx;
      const dy = t.clientY - sy;
      if (Math.abs(dx) < 70 || Math.abs(dx) < Math.abs(dy) * 1.2) return;
      if (dx < 0) switchTab('comments', 'left');
      else switchTab('intro', 'right');
    }, { passive: true });
  }

  let fxTimer = null;
  const flashFx = kind => {
    const fx = $('#pfx');
    if (!fx) return;
    fx.innerHTML = `<span>${icon(kind)}</span>`;
    fx.classList.remove('show');
    void fx.offsetWidth;
    fx.classList.add('show');
    clearTimeout(fxTimer);
    fxTimer = setTimeout(() => {
      fx.classList.remove('show');
      fx.innerHTML = '';
    }, 640);
  };

  const togglePlay = () => {
    if (!v) return;
    if (v.paused) v.play().catch(() => {});
    else v.pause();
    flashFx(v.paused ? 'pause' : 'play');
  };

  /* ---------- 画面手势 ----------
     单击 = 显隐控制条（单击立即生效；暂停时始终保留控制条，避免定格后没有任何按钮）
     双击 = 暂停/继续（暂停 → 显示控制条；继续播放 → 收起控制条）
     长按 = 默认 3× 加速（长按中左右滑改倍速）；左右拖 = 拖动进度；
     竖拖左右半屏 = 亮度 / 音量；中央上/下滑 = 切换全屏 */
  const clock = sec => {
    const n = Math.max(0, Math.round(Number(sec) || 0));
    return String(Math.floor(n / 60)).padStart(2, '0') + ':' + String(n % 60).padStart(2, '0');
  };
  const haptic = ms => { try { navigator.vibrate && navigator.vibrate(ms); } catch (e) { /* 部分 WebView 不支持 */ } };

  const stage = $('#pstage');
  if (stage) {
    const cfg = () => store.state.settings;
    const hud = {
      root: $('#ghud'), seek: $('#ghSeek'), seekTime: $('#ghSeek b'), seekDelta: $('#ghSeek span'),
      vert: $('#ghVert'), vertBar: $('#ghVert i'), vertLabel: $('#ghVertLabel'),
      boost: $('#ghBoost'), dim: $('#pdim'),
    };
    let brightness = 1;
    let longTimer = null;
    let lastTap = 0;     /* 上一次有效单击的时间戳，用于判定双击 */
    let hintShown = false;
    let suppressTap = false;
    let g = null;
    const DOUBLE_TAP_MS = 350;

    const chrome = on => stage.classList.toggle('chrome-off', !on);
    const hudShow = (el, on, display = 'block') => { if (el) el.style.display = on ? display : 'none'; };
    const hudReset = () => {
      hudShow(hud.seek, false);
      hudShow(hud.vert, false, 'flex');
      if (hud.root) hud.root.classList.remove('on');
    };
    const setBright = val => {
      brightness = Math.min(1, Math.max(0, val));
      if (hud.dim) hud.dim.style.opacity = String((1 - brightness) * 0.78);
    };
    const startBoost = () => {
      if (!v || !cfg().boost || v.paused) return false;
      g.pre = v.playbackRate || 1;
      g.preChrome = stage.classList.contains('chrome-off');
      lastTap = 0;
      v.playbackRate = Math.min(5, Math.max(1, Number(cfg().boostSpeed) || 3));
      /* 长按中左/右滑从「加速倍速」往下调，和 bdFun 的 boostSwipe 基准一致 */
      g.base = v.playbackRate;
      if (hud.boost) {
        hud.boost.textContent = v.playbackRate.toFixed(1) + '× 加速中';
        hud.boost.style.display = 'block';
      }
      chrome(false);
      haptic(12);
      return true;
    };
    const endBoost = sess => {
      if (v) v.playbackRate = (sess && sess.pre) || 1;
      hudShow(hud.boost, false);
      /* 长按前控制条如果是收起的，松手后保持收起，不要强行弹出来 */
      chrome(!(sess && sess.preChrome));
    };
    const stopLong = () => { clearTimeout(longTimer); longTimer = null; };

    const doToggle = () => {
      if (!v) return;
      togglePlay();
      syncPlayIcon();
    };
    /* 双击：暂停后必须留下控制条，续播后收起控制条（播放失败时保持控制条可见） */
    const onDoubleTap = () => {
      if (!v) return;
      doToggle();
      chrome(v.paused);
    };
    /* 单击：立即响应；播放中才允许把控制条收起，暂停时单击只负责把控制条叫回来 */
    const onSingleTap = () => {
      if (v && !v.paused) chrome(stage.classList.contains('chrome-off'));
      else chrome(true);
      if (!hintShown) {
        hintShown = true;
        toast('单击显隐控制条 · 双击暂停 · 长按加速');
      }
    };

    const sideOf = (x, width) => {
      if (x > width * 0.34 && x < width * 0.66) return 'center';
      return x <= width * 0.34 ? 'left' : 'right';
    };
    /* 只排除真正的控件；顶栏/底栏的空白处不再吞掉单击 */
    const usable = t => !(t && t.closest && t.closest('button, input, .pprogress, .pstate, .ghud, .pstage-exit'));

    /* 手势的第一次 move 只负责进入模式，必须立刻按当前位移算一次，
       否则松手时 target / 亮度还是初始值（bdFun 里 ProgressController 也是随位移即时更新） */
    const applySeek = dx => {
      if (!v) return;
      const dur = v.duration || 0;
      if (!dur) return;
      const delta = (dx / Math.max(1, g.r.width)) * dur * 0.2;
      g.target = Math.min(dur, Math.max(0, g.base + delta));
      if (hud.seekTime) hud.seekTime.textContent = clock(g.target);
      if (hud.seekDelta) {
        const shown = Math.round(g.target - g.base);
        hud.seekDelta.textContent = (shown >= 0 ? '+' : '−') + clock(Math.abs(shown));
      }
    };
    const applyVert = dy => {
      if (g.side === 'center') return;
      const v2 = Math.min(1, Math.max(0, (g.side === 'left' ? g.startBright : g.startVolume) - dy / 1200));
      if (g.side === 'left') setBright(v2);
      else if (v) v.volume = v2;
      if (hud.vertBar) hud.vertBar.style.setProperty('--v', Math.round(v2 * 100) + '%');
      if (hud.vertLabel) hud.vertLabel.textContent = (g.side === 'left' ? '亮度 ' : '音量 ') + Math.round(v2 * 100) + '%';
    };

    stage.addEventListener('pointerdown', e => {
      if (e.pointerType === 'mouse' && e.button !== 0) return;
      if (!usable(e.target)) { lastTap = 0; return; }
      const r = stage.getBoundingClientRect();
      if (!r.width) return;
      g = {
        id: e.pointerId, x: e.clientX, y: e.clientY, t: Date.now(), r,
        mode: null, base: 0, target: 0, dx: 0, dy: 0, side: 'right', startBright: brightness,
      };
      suppressTap = false;
      stopLong();
      if (v && !v.paused) {
        longTimer = setTimeout(() => {
          if (!g || g.mode) return;
          g.mode = 'boost';
          if (!startBoost()) { g.mode = null; return; }
          if (hud.root) hud.root.classList.add('on');
        }, 380);
      }
    });

    stage.addEventListener('pointermove', e => {
      if (!g || e.pointerId !== g.id) return;
      const dx = e.clientX - g.x;
      const dy = e.clientY - g.y;
      g.dx = dx; g.dy = dy;
      if (g.mode === 'boost') {
        if (!v) return;
        const f = dx / Math.max(1, g.r.width);
        const sp = Math.min(5, Math.max(1, Math.round((g.base + f * 6) * 10) / 10));
        v.playbackRate = sp;
        if (hud.boost) hud.boost.textContent = sp.toFixed(1) + '× 加速中';
        return;
      }
      if (!g.mode) {
        if (Math.hypot(dx, dy) < 10) return;
        if (Math.abs(dx) <= Math.abs(dy) && !cfg().gestures) return;
        stopLong();
        suppressTap = true;
        lastTap = 0;
        if (Math.abs(dx) > Math.abs(dy)) {
          if (!v || !isFinite(v.duration) || !v.duration) return;
          g.mode = 'seek';
          g.base = v.currentTime;
          g.target = g.base;
          hudShow(hud.seek, true);
          applySeek(dx);
        } else {
          g.mode = 'vert';
          g.side = sideOf(g.x, g.r.width);
          g.startVolume = v ? v.volume : 1;
          if (g.side === 'center') {
            hudShow(hud.vert, false, 'flex');
            return;
          }
          hudShow(hud.vert, true, 'flex');
          if (hud.vertLabel) hud.vertLabel.textContent = g.side === 'left' ? '亮度' : '音量';
          applyVert(dy);
        }
        if (hud.root) hud.root.classList.add('on');
        return;
      }
      if (g.mode === 'seek') {
        applySeek(dx);
        return;
      }
      if (g.mode === 'vert') {
        applyVert(dy);
      }
    }, { passive: true });

    const finishGesture = e => {
      if (!g || (e && e.pointerId !== g.id)) return;
      const sess = g;
      stopLong();
      g = null;
      if (sess.mode === 'boost') {
        endBoost(sess);
        suppressTap = true;
        hudReset();
        return;
      }
      if (sess.mode === 'seek') {
        if (v && isFinite(sess.target)) v.currentTime = sess.target;
        updateTimeUI();
      }
      if (sess.mode === 'vert' && sess.side === 'center' && Math.abs(sess.dy) > 60) {
        const want = !stage.classList.contains('stage-full');
        if (want) enterFull(); else exitFull();
        haptic(8);
      }
      if (sess.mode) { hudReset(); return; }
      /* 没拖动、没长按：单击立即响应，350ms 内的第二击按双击处理 */
      if (suppressTap) return;
      const now = Date.now();
      if (cfg().doubleTap && lastTap && now - lastTap < DOUBLE_TAP_MS) {
        lastTap = 0;
        onDoubleTap();
        return;
      }
      lastTap = now;
      onSingleTap();
    };
    stage.addEventListener('pointerup', finishGesture);
    stage.addEventListener('pointercancel', finishGesture);

    /* 进度条：视觉仍是细线，但整条底部 22px 都是热区，可点可拖；拖动时在中央 HUD 预览目标时间 */
    const prog = $('.pprogress');
    if (prog) {
      let drag = null;
      const ratioAt = x => {
        const r = prog.getBoundingClientRect();
        return r.width ? Math.min(1, Math.max(0, (x - r.left) / r.width)) : 0;
      };
      const preview = (target, base) => {
        const dur = v.duration || 0;
        if (!dur) return;
        const t = Math.min(dur, Math.max(0, target));
        drag.t = t;
        const bar = $('#pBar');
        if (bar) bar.style.width = `${(t / dur) * 100}%`;
        const thumb = $('#pThumb');
        if (thumb) { thumb.style.transition = 'none'; thumb.style.left = `${(t / dur) * 100}%`; }
        const cur = $('#tCur');
        if (cur) cur.textContent = clock(t);
        if (hud.seekTime) hud.seekTime.textContent = clock(t);
        if (hud.seekDelta) {
          const d = Math.round(t - base);
          hud.seekDelta.textContent = (d >= 0 ? '+' : '−') + clock(Math.abs(d));
        }
      };
      prog.addEventListener('pointerdown', e => {
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        if (!v || !isFinite(v.duration) || !v.duration) return;
        e.stopPropagation();
        lastTap = 0;
        drag = { id: e.pointerId, base: v.currentTime, t: v.currentTime };
        try { prog.setPointerCapture(e.pointerId); } catch (err) { /* 老 WebView 忽略 */ }
        prog.classList.add('scrub');
        hudShow(hud.seek, true);
        preview(ratioAt(e.clientX) * v.duration, drag.base);
      });
      prog.addEventListener('pointermove', e => {
        if (!drag || e.pointerId !== drag.id) return;
        preview(ratioAt(e.clientX) * (v.duration || 0), drag.base);
      });
      const endDrag = e => {
        if (!drag || (e && e.pointerId !== drag.id)) return;
        const target = drag.t;
        drag = null;
        prog.classList.remove('scrub');
        hudShow(hud.seek, false);
        const th = $('#pThumb');
        if (th) th.style.transition = '';
        if (v && isFinite(target)) {
          v.currentTime = target;
          updateTimeUI();
        }
      };
      prog.addEventListener('pointerup', endDrag);
      prog.addEventListener('pointercancel', endDrag);
    }
    chrome(true);
  }
  $('#playBtn').addEventListener('click', togglePlay);
  const exit = $('#pstageExit');
  if (exit) exit.addEventListener('click', e => { e.stopPropagation(); exitFull(); });
  v.addEventListener('play', () => {
    syncPlayIcon();
    dmAnims.forEach(a => a.play && a.play());
  });
  v.addEventListener('pause', () => {
    syncPlayIcon();
    dmAnims.forEach(a => a.pause && a.pause());
  });
  v.addEventListener('timeupdate', () => {
    updateTimeUI();
    const now = Date.now();
    if (now - lastSaved > 4000 && data) {
      lastSaved = now;
      store.setPosition(data.id, v.currentTime);
    }
  });
  v.addEventListener('loadedmetadata', updateTimeUI);
  v.addEventListener('canplay', () => {
    clearTimeout(loadGuard);
    if (v.readyState >= 2 && document.querySelector('.pstate')) setStageState(null);
  });
  v.addEventListener('playing', () => { clearTimeout(loadGuard); setStageState(null); });
  v.addEventListener('waiting', () => {
    if (v.getAttribute('src') && v.currentTime > 0.15) setStageState('load');
  });
  v.addEventListener('stalled', () => {
    if (v.getAttribute('src') && v.currentTime > 0.15) setTimeout(() => {
      if (!v.paused && v.readyState < 3) setStageState('load');
      else if (v.readyState >= 2) setStageState(null);
    }, 1600);
  });
  v.addEventListener('error', () => {
    handleStreamFailure(gen, v);
  });
  const retry = $('#pstageRetry');
  if (retry) retry.addEventListener('click', () => {
    if (!data) return;
    const id = data.id;
    if (id === 'v-yn') {
      const vv = $('#video');
      vv.src = './assets/demo.mp4';
      vv.load();
      vv.play().catch(() => {});
      setStageState(null);
    } else {
      renderPlayer(id);
    }
  });
  v.addEventListener('ended', () => {
    if (store.state.settings.autoplay) {
      const rel = relatedOf()[0];
      if (rel) { toast('自动连播下一篇'); nav.openVideo(rel.id); }
    }
  });

  $('#ptop').addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (b) playerAction(b.dataset.act);
  });

  const pbot = $('.pbot');
  if (pbot) pbot.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const act = b.dataset.act;
    if (act === 'cc') {
      b.classList.toggle('off');
      toast(b.classList.contains('off') ? '已关闭字幕' : '已开启字幕');
    }
    if (act === 'speed') {
      const i = SPEEDS.indexOf(store.state.settings.speed);
      store.state.settings.speed = SPEEDS[(i + 1) % SPEEDS.length];
      store.save();
      applySpeed();
      toast(`倍速 ${store.state.settings.speed}x`);
    }
    if (act === 'fullscreen') {
      const stage = $('#pstage');
      if (stage && stage.classList.contains('stage-full')) exitFull();
      else enterFull();
    }
  });

  $('#playerTabs').addEventListener('click', e => {
    const t = e.target.closest('[data-ptab]');
    if (t) switchTab(t.dataset.ptab, t.dataset.ptab === 'comments' ? 'left' : 'right');
    const send = e.target.closest('[data-act="danmaku"]');
    if (send) inputSheet({ title: '发一条弹幕', placeholder: '发个友善的弹幕见证当下' }).then(text => {
      if (!text) return;
      pushDanmaku(text);
      toast('弹幕已发送（仅本机可见）');
    });
  });

  $('#playerBody').addEventListener('click', e => {
    const act = e.target.closest('[data-act]');
    if (!act) return;
    const a = act.dataset.act;
    const id = data.id;
    if (a === 'follow') {
      const on = store.toggle('followed', data.up);
      act.classList.toggle('on', on);
      act.textContent = on ? '已关注' : '关注';
      bump(act);
      toast(on ? '已关注 ' + data.up + '（本地记录）' : '已取消关注');
    }
    if (a === 'like') {
      if (store.has('disliked', id)) store.toggle('disliked', id);
      const on = store.toggle('liked', id);
      act.classList.toggle('on', on);
      act.querySelector('[data-like]').textContent = fmtNum(data.likes + (on ? 1 : 0));
      bump(act);
      if (on) flyHeart(act);
      refreshActions();
    }
    if (a === 'dislike') {
      if (store.has('liked', id)) store.toggle('liked', id);
      const on = store.toggle('disliked', id);
      act.classList.toggle('on', on);
      bump(act);
      refreshActions();
      toast(on ? '收到，将减少类似推荐' : '已取消');
    }
    if (a === 'coin') {
      const on = store.toggle('coined', id);
      act.classList.toggle('on', on);
      act.querySelector('[data-coin]').textContent = fmtNum(data.coins + (on ? 1 : 0));
      bump(act);
      toast(on ? '已投币（本地记录）' : '已取消投币');
    }
    if (a === 'fav') {
      const on = store.toggle('faved', id);
      act.classList.toggle('on', on);
      act.querySelector('[data-fav]').textContent = fmtNum(data.favs + (on ? 1 : 0));
      bump(act);
      toast(on ? '已收藏（本地记录）' : '已取消收藏');
    }
    if (a === 'cache') toast('已加入缓存队列（Wi-Fi 下自动开始）');
    if (a === 'later') toast('已添加到稍后再看');
    if (a === 'share') share();
  });
}

/* 点赞时从按钮上飘出一颗心 */
function flyHeart(el, size) {
  if (!el) return;
  const h = document.createElement('span');
  h.className = 'heart-fly';
  h.textContent = '♥';
  if (size) h.style.fontSize = size + 'px';
  el.appendChild(h);
  const clear = () => h.remove();
  h.addEventListener('animationend', clear, { once: true });
  setTimeout(clear, 900);
}

function refreshActions() {
  const row = document.querySelector('.p-actions');
  if (!row || !data) return;
  const s = counts(data);
  const acts = row.querySelectorAll('.pact');
  if (acts[0]) acts[0].classList.toggle('on', s.liked);
  if (acts[1]) acts[1].classList.toggle('on', s.disliked);
}

function playerAction(act) {
  const v = $('#video');
  if (act === 'cast') toast('正在搜索可投屏设备…');
  if (act === 'pip') {
    if (document.pictureInPictureElement) document.exitPictureInPicture();
    else if (v.requestPictureInPicture) v.requestPictureInPicture().catch(() => toast('当前浏览器不支持小窗播放'));
    else toast('当前浏览器不支持小窗播放');
  }
  if (act === 'screenshot') toast('已截取当前画面');
  if (act === 'more') sheet({
    title: '更多',
    items: [{ label: '不感兴趣' }, { label: '举报' }, { label: '复制链接', onPick: share }],
  });
  if (act === 'quality') {
    const pairs = qualityPairs();
    sheet({
      title: '清晰度',
      items: pairs.map(([qn, label]) => ({
        label,
        active: !!(data && data.qn === qn),
        onPick: () => switchQuality(qn, label),
      })),
    });
  }
}

/* 设置里的「默认清晰度」映射为接口 qn；「自动」交给服务端按登录态给默认档 */
function preferredQn() {
  const q = (store.state.settings && store.state.settings.quality) || '自动';
  if (q.startsWith('1080P')) return 80;
  if (q.startsWith('720P')) return 64;
  return '';
}

/* 清晰度档位：服务端 accept 与 acceptQn 已按同一顺序对齐；缺失时退回常用档位 */
function qualityPairs() {
  const labels = (data && data.accept) || [];
  const qns = (data && data.acceptQn) || [];
  if (labels.length && labels.length === qns.length) {
    return labels.map((label, i) => [qns[i], label]);
  }
  return [[80, '1080P 高画质'], [64, '720P 高清'], [32, '480P 清晰'], [16, '360P 流畅']];
}

async function switchQuality(qn, label) {
  if (!data || !data.real) {
    store.state.settings.quality = label;
    store.save();
    toast('清晰度：' + label);
    return;
  }
  try {
    const prevQn = data.qn;
    const v = $('#video');
    const prevSrc = v.getAttribute('src') || '';
    toast('正在切换 ' + label + '…');
    const p = await api.playurl(data.id, data.cid, qn);
    if (p.accept) data.accept = p.accept;
    if (p.acceptQn) data.acceptQn = p.acceptQn;
    data.qn = p.quality;
    const actual = qualityPairs().find(([q]) => q === p.quality);
    const shownLabel = actual ? actual[1] : label;
    if (p.quality === prevQn && p.url === prevSrc) {
      toast(p.quality === qn ? '当前已是 ' + shownLabel : '该视频最高支持 ' + shownLabel);
      return;
    }
    const t = v.currentTime;
    const wasPaused = v.paused;
    const speed = store.state.settings.speed || 1;
    // 先挂监听再换源，避免元数据先于监听就绪
    v.addEventListener('loadedmetadata', () => {
      v.currentTime = t;
      v.playbackRate = speed;
      setStageState(null);
      if (!wasPaused) v.play().catch(() => {});
    }, { once: true });
    setStageState('load');
    expectedSrc = setStreamSources(p);
    v.src = expectedSrc;
    v.load();
    armLoadGuard(gen, v);
    toast('已切换到 ' + shownLabel);
  } catch (e) {
    toast('切换失败：' + e.message);
  }
}

function share() {
  const url = location.origin + location.pathname + '#/video/' + (data ? data.id : 'v-yn');
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(url).then(() => toast('链接已复制')).catch(() => toast('链接已复制'));
  } else {
    toast('链接已复制');
  }
}

export function playerCurrent() { return data; }
