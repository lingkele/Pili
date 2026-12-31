// 探测播放页：playurl 字段、清晰度面板、DOM 结构
const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map();
const logs = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
  if (m.method === 'Runtime.consoleAPICalled') logs.push(['console', m.params.type, (m.params.args || []).map(a => a.value ?? a.description ?? '').join(' ').slice(0, 200)]);
  if (m.method === 'Runtime.exceptionThrown') logs.push(['exception', (m.params.exceptionDetails?.exception?.description || m.params.exceptionDetails?.text || '').slice(0, 300)]);
});
const send = (method, params = {}) => new Promise(r => { const id = ++seq; pending.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expr => (await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Runtime.enable', {});

const vid = await ev(`document.querySelector('[data-vid]')?.dataset.vid`);
console.log('vid:', vid);
await ev(`location.hash = '#/video/${vid}'`);
await sleep(4000);

const base = await ev(`(() => {
  const v = document.querySelector('#video');
  const info = window.__piliLastPlayurl || null;
  return { ready: v?.readyState, dur: v?.duration, src: (v?.currentSrc || '').slice(0, 80),
    tabs: [...document.querySelectorAll('#playerTabs [data-ptab]')].map(t => t.textContent.trim()),
    topActs: [...document.querySelectorAll('#ptop [data-act]')].map(b => ({ act: b.dataset.act, title: b.title || b.getAttribute('aria-label') || b.textContent.trim().slice(0, 10) })),
    botActs: [...document.querySelectorAll('.pbot [data-act]')].map(b => ({ act: b.dataset.act, t: b.textContent.trim().slice(0, 16) })),
    actions: [...document.querySelectorAll('.p-actions .pact')].map(b => b.textContent.replace(/\\s+/g, ' ').trim().slice(0, 16)),
    cid: document.querySelector('#video')?.dataset?.cid || null,
  };
})()`);
console.log('page:', JSON.stringify(base, null, 1));

const cid = await ev(`(async () => { const r = await fetch('/api/view?bvid=${vid}'); const d = await r.json(); return d.cid; })()`);
console.log('cid:', cid);
const pu = await ev(`(async () => { const r = await fetch('/api/playurl?bvid=${vid}&cid=${cid}'); const d = await r.json(); if (d.url) d.url = d.url.slice(0, 90); return d; })()`);
console.log('playurl:', JSON.stringify(pu));

// 打开清晰度面板
await ev(`document.querySelector('.pbot [data-act="quality"]')?.click()`);
await sleep(600);
const sheet = await ev(`({ open: !!document.querySelector('.sheet, .scrim'), title: document.querySelector('.sheet h3, .sheet .sheet-title')?.textContent, items: [...document.querySelectorAll('.sheet [data-pick], .sheet .sheet-item, .sheet button')].map(b => ({ t: b.textContent.trim().slice(0, 24), on: b.classList.contains('on') || b.classList.contains('active') })).slice(0, 10), html: (document.querySelector('.sheet')?.innerText || '').slice(0, 160) })`);
console.log('quality sheet:', JSON.stringify(sheet));

// 看板内是否有 acceptQn
console.log('logs:', logs.slice(0, 20));
ws.close();
