// 诊断播放页：打开真实视频，收集 playurl/stream 请求与 <video> 状态
const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0;
const pending = new Map();
const sleep = ms => new Promise(r => setTimeout(r, ms));
const events = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); return; }
  if (m.method === 'Network.requestWillBeSent') {
    const u = m.params.request.url;
    if (u.includes('/api/playurl') || u.includes('/api/stream') || u.includes('/api/view')) {
      events.push(['req', u.slice(0, 220), m.params.request.headers?.Range || '']);
    }
  }
  if (m.method === 'Network.responseReceived') {
    const u = m.params.response.url;
    if (u.includes('/api/playurl') || u.includes('/api/stream') || u.includes('/api/view')) {
      events.push(['res', m.params.response.status, u.slice(0, 220)]);
    }
  }
  if (m.method === 'Network.loadingFailed') {
    events.push(['fail', m.params.errorText, (m.params.requestId || '').slice(0, 8), m.params.blockedReason || m.params.corsErrorStatus || '']);
  }
  if (m.method === 'Runtime.consoleAPICalled') {
    const txt = (m.params.args || []).map(a => a.value ?? a.description ?? '').join(' ');
    if (/play|stream|video|error|fail/i.test(txt)) events.push(['console', m.params.type, txt.slice(0, 200)]);
  }
  if (m.method === 'Runtime.exceptionThrown') {
    events.push(['exception', (m.params.exceptionDetails?.exception?.description || m.params.exceptionDetails?.text || '').slice(0, 200)]);
  }
});
const send = (method, params = {}) => new Promise(r => { const id = ++seq; pending.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expr => (await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true })).result?.result?.value;

await send('Network.enable', {});
await send('Runtime.enable', {});
await send('Log.enable', {});

const info = await ev(`({ screen: document.body.dataset.screen, hash: location.hash, firstVid: document.querySelector('[data-vid]')?.dataset.vid })`);
console.log('current:', JSON.stringify(info));
const vid = info.firstVid || 'BV1GJ411x7h7';
await ev(`location.hash = '#/video/${vid}'`);
await sleep(1000);

for (let i = 0; i < 4; i++) {
  const st = await ev(`(() => {
    const v = document.querySelector('#video');
    if (!v) return null;
    const b = v.buffered && v.buffered.length ? { s: v.buffered.start(0), e: v.buffered.end(v.buffered.length - 1) } : null;
    return {
      src: (v.currentSrc || v.getAttribute('src') || '').slice(0, 260),
      ready: v.readyState, net: v.networkState, paused: v.paused, ct: v.currentTime, dur: v.duration,
      err: v.error ? { code: v.error.code, msg: v.error.message } : null,
      buffered: b,
      stage: document.querySelector('#pstageState')?.hidden ? 'hidden' : (document.querySelector('#pstageText')?.textContent || ''),
      title: document.querySelector('.p-title')?.textContent?.slice(0, 30),
    };
  })()`);
  console.log(`t+${i}s:`, JSON.stringify(st));
  await sleep(2000);
}
console.log('--- events ---');
for (const e of events.slice(0, 60)) console.log(e.join(' | '));
ws.close();
