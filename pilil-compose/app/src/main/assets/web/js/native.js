/* 原生外壳（Android WebView）系统栏桥：
 * 状态栏、导航栏都交给系统绘制（各手机品牌自己的图标/手势小白条）。
 * 状态栏高度、导航栏高度通过 PiliL.statusBarHeight() / PiliL.navBarHeight() 取（单位 dp，等同 CSS px）。 */
const bridge = typeof window.PiliL === 'object' && window.PiliL ? window.PiliL : null;

export const isNativeShell = !!bridge;

let lastWhite = null;
let lastNav = null;
let lastSb = null;
let overlayOpen = false;

function wantWhiteIcons() {
  const screen = document.body && document.body.dataset.screen;
  const dark = document.documentElement.dataset.theme === 'dark';
  return screen === 'player' || dark;
}

/* 播放页全屏时，以及底部弹层打开时藏起导航栏；其它时候把「小白条」留给系统 */
function wantNavHidden() {
  const screen = document.body && document.body.dataset.screen;
  return screen === 'player' || overlayOpen;
}

/* 播放页再把状态栏也收起来：视频铺到屏幕最顶端，时间/电量图标不再压在画面上；
 * 想临时看时间从顶部下滑即可浮出 */
function wantSbHidden() {
  const screen = document.body && document.body.dataset.screen;
  return screen === 'player';
}

function pushIcons() {
  if (!bridge || typeof bridge.setStatusBarIcons !== 'function') return;
  const white = wantWhiteIcons();
  if (white === lastWhite) return;
  lastWhite = white;
  try { bridge.setStatusBarIcons(white); } catch (e) {}
}

function pushNav() {
  if (!bridge || typeof bridge.setNavHidden !== 'function') return;
  const hidden = wantNavHidden();
  if (hidden === lastNav) return;
  lastNav = hidden;
  try { bridge.setNavHidden(hidden); } catch (e) {}
}

function pushSb() {
  if (!bridge || typeof bridge.setStatusBarHidden !== 'function') return;
  const hidden = wantSbHidden();
  if (hidden === lastSb) return;
  lastSb = hidden;
  try { bridge.setStatusBarHidden(hidden); } catch (e) {}
}

function push() {
  pushIcons();
  pushNav();
  pushSb();
}

/* 返回 true 表示运行在原生外壳里，页面应隐藏自绘状态栏 */
export function initNativeStatusBar() {
  if (!bridge) return false;
  document.documentElement.classList.add('native-sb');
  try {
    const h = Number(bridge.statusBarHeight ? bridge.statusBarHeight() : 0);
    if (h > 0) document.documentElement.style.setProperty('--sb-h', `${h}px`);
  } catch (e) {}
  try {
    const n = Number(bridge.navBarHeight ? bridge.navBarHeight() : 0);
    if (n > 0) document.documentElement.style.setProperty('--nav-h', `${n}px`);
  } catch (e) {}
  const pushSearchField = () => {
    if (!bridge || typeof bridge.setSearchField !== 'function') return;
    const input = document.getElementById('searchInput');
    if (!input) return;
    try {
      bridge.setSearchField(input.value || '', document.activeElement === input);
    } catch (e) {}
  };
  const pushChrome = () => {
    if (!bridge || typeof bridge.setChromeState !== 'function') return;
    const screen = document.body && document.body.dataset.screen;
    const htab = document.querySelector('#homeTabs .htab.on');
    const fpill = document.querySelector('#feedPills .pill.on');
    try {
      bridge.setChromeState(
        screen || '',
        htab ? htab.dataset.tab : '',
        fpill ? fpill.dataset.feed : '',
      );
    } catch (e) {}
    pushSearchField();
  };
  document.addEventListener('input', e => {
    if (e.target && e.target.id === 'searchInput') pushSearchField();
  }, true);
  const obs = new MutationObserver(() => { push(); pushChrome(); });
  obs.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
  obs.observe(document.body, { attributes: true, attributeFilter: ['data-screen'] });
  document.addEventListener('click', () => setTimeout(pushChrome, 0));
  pushChrome();

  /* 内容变化时通知原生重录玻璃采样层：替代每帧重绘泵，静止时不重绘 */
  if (typeof bridge.notifyContentChanged === 'function') {
    let tickPending = false;
    let lastScrollTop = 0;
    let lastScrollEl = null;
    const notify = () => {
      if (tickPending) return;
      tickPending = true;
      requestAnimationFrame(() => {
        tickPending = false;
        try { bridge.notifyContentChanged(); } catch (e) {}
        pushChrome();
      });
    };
    window.addEventListener('scroll', e => {
      notify();
      // 滚动方向增量回传原生：用于底栏滚动收起（向下累计收起、向上展开，阈值 6dp）
      const t = e.target;
      if (t && typeof t.scrollTop === 'number') {
        if (t !== lastScrollEl) { lastScrollEl = t; lastScrollTop = t.scrollTop; }
        const dy = t.scrollTop - lastScrollTop;
        lastScrollTop = t.scrollTop;
        if (dy !== 0 && typeof bridge.onScrollDelta === 'function') {
          try { bridge.onScrollDelta(Math.round(dy)); } catch (err) {}
        }
        // 滚动进度：驱动原生顶栏（首页/动态 Progressive 材质；设置页大标题折叠）
        const scrollOwners = { homeScroll: 'home', feedScroll: 'feed', meScroll: 'me', settingsScroll: 'settings' };
        const owner = t && scrollOwners[t.id];
        if (owner && document.body && document.body.dataset.screen === owner && typeof bridge.onScrollTop === 'function') {
          try { bridge.onScrollTop(Math.round(t.scrollTop)); } catch (err) {}
        }
      }
    }, { passive: true, capture: true });
    document.addEventListener('load', notify, true);
    document.addEventListener('transitionend', notify, true);
    document.addEventListener('animationend', notify, true);
    const contentObs = new MutationObserver(notify);
    contentObs.observe(document.body, { childList: true, subtree: true, attributes: true, characterData: true });
  }
  document.addEventListener('pili:overlay', e => {
    overlayOpen = (e.detail || 0) > 0;
    document.body.classList.toggle('overlay-open', overlayOpen);
    pushNav();
  });
  push();
  return true;
}
