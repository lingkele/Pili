/* 外观：深色 / 跟随系统 */
import { store } from './store.js';

const media = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;

export function isDark() {
  const s = store.state.settings;
  if (s.followSystem) return media ? media.matches : false;
  return !!s.dark;
}

export function applyTheme() {
  const dark = isDark();
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  try { window.PiliL && window.PiliL.setThemeMode && window.PiliL.setThemeMode(dark); } catch (e) {}
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute('content', dark ? '#0F1012' : '#F4F5F7');
}

if (media && media.addEventListener) {
  media.addEventListener('change', () => {
    if (store.state.settings.followSystem) applyTheme();
  });
}