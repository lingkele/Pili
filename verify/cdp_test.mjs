const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));

let seq = 0;
const pending = new Map();
const events = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method) events.push(m);
});
function send(method, params = {}) {
  const id = ++seq;
  return new Promise(res => { pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
}
function evalExpr(expression) {
  return send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
}
const sleep = ms => new Promise(r => setTimeout(r, ms));

await send('Runtime.enable');
await send('Log.enable');
await send('Network.enable');
await send('Page.enable');

const routes = ['#/home', '#/video/v1', '#/feed', '#/search', '#/me', '#/settings'];
for (const r of routes) {
  events.length = 0;
  await evalExpr(`location.hash = ${JSON.stringify(r)}`);
  await sleep(1500);
  const info = await evalExpr(`(() => {
    const app = document.querySelector('.app');
    const rect = app ? app.getBoundingClientRect() : null;
    const on = document.querySelector('.screen.on');
    return {
      hash: location.hash,
      innerWidth, innerHeight, dpr: devicePixelRatio,
      appRect: rect ? { x: rect.x, y: rect.y, w: rect.width, h: rect.height } : null,
      screen: on ? on.dataset.screen : null,
      bodyText: (on ? on.innerText : '').slice(0, 220).replace(/\\n+/g, ' | '),
      scrollables: [...document.querySelectorAll('.screen.on .scroll, .screen.on .pscroll')].map(el => ({
        id: el.id, sh: el.scrollHeight, ch: el.clientHeight
      })),
      blankImages: [...document.querySelectorAll('img')].filter(i => i.complete && i.naturalWidth === 0).map(i => i.src).slice(0, 5),
      consoleErrors: null
    };
  })()`);
  const errors = events.filter(e =>
    (e.method === 'Runtime.exceptionThrown') ||
    (e.method === 'Runtime.consoleAPICalled' && e.params.type === 'error') ||
    (e.method === 'Log.entryAdded' && e.params.entry.level === 'error') ||
    (e.method === 'Network.loadingFailed')
  ).map(e => {
    if (e.method === 'Runtime.exceptionThrown') return 'EXC: ' + (e.params.exceptionDetails.exception?.description || e.params.exceptionDetails.text);
    if (e.method === 'Runtime.consoleAPICalled') return 'CONSOLE: ' + e.params.args.map(a => a.value || a.description).join(' ');
    if (e.method === 'Log.entryAdded') return 'LOG: ' + e.params.entry.text;
    return 'NET: ' + e.params.errorText + ' ' + (e.params.type || '');
  });
  const val = info.result?.result?.value || info;
  console.log('=== ' + r + ' ===');
  console.log(JSON.stringify(val, null, 2));
  console.log('errors:', errors.length ? errors.slice(0, 12) : 'none');
}
ws.close();
