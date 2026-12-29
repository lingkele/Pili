/* 06 设置 */
import { $, esc, toast, sheet, confirmSheet } from '../ui.js';
import { store } from '../store.js';
import { nav } from '../nav.js';
import { applyTheme } from '../theme.js';
import { updateDanmakuEnabled } from './player.js';
import { icon } from '../icons.js';
import { api } from '../api.js';

const QUALITIES = ['1080P 高码率', '1080P', '720P', '自动'];
const LEVELS = ['Lv.1 以上', 'Lv.3 以上', 'Lv.4 以上', 'Lv.6 以上', '不限制'];

export function renderSettings() {
  const s = store.state.settings;
  const cacheMB = store.state.cacheMB ?? 0;
  $('#settingsBody').innerHTML = `
    <div class="set-group">
      <div class="set-group-title">外观</div>
      <div class="set-card">
        ${toggleRow('深色模式', 'dark', s.dark, 'moon')}
        ${toggleRow('跟随系统', 'followSystem', s.followSystem, 'clock')}
      </div>
    </div>

    <div class="set-group">
      <div class="set-group-title">播放</div>
      <div class="set-card">
        ${valueRow('默认清晰度', 'quality', s.quality, 'monitor')}
        ${toggleRow('自动连播', 'autoplay', s.autoplay, 'autoplay')}
        ${toggleRow('仅 Wi-Fi 下缓存', 'wifiOnly', s.wifiOnly, 'download')}
      </div>
    </div>

    <div class="set-group">
      <div class="set-group-title">弹幕</div>
      <div class="set-card">
        ${toggleRow('显示弹幕', 'danmaku', s.danmaku, 'comment')}
        ${valueRow('屏蔽等级', 'danmakuLevel', s.danmakuLevel, 'tune')}
      </div>
    </div>

    <div class="set-group">
      <div class="set-group-title">手势</div>
      <div class="set-card">
        ${toggleRow('双击画面暂停 / 继续', 'doubleTap', s.doubleTap, 'play')}
        ${toggleRow('长按画面加速', 'boost', s.boost, 'bolt')}
        ${valueRow('加速倍速', 'boostSpeed', Number(s.boostSpeed).toFixed(1) + '×', 'clock')}
        ${toggleRow('滑动调亮度 / 音量', 'gestures', s.gestures, 'tune')}
      </div>
    </div>

    <div class="set-group">
      <div class="set-group-title">导航</div>
      <div class="set-card">
        ${toggleRow('左右滑动切换页面', 'swipePages', s.swipePages, 'chev')}
        ${toggleRow('再次点击底栏刷新', 'tabClickRefresh', s.tabClickRefresh, 'history')}
      </div>
    </div>

    <div class="set-group">
      <div class="set-group-title">存储与关于</div>
      <div class="set-card">
        ${valueRow('清除缓存', 'cache', cacheMB + ' MB', 'folder')}
        ${valueRow('关于 PiliL', 'about', '1.0.0', 'info')}
      </div>
    </div>

    ${loggedIn ? '<button class="logout" type="button" data-act="logout">退出登录</button>' : ''}
    <div class="set-foot">第三方客户端 · 与哔哩哔哩官方无关</div>`;

  $('#settingsBody').querySelectorAll('[data-toggle]').forEach(btn => {
    btn.addEventListener('click', () => onToggle(btn.dataset.toggle));
  });
  $('#settingsBody').querySelectorAll('[data-value]').forEach(btn => {
    btn.addEventListener('click', () => onValue(btn.dataset.value));
  });
  const logoutBtn = $('#settingsBody').querySelector('[data-act="logout"]');
  if (logoutBtn) logoutBtn.addEventListener('click', async () => {
    const ok = await confirmSheet({ title: '退出当前账号？', text: '退出后将无法同步收藏、历史与稍后再看。', ok: '退出登录', danger: true });
    if (ok) {
      try { await api.logout(); } catch (e) {}
      loggedIn = false;
      renderSettings();
      toast('已退出登录（演示环境）');
    }
  });
  syncLogin();
}

/* 游客不该看到「退出登录」：先按游客渲染，拉到登录态再补上按钮 */
let loggedIn = false;
let loginCheckedAt = 0;
function syncLogin() {
  if (Date.now() - loginCheckedAt < 3000) return;
  loginCheckedAt = Date.now();
  api.me().then(me => {
    const next = !!(me && me.login);
    if (next !== loggedIn) { loggedIn = next; renderSettings(); }
  }).catch(() => {});
}

function toggleRow(label, key, on, ico) {
  return `<div class="srow">
    <span class="srow-ico">${icon(ico)}</span>
    <span class="srow-label">${esc(label)}</span>
    <button class="switch ${on ? 'on' : ''}" type="button" role="switch" aria-checked="${on}" aria-label="${esc(label)}" data-toggle="${key}"><i></i></button>
  </div>`;
}

function valueRow(label, key, value, ico) {
  return `<button class="srow" type="button" data-value="${key}">
    <span class="srow-ico">${icon(ico)}</span>
    <span class="srow-label">${esc(label)}</span>
    <span class="srow-value">${esc(value)}</span><span class="chev">›</span>
  </button>`;
}

function onToggle(key) {
  const s = store.state.settings;
  s[key] = !s[key];
  if (key === 'dark' && s.followSystem) { s.followSystem = false; }
  store.save();
  applyTheme();
  renderSettings();
  if (key === 'danmaku') {
    updateDanmakuEnabled();
    toast(s.danmaku ? '弹幕已开启' : '弹幕已关闭');
  } else if (key === 'dark') {
    toast(s.dark ? '深色模式已开启' : '深色模式已关闭');
  } else if (key === 'followSystem') {
    toast(s.followSystem ? '已跟随系统外观' : '已关闭跟随系统');
  } else if (key === 'autoplay') {
    toast(s.autoplay ? '已开启自动连播' : '已关闭自动连播');
  } else if (key === 'wifiOnly') {
    toast(s.wifiOnly ? '仅 Wi-Fi 下缓存' : '移动网络也可缓存');
  } else if (key === 'doubleTap') {
    toast(s.doubleTap ? '双击画面可暂停 / 继续' : '已关闭双击暂停');
  } else if (key === 'boost') {
    toast(s.boost ? '长按画面即可加速' : '已关闭长按加速');
  } else if (key === 'gestures') {
    toast(s.gestures ? '左右半屏滑动可调亮度 / 音量' : '已关闭滑动调节');
  } else if (key === 'swipePages') {
    toast(s.swipePages ? '左右滑动可切换页面' : '已关闭滑动切换');
  } else if (key === 'tabClickRefresh') {
    toast(s.tabClickRefresh ? '再次点击底栏将刷新' : '再次点击底栏回到顶部');
  }
}

function onValue(key) {
  const s = store.state.settings;
  if (key === 'quality') {
    sheet({
      title: '默认清晰度',
      items: QUALITIES.map(q => ({
        label: q, active: s.quality === q,
        onPick: () => { s.quality = q; store.save(); renderSettings(); toast('默认清晰度：' + q); },
      })),
    });
  }
  if (key === 'danmakuLevel') {
    sheet({
      title: '屏蔽等级',
      note: '低于所选等级的弹幕将被隐藏',
      items: LEVELS.map(q => ({
        label: q, active: s.danmakuLevel === q,
        onPick: () => { s.danmakuLevel = q; store.save(); renderSettings(); toast('屏蔽等级：' + q); },
      })),
    });
  }
  if (key === 'boostSpeed') {
    const speeds = [2, 2.5, 3, 4];
    sheet({
      title: '长按加速倍速',
      note: '长按画面时以该倍速播放，松手恢复',
      items: speeds.map(v => ({
        label: v.toFixed(1) + '×', active: Number(s.boostSpeed) === v,
        onPick: () => { s.boostSpeed = v; store.save(); renderSettings(); toast('长按加速：' + v.toFixed(1) + '×'); },
      })),
    });
  }
  if (key === 'cache') {
    const mb = store.state.cacheMB ?? 0;
    confirmSheet({ title: `清除 ${mb} MB 缓存？`, text: '将清除封面与视频的临时缓存，不会影响收藏和历史。', ok: '清除' })
      .then(ok => {
        if (!ok) return;
        store.state.cacheMB = 0; store.save(); renderSettings(); toast('缓存已清除');
      });
  }
  if (key === 'about') {
    sheet({
      title: 'PiliL · 哔哩轻',
      note: '1.0.0 (build 2026.12.07)\n第三方哔哩哔哩客户端 · 极简设计提案\n与哔哩哔哩官方无关',
      items: [
        { label: '检查更新', onPick: () => toast('已是最新版本') },
        { label: '开源许可', onPick: () => toast('MIT License · 仅用于设计演示') },
      ],
    });
  }
}

export function bindSettings() {
  $('#settingsBack').addEventListener('click', () => nav.back());
}
