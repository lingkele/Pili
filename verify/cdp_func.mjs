const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const events = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method) events.push(m);
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => (await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable'); await send('Log.enable');

// 1. 搜索
events.length = 0;
await ev('location.hash="#/search"'); await sleep(600);
await ev(`(() => { const i = document.querySelector('#searchInput'); i.value = '机械臂'; document.querySelector('#searchForm').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true })); })()`);
await sleep(2500);
console.log('=== SEARCH ===');
console.log(await ev(`(() => ({ text: document.querySelector('#searchBody').innerText.slice(0, 350).replace(/\\n+/g,' | '), items: document.querySelectorAll('#searchBody .scard, #searchBody .vcard, #searchBody button').length }))()`));
console.log('errors:', events.filter(e => e.method==='Log.entryAdded' && e.params.entry.level==='error').map(e=>e.params.entry.text).slice(0,8));

// 2. 登录二维码
events.length = 0;
await ev('location.hash="#/me"'); await sleep(1000);
await ev(`document.querySelector('[data-act="login"]')?.click()`);
await sleep(2500);
console.log('=== LOGIN QR ===');
console.log(await ev(`(() => ({ sheet: document.querySelector('#sheetRoot').innerText.slice(0, 300).replace(/\\n+/g,' | '), imgs: [...document.querySelectorAll('#sheetRoot img')].map(i=>({src:i.src.slice(0,80), w:i.naturalWidth, h:i.naturalHeight})) }))()`));
console.log('errors:', events.filter(e => e.method==='Log.entryAdded' && e.params.entry.level==='error').map(e=>e.params.entry.text).slice(0,8));

// 3. 深色模式
await ev(`document.querySelector('#sheetRoot .scrim')?.click()`);
await ev('location.hash="#/settings"'); await sleep(800);
await ev(`(() => { const t = [...document.querySelectorAll('#settingsBody input[type=checkbox], #settingsBody [role=switch]')][0]; if (t) t.click(); })()`);
await sleep(500);
console.log('=== DARK MODE ===');
console.log(await ev(`({ theme: document.documentElement.dataset.theme, bodyBg: getComputedStyle(document.body).backgroundColor })`));
await ev(`(() => { const t = [...document.querySelectorAll('#settingsBody input[type=checkbox], #settingsBody [role=switch]')][0]; if (t) t.click(); })()`);
ws.close();
