const targets = await (await fetch(`http://127.0.0.1:${process.env.CDP_PORT || 9222}/json/list`)).json();
const page = targets.find(t => t.type === 'page');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pending = new Map(); const bad = [];
ws.addEventListener('message', e => {
  const m = JSON.parse(e.data);
  if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); }
  else if (m.method === 'Network.responseReceived' && m.params.response.status >= 400) {
    bad.push({ status: m.params.response.status, url: m.params.response.url.slice(0, 160) });
  }
});
const send = (method, params = {}) => new Promise(res => { const id = ++seq; pending.set(id, res); ws.send(JSON.stringify({ id, method, params })); });
const ev = async expression => (await send('Runtime.evaluate', { expression, returnByValue: true })).result?.result?.value;
const sleep = ms => new Promise(r => setTimeout(r, ms));
await send('Network.enable');
await ev('location.hash = "#/home"'); await sleep(1200);
await ev('location.hash = "#/search"'); await sleep(600);
await ev(`(() => { const i=document.querySelector('#searchInput'); i.value='机械臂'; i.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',bubbles:true})); })()`);
await sleep(2500);
await ev('location.hash = "#/home"'); await sleep(600);
await ev(`document.querySelector('#homeGrid .vcard')?.click()`);
await sleep(3000);
console.log('=== HTTP >=400 ===');
for (const b of bad) console.log(b.status, b.url);
console.log('total:', bad.length);
ws.close();
