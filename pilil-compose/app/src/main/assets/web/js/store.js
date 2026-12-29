/* PiliL · 本地状态（localStorage 持久化） */

const KEY = 'pili.state.v1';

const DEFAULTS = {
  settings: {
    dark: false,
    followSystem: false,
    quality: '1080P 高码率',
    autoplay: true,
    wifiOnly: true,
    danmaku: true,
    danmakuLevel: 'Lv.4 以上',
    speed: 1,
    /* 交互：与 bdFun 对齐的手势与导航开关 */
    doubleTap: true,
    boost: true,
    boostSpeed: 3,
    gestures: true,
    swipePages: true,
    tabClickRefresh: true,
  },
  liked: [],
  disliked: [],
  coined: [],
  faved: [],
  followed: [],
  likedPosts: [],
  cmtLikes: [],
  positions: { 'v-yn': 16 },
  searchHistory: ['机械臂', '关东煮', '芙莉莲', '城市夜行', '海钓', '义乌 七天', '手搓咖啡机', '秦岭 纪录片'],
  cacheMB: 328,
  lastVideo: 'v-yn',
};

function clone(o) { return JSON.parse(JSON.stringify(o)); }

function merge(base, extra) {
  for (const k of Object.keys(extra || {})) {
    const v = extra[k];
    if (v && typeof v === 'object' && !Array.isArray(v) && base[k] && typeof base[k] === 'object' && !Array.isArray(base[k])) {
      merge(base[k], v);
    } else if (v !== undefined) {
      base[k] = v;
    }
  }
  return base;
}

function load() {
  const base = clone(DEFAULTS);
  try {
    const raw = localStorage.getItem(KEY);
    if (raw) merge(base, JSON.parse(raw));
  } catch (e) { /* 私密模式下忽略 */ }
  return base;
}

export const store = {
  state: load(),
  save() {
    try { localStorage.setItem(KEY, JSON.stringify(this.state)); } catch (e) { /* noop */ }
  },
  reset() {
    this.state = clone(DEFAULTS);
    this.save();
  },
  has(key, id) { return this.state[key].includes(id); },
  toggle(key, id) {
    const arr = this.state[key];
    const i = arr.indexOf(id);
    if (i >= 0) arr.splice(i, 1); else arr.push(id);
    this.save();
    return i < 0;
  },
  rememberSearch(q) {
    q = q.trim();
    if (!q) return;
    const h = this.state.searchHistory.filter(x => x !== q);
    h.unshift(q);
    this.state.searchHistory = h.slice(0, 12);
    this.save();
  },
  clearSearch() {
    this.state.searchHistory = [];
    this.save();
  },
  position(id) { return this.state.positions[id] || 0; },
  setPosition(id, t) {
    this.state.positions[id] = Math.max(0, Math.round(t));
    this.save();
  },
  found(id) {
    if (!this.state.positions[id]) this.state.positions[id] = 0;
  },
  recent() { return this.state.recent || []; },
  rememberVideo(v, pos) {
    if (!v || !v.id) return;
    const list = (this.state.recent || []).filter(x => x.id !== v.id);
    list.unshift({
      id: v.id, title: v.title, cover: v.cover || '',
      up: v.up || '', dur: v.dur || '', at: Date.now(), pos: Math.round(pos || 0),
    });
    this.state.recent = list.slice(0, 20);
    this.state.lastVideo = v.id;
    this.save();
  },
  clearRecent() {
    this.state.recent = [];
    this.save();
  },
};
